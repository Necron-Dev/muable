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
import android.media.AudioRecord;
import android.media.audiofx.AcousticEchoCanceler;
import android.util.Log;

import se.lublin.humla.exception.AudioInitializationException;
import se.lublin.humla.exception.NativeAudioException;
import se.lublin.humla.protocol.AudioHandler;

/**
 * Created by andrew on 23/08/13.
 */
public class AudioInput implements Runnable {
    private static final String TAG = AudioInput.class.getName();

    public static final int[] SAMPLE_RATES = {48000, 44100, 16000, 8000};

    // AudioRecord state
    private AudioInputListener mListener;
    private AudioRecord mAudioRecord;
    private final int mAudioSource;
    private final int mTargetSampleRate;
    private final String mEchoCancellationMethod;
    private AcousticEchoCanceler aec;
    private int mFrameSize;

    private Thread mRecordThread;
    private volatile boolean mRecording;

    public AudioInput(AudioInputListener listener, int audioSource, int targetSampleRate,
                      String echoCancellationMethod)
            throws NativeAudioException, AudioInitializationException {
        mListener = listener;
        mAudioSource = audioSource;
        mTargetSampleRate = targetSampleRate;
        this.mEchoCancellationMethod = echoCancellationMethod;

        // Attempt to construct an AudioRecord with the target sample rate first.
        // If it fails, keep producing AudioRecord instances until we find one that initializes
        // correctly. Maybe one day Android will let us probe for supported sample rates, as we
        // aren't even guaranteed that 44100hz will work across all devices.
        for (int i = 0; i < SAMPLE_RATES.length + 1; i++) {
            int sampleRate = i == 0 ? targetSampleRate : SAMPLE_RATES[i - 1];
            try {
                mAudioRecord = setupAudioRecord(sampleRate, audioSource);
                if (enableEchoCancellation()) {
                    Log.w(TAG, "echo cancellation enabled: " + mEchoCancellationMethod);
                }
                break;
            } catch (AudioInitializationException e) {
                // Continue iteration, probing for a supported sample rate.
            }
        }

        if (mAudioRecord == null) {
            throw new AudioInitializationException("Unable to initialize AudioInput.");
        }

        int sampleRate = getSampleRate();
        // FIXME: does not work properly if 10ms frames cannot be represented as integers
        mFrameSize = (sampleRate * AudioHandler.FRAME_SIZE) / AudioHandler.SAMPLE_RATE;
    }

    private static AudioRecord setupAudioRecord(int sampleRate, int audioSource) throws AudioInitializationException {
        int minBufferSize = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO,
                                                                AudioFormat.ENCODING_PCM_16BIT);
        if (minBufferSize <= 0)
            throw new AudioInitializationException("Invalid buffer size returned (unsupported sample rate).");

        AudioRecord audioRecord;
        try {
            audioRecord = new AudioRecord(audioSource, sampleRate, AudioFormat.CHANNEL_IN_MONO,
                                                 AudioFormat.ENCODING_PCM_16BIT, minBufferSize);
        } catch (IllegalArgumentException e) {
            throw new AudioInitializationException(e);
        }

        if(audioRecord.getState() == AudioRecord.STATE_UNINITIALIZED) {
            audioRecord.release();
            throw new AudioInitializationException("AudioRecord failed to initialize!");
        }

