/*
 * Copyright (C) 2014 Andrew Comminos
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package se.lublin.humla.audio;

import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import se.lublin.humla.exception.AudioInitializationException;
import se.lublin.humla.exception.NativeAudioException;
import se.lublin.humla.model.TalkState;
import se.lublin.humla.model.User;
import se.lublin.humla.net.HumlaUDPMessageType;
import se.lublin.humla.net.PacketBuffer;
import se.lublin.humla.protocol.AudioHandler;

/**
 * Created by andrew on 16/07/13.
 */
public class AudioOutput implements Runnable, AudioOutputSpeech.TalkStateListener {
    private static final String TAG = AudioOutput.class.getName();
    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    public static final class PaceStep {
        public final long sleepNanos;
        public final long nextTickNanos;

        public PaceStep(long sleepNanos, long nextTickNanos) {
            this.sleepNanos = sleepNanos;
            this.nextTickNanos = nextTickNanos;
        }
    }

    public static PaceStep computePaceStep(long nowNanos, long currentTickNanos, long frameDurationNanos) {
        long targetTick = currentTickNanos + frameDurationNanos;
        long remaining = targetTick - nowNanos;
        if (remaining > 0L) {
            return new PaceStep(remaining, targetTick);
        }
        if (nowNanos - targetTick > frameDurationNanos * 2L) {
            return new PaceStep(0L, nowNanos);
        }
        return new PaceStep(0L, targetTick);
    }

    public static int computeStartThresholdFrames(int trackBufferFrames) {
        int desired = trackBufferFrames >= AudioHandler.FRAME_SIZE * 16
                ? AudioHandler.FRAME_SIZE * 8
                : AudioHandler.FRAME_SIZE * 4;
        return Math.max(AudioHandler.FRAME_SIZE * 2, Math.min(trackBufferFrames, desired));
    }

    public static int computeEmptyGraceTicks(int trackBufferFrames, int frameSamples) {
        int drainTicks = (trackBufferFrames + frameSamples - 1) / frameSamples;
        return Math.max(5, Math.min(12, drainTicks));
    }

    private Map<Integer, AudioOutputSpeech> mAudioOutputs = new HashMap<>();
    private AudioTrack mAudioTrack;
    private int mAudioStream;
    private int mTrackBufferBytes;
    private int mBufferSize;
    private Thread mThread;
    private final Object mInactiveLock = new Object(); // Lock that the audio thread waits on when there's no audio to play. Wake when we get a frame.
    private final Lock mPacketLock;
    private boolean mRunning = false;
    private volatile boolean mMuted = false;
    private volatile boolean mWakeRequested = false;
    private Handler mMainHandler;
    private AudioOutputListener mListener;
    private final IAudioMixer<float[], short[]> mMixer;
    private ExecutorService mDecodeExecutorService;

    public AudioOutput(AudioOutputListener listener) {
        mListener = listener;
        mMainHandler = new Handler(Looper.getMainLooper());
        mDecodeExecutorService = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
        mPacketLock = new ReentrantLock();
        mMixer = new BasicClippingShortMixer();
    }

    public Thread startPlaying(int audioStream) throws AudioInitializationException {
        if (mThread != null || mRunning)
            return null;

        mAudioStream = audioStream;
        int minBufferBytes = AudioTrack.getMinBufferSize(AudioHandler.SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        mTrackBufferBytes = Math.max(minBufferBytes, AudioHandler.FRAME_SIZE * 2 * 10);
        mBufferSize = AudioHandler.FRAME_SIZE * 2;
        Log.v(TAG, "Using frame samples " + mBufferSize + ", track buffer bytes " + mTrackBufferBytes + ", min buffer bytes " + minBufferBytes);

        try {
            mAudioTrack = new AudioTrack(audioStream,
                    AudioHandler.SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    mTrackBufferBytes,
                    AudioTrack.MODE_STREAM);
            if (mAudioTrack.getState() != AudioTrack.STATE_INITIALIZED) {
                throw new IllegalArgumentException("AudioTrack failed to initialize");
            }
            configureAudioTrack(mAudioTrack);
        } catch (IllegalArgumentException e) {
            if (mAudioTrack != null) {
                mAudioTrack.release();
                mAudioTrack = null;
            }
            throw new AudioInitializationException(e);
        }

        mThread = new Thread(this);
        mThread.start();
        return mThread;
    }

    public void stopPlaying() {
        if(!mRunning)
            return;

        mRunning = false;
        synchronized (mInactiveLock) {
            mInactiveLock.notify(); // Wake inactive lock if active
        }
        try {
            mThread.join();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        mThread = null;

        mPacketLock.lock();
        for(AudioOutputSpeech speech : mAudioOutputs.values()) {
            speech.destroy();
        }
        mPacketLock.unlock();

        mAudioOutputs.clear();
        if (mAudioTrack != null) {
            mAudioTrack.release();
            mAudioTrack = null;
        }
    }

    public boolean isPlaying() {
        return mRunning;
    }

    public boolean isMuted() {
        return mMuted;
    }

    public void setMuted(boolean muted) {
        boolean wasMuted = mMuted;
        mMuted = muted;
        if (muted && !wasMuted) {
            mPacketLock.lock();
            try {
                for (AudioOutputSpeech speech : mAudioOutputs.values()) {
                    onTalkStateUpdated(speech.getSession(), TalkState.PASSIVE);
                    speech.destroy();
                }
                mAudioOutputs.clear();
            } finally {
                mPacketLock.unlock();
            }
        }
    }

    @Override
    public void run() {
        Log.v(TAG, "Started thread.");
        android.os.Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
        mRunning = true;
        if (mAudioTrack != null) {
            mAudioTrack.play();
        }

        final short[] mix = new short[mBufferSize];
        final long frameDurationNanos = ((long) mBufferSize * NANOS_PER_SECOND) / AudioHandler.SAMPLE_RATE;
        final int trackBufferFrames = mTrackBufferBytes / 2;
        final int startThresholdFrames = computeStartThresholdFrames(trackBufferFrames);
        final int maxEmptyGraceTicks = computeEmptyGraceTicks(trackBufferFrames, mBufferSize);

        long nextTickNanos = System.nanoTime();
        int writtenFramesSincePlay = 0;
        int lastUnderrunCount = getAudioTrackUnderrunCount();
        boolean hadAudioSinceResume = false;
        int emptyCount = 0;

        while(mRunning) {
            mWakeRequested = false;
            if (!mMuted && fetchAudio(mix, 0, mBufferSize)) {
                hadAudioSinceResume = true;
                emptyCount = 0;
                int written = mAudioTrack != null ? mAudioTrack.write(mix, 0, mBufferSize) : AudioTrack.ERROR_DEAD_OBJECT;
                if (written < 0) {
                    Log.w(TAG, "AudioTrack write error " + written + ", attempting recovery");
                    recreateAudioTrack();
                    nextTickNanos = System.nanoTime();
                    writtenFramesSincePlay = 0;
                    lastUnderrunCount = getAudioTrackUnderrunCount();
                    continue;
                }
                writtenFramesSincePlay += written;
                if (writtenFramesSincePlay >= startThresholdFrames) {
                    int underruns = getAudioTrackUnderrunCount();
                    if (underruns > lastUnderrunCount) {
                        lastUnderrunCount = underruns;
                        nextTickNanos = System.nanoTime() - frameDurationNanos;
                    }
                }
                PaceStep step = computePaceStep(System.nanoTime(), nextTickNanos, frameDurationNanos);
                nextTickNanos = step.nextTickNanos;
                sleepNanos(step.sleepNanos);
            } else if (!mMuted && hadAudioSinceResume && emptyCount < maxEmptyGraceTicks) {
                emptyCount++;
                Arrays.fill(mix, (short) 0);
                if (mAudioTrack != null) {
                    int written = mAudioTrack.write(mix, 0, mBufferSize);
                    if (written < 0) {
                        Log.w(TAG, "AudioTrack silence write error " + written + ", attempting recovery");
                        recreateAudioTrack();
                        nextTickNanos = System.nanoTime();
                        writtenFramesSincePlay = 0;
                        lastUnderrunCount = getAudioTrackUnderrunCount();
                        hadAudioSinceResume = false;
                        emptyCount = 0;
                        continue;
                    }
                }
                PaceStep step = computePaceStep(System.nanoTime(), nextTickNanos, frameDurationNanos);
                nextTickNanos = step.nextTickNanos;
                sleepNanos(step.sleepNanos);
            } else {
                emptyCount = 0;
                hadAudioSinceResume = false;
                Log.v(TAG, "Pausing thread.");
                synchronized (mInactiveLock) {
                    if (mRunning && (mMuted || !mWakeRequested)) {
                        if (mAudioTrack != null) {
                            mAudioTrack.pause();
                            mAudioTrack.flush();
                        }

                        try {
                            if (mRunning) {
                                mInactiveLock.wait();
                            }
                        } catch (InterruptedException e) {
                            e.printStackTrace();
                        }

                        if (mAudioTrack != null && mRunning) {
                            mAudioTrack.play();
                        }
                        nextTickNanos = System.nanoTime();
                        writtenFramesSincePlay = 0;
                        lastUnderrunCount = getAudioTrackUnderrunCount();
                    }
                    mWakeRequested = false;
                }
                Log.v(TAG, "Resuming thread.");
            }
        }

        if (mAudioTrack != null) {
            mAudioTrack.flush();
            mAudioTrack.stop();
        }
    }

    private void configureAudioTrack(AudioTrack track) {
        if (track == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return;
        }
        try {
            int capacityFrames = track.getBufferCapacityInFrames();
            int bufferFrames = capacityFrames > 0
                    ? Math.min(mTrackBufferBytes / 2, capacityFrames)
                    : (mTrackBufferBytes / 2);
            int threshold = computeStartThresholdFrames(bufferFrames);
            track.setStartThresholdInFrames(threshold);
        } catch (IllegalArgumentException | IllegalStateException e) {
            Log.w(TAG, "Unable to set start threshold on AudioTrack", e);
        }
    }

    private int getAudioTrackUnderrunCount() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && mAudioTrack != null) {
            try {
                return mAudioTrack.getUnderrunCount();
            } catch (IllegalStateException ignored) {
            }
        }
        return 0;
    }