        return audioRecord;
    }

    private boolean enableEchoCancellation() {
        if (mEchoCancellationMethod.equals("system") /* android.media.audiofx.AcousticEchoCanceler */) {
            if (!AcousticEchoCanceler.isAvailable()) {
                Log.e(TAG, "could not enable system AEC: not available");
                return false;
            }
            if (aec != null) {
                aec.release();
            }
            aec = AcousticEchoCanceler.create(mAudioRecord.getAudioSessionId());
            if (aec == null) {
                Log.e(TAG, "could not enable system AEC: create failed");
                return false;
            }
            aec.setEnabled(true);
            return true;
        } else if (mEchoCancellationMethod.equals("none")) {
            Log.w(TAG, "echocancellation not enabled by user");
        } else {
            Log.w(TAG, "ignoring unknown echocancellation method: " + mEchoCancellationMethod);
        }
        return false;
    }

    /**
     * Starts the recording thread.
     * Not thread-safe.
     */
    public void startRecording() {
        mRecording = true;
        mRecordThread = new Thread(this);
        mRecordThread.start();
    }

    /**
     * Stops the record loop after the current iteration, joining it.
     * Not thread-safe.
     */
    public void stopRecording() {
        if(!mRecording) return;
        mRecording = false;
        try {
            mRecordThread.interrupt();
            mRecordThread.join();
            mRecordThread = null;
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    /**
     * Stops the record loop and waits on it to finish.
     * Releases native audio resources.
     * NOTE: It is not safe to call startRecording after.
     */
    public void shutdown() {
        stopRecording();
        if(mAudioRecord != null) {
            if (aec != null) {
                aec.release();
                aec = null;
            }
            mAudioRecord.release();
            mAudioRecord = null;
        }
    }

    public boolean isRecording() {
        return mRecording;
    }

    /**
     * @return the sample rate used by the AudioRecord instance.
     */
    public int getSampleRate() {
        return mAudioRecord.getSampleRate();
    }

    /**
     * @return the frame size used, varying depending on the sample rate selected.
     */
    public int getFrameSize() {
        return mFrameSize;
    }

    @Override
    public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);

        Log.i(TAG, "started");

        mAudioRecord.startRecording();

        if(mAudioRecord.getState() != AudioRecord.STATE_INITIALIZED)
            return;

        final short[] mAudioBuffer = new short[mFrameSize];
        int consecutiveErrors = 0;
        // We loop when the 'recording' instance var is true instead of checking audio record state because we want to always cleanly shutdown.
        while(mRecording) {
            int shortsRead = (mAudioRecord != null && mAudioRecord.getState() == AudioRecord.STATE_INITIALIZED)
                    ? mAudioRecord.read(mAudioBuffer, 0, mFrameSize)
                    : AudioRecord.ERROR_INVALID_OPERATION;
            if(shortsRead > 0) {
                consecutiveErrors = 0;
                mListener.onAudioInputReceived(mAudioBuffer, mFrameSize);
            } else {
                consecutiveErrors++;
                if (consecutiveErrors == 1 || consecutiveErrors % 10 == 0) {
                    Log.e(TAG, "Error fetching audio! AudioRecord error " + shortsRead);
                }
                if (consecutiveErrors >= 25) {
                    recoverAudioRecord();
                    consecutiveErrors = 0;
                }
                try {
                    Thread.sleep(20);
                } catch (InterruptedException ignored) {
                    if (!mRecording) break;
                }
            }
        }

        if (mAudioRecord != null) {
            try {
                mAudioRecord.stop();
            } catch (IllegalStateException ignored) {
            }
        }

        Log.i(TAG, "stopped");
    }

    private void recoverAudioRecord() {
        if (!mRecording) return;
        Log.w(TAG, "Attempting to recover AudioRecord");
        try {
            if (aec != null) {
                aec.release();
                aec = null;
            }
            if (mAudioRecord != null) {
                try {
                    mAudioRecord.stop();
                } catch (IllegalStateException ignored) {
                }
                mAudioRecord.release();
                mAudioRecord = null;
            }
            for (int i = 0; i < SAMPLE_RATES.length + 1; i++) {
                int sampleRate = i == 0 ? mTargetSampleRate : SAMPLE_RATES[i - 1];
                try {
                    mAudioRecord = setupAudioRecord(sampleRate, mAudioSource);
                    enableEchoCancellation();
                    mAudioRecord.startRecording();
                    Log.i(TAG, "AudioRecord recovered at " + sampleRate + " Hz");
                    break;
                } catch (AudioInitializationException ignored) {
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to recover AudioRecord", e);
        }
    }

    public interface AudioInputListener {
        void onAudioInputReceived(short[] frame, int frameSize);
    }
}