    private void sleepNanos(long nanos) {
        if (nanos <= 0L || !mRunning) {
            return;
        }
        long millis = nanos / 1_000_000L;
        int remNanos = (int) (nanos % 1_000_000L);
        try {
            Thread.sleep(millis, remNanos);
        } catch (InterruptedException ignored) {
        }
    }

    private void recreateAudioTrack() {
        try {
            if (mAudioTrack != null) {
                try {
                    mAudioTrack.release();
                } catch (IllegalStateException ignored) {
                }
            }
            mAudioTrack = new AudioTrack(mAudioStream,
                    AudioHandler.SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    mTrackBufferBytes,
                    AudioTrack.MODE_STREAM);
            if (mAudioTrack.getState() == AudioTrack.STATE_INITIALIZED) {
                configureAudioTrack(mAudioTrack);
                mAudioTrack.play();
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to recreate AudioTrack", e);
        }
    }

    /**
     * Fetches audio data from registered audio output users and mixes them into the given buffer.
     * TODO: add priority speaker support.
     * @param buffer The buffer to mix output data into.
     * @param bufferOffset The offset of the
     * @param bufferSize The size of the buffer.
     * @return true if the buffer contains audio data.
     */
    private boolean fetchAudio(short[] buffer, int bufferOffset, int bufferSize) {
        Arrays.fill(buffer, bufferOffset, bufferOffset + bufferSize, (short) 0);
        final List<IAudioMixerSource<float[]>> sources = new ArrayList<>();
        try {
            mPacketLock.lock();
            if (mAudioOutputs.size() == 1) {
                AudioOutputSpeech speech = mAudioOutputs.values().iterator().next();
                try {
                    AudioOutputSpeech.Result result = speech.call();
                    if (result.isAlive()) {
                        sources.add(result);
                    } else {
                        Log.v(TAG, "Deleted audio user " + speech.getUser().getName());
                        mAudioOutputs.remove(speech.getSession());
                        speech.destroy();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    return false;
                }
            } else if (!mAudioOutputs.isEmpty()) {
                // Parallelize decoding using a fixed thread pool equal to the number of cores
                List<Future<AudioOutputSpeech.Result>> futureResults =
                        mDecodeExecutorService.invokeAll(mAudioOutputs.values());
                for (Future<AudioOutputSpeech.Result> future : futureResults) {
                    AudioOutputSpeech.Result result = future.get();
                    if (result.isAlive()) {
                        sources.add(result);
                    } else {
                        AudioOutputSpeech speech = result.getSpeechOutput();
                        Log.v(TAG, "Deleted audio user " + speech.getUser().getName());
                        mAudioOutputs.remove(speech.getSession());
                        speech.destroy();
                    }
                }
            }
        } catch (InterruptedException e) {
            e.printStackTrace();
            return false;
        } catch (ExecutionException e) {
            e.printStackTrace();
            return false;
        } finally {
            mPacketLock.unlock();
        }

        if (sources.size() == 0)
            return false;

        mMixer.mix(sources, buffer, bufferOffset, bufferSize);
        return true;
    }

    public void queueVoiceData(byte[] data, HumlaUDPMessageType messageType) {
        if(!mRunning || mMuted)
            return;

        byte msgFlags = (byte) (data[0] & 0x1f);
        PacketBuffer pds = new PacketBuffer(data, data.length);
        pds.skip(1);
        int session = (int) pds.readLong();
        User user = mListener.getUser(session);
        if(user != null && !user.isLocalMuted()) {
            // TODO check for whispers here
            int seq = (int) pds.readLong();

            // Synchronize so we don't destroy an output while we add a buffer to it.
            AudioOutputSpeech aop;
            mPacketLock.lock();
            try {
                aop = mAudioOutputs.get(session);
                if(aop != null && aop.getCodec() != messageType) {
                    aop.destroy();
                    aop = null;
                }
                if(aop == null) {
                    try {
                        aop = new AudioOutputSpeech(user, messageType, mBufferSize, this);
                    } catch (NativeAudioException e) {
                        Log.v(TAG, "Failed to create audio user " + user.getName());
                        e.printStackTrace();
                        return;
                    }
                    Log.v(TAG, "Created audio user " + user.getName());
                    mAudioOutputs.put(session, aop);
                }
            } finally {
                mPacketLock.unlock();
            }

            PacketBuffer dataBuffer = new PacketBuffer(pds.bufferBlock(pds.left()));
            aop.addFrameToBuffer(dataBuffer, msgFlags, seq);

            synchronized (mInactiveLock) {
                mWakeRequested = true;
                mInactiveLock.notify();
            }
        }

    }

    @Override
    public void onTalkStateUpdated(final int session, final TalkState state) {
        mMainHandler.post(new Runnable() {
            @Override
            public void run() {
                final User user = mListener.getUser(session);
                if(user != null && user.getTalkState() != state) {
                    user.setTalkState(state);
                    mListener.onUserTalkStateUpdated(user);
                }
            }
        });
    }

    public static interface AudioOutputListener {
        /**
         * Called when a user's talking state is changed.
         * @param user The user whose talking state has been modified.
         */
        public void onUserTalkStateUpdated(User user);

        /**
         * Used to set audio-related user data.
         * @return The user for the associated session.
         */
        public User getUser(int session);
    }
}
