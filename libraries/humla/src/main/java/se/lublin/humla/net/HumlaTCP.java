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

package se.lublin.humla.net;

import android.net.SSLCertificateSocketFactory;
import android.os.Build;
import android.util.Log;

import com.google.protobuf.Message;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketException;
import java.security.cert.X509Certificate;

import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSocket;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import se.lublin.humla.util.HumlaException;

/**
 * Class to maintain and interface with the TCP connection to a Mumble server.
 * Parses Mumble protobuf packets according to the Mumble protocol specification.
 */
public class HumlaTCP extends HumlaNetworkThread {
    private static final String TAG = HumlaTCP.class.getName();
    private static final int HANDSHAKE_SO_TIMEOUT_MS = 15_000;
    private static final int READ_SO_TIMEOUT_MS = 25_000;
    private static final int MAX_PENDING_TUNNEL_PACKETS = 8;
    private final HumlaSSLSocketFactory mSocketFactory;
    private String mHost;
    private int mPort;
    private boolean mUseTor;
    private volatile SSLSocket mTCPSocket;
    private DataInputStream mDataInput;
    private DataOutputStream mDataOutput;
    private volatile boolean mRunning;
    private volatile boolean mConnected;
    private volatile boolean mUserDisconnected;
    private final AtomicBoolean mDisconnectNotified = new AtomicBoolean(false);
    private final AtomicInteger mPendingTunnelPackets = new AtomicInteger(0);
    private TCPConnectionListener mListener;

    public HumlaTCP(HumlaSSLSocketFactory socketFactory) {
        mSocketFactory = socketFactory;
    }

    public void setTCPConnectionListener(TCPConnectionListener listener) {
        mListener = listener;
    }

    public void connect(String host, int port, boolean useTor) throws ConnectException {
        if(mRunning) throw new ConnectException("TCP connection already established!");
        mHost = host;
        mPort = port;
        mUseTor = useTor;
        startThreads();
    }

    public boolean isRunning() {
        return mRunning;
    }

    public void run() {
        if (mUserDisconnected) {
            notifyDisconnectedOnce();
            return;
        }
        mRunning = true;
        try {
            Log.i(TAG, "Connecting");

            if(mUseTor)
                mTCPSocket = mSocketFactory.createTorSocket(mHost, mPort, HumlaConnection.TOR_HOST, HumlaConnection.TOR_PORT);
            else
                mTCPSocket = mSocketFactory.createSocket(mHost, mPort);

            if (mUserDisconnected) {
                closeSocketQuietly();
                return;
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) { // SNI support requires at least API 17
                SSLCertificateSocketFactory scsf = (SSLCertificateSocketFactory) SSLCertificateSocketFactory.getDefault(0);
                scsf.setHostname(mTCPSocket, mHost);
            }

            mTCPSocket.setTcpNoDelay(true);
            mTCPSocket.setKeepAlive(true);
            mTCPSocket.setSoTimeout(HANDSHAKE_SO_TIMEOUT_MS);
            mTCPSocket.startHandshake();
            mTCPSocket.setSoTimeout(READ_SO_TIMEOUT_MS);

            Log.v(TAG, "Started handshake");

            mDataInput = new DataInputStream(mTCPSocket.getInputStream());
            mDataOutput = new DataOutputStream(mTCPSocket.getOutputStream());

            Log.v(TAG, "Now listening");
            mConnected = true;

            if(mListener != null) {
                executeOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        TCPConnectionListener listener = mListener;
                        if (listener != null && mConnected) {
                            listener.onTCPConnectionEstablished();
                        }
                    }
                });
            }

            while(mConnected) {
                final short messageType = mDataInput.readShort();
                final int messageLength = mDataInput.readInt();
                if (messageLength < 0 || messageLength > 16 * 1024 * 1024) {
                    throw new IOException("Invalid TCP packet length: " + messageLength);
                }
                final byte[] data = new byte[messageLength];
                mDataInput.readFully(data);

                if (messageType < 0 || messageType > (HumlaTCPMessageType.values().length - 1)) {
                    Log.w(TAG, "Got unsupported messageType: " + messageType);
                    continue;
                }

                final HumlaTCPMessageType tcpMessageType = HumlaTCPMessageType.values()[messageType];
                final TCPConnectionListener listener = mListener;
                if (listener != null) {
                    if (tcpMessageType == HumlaTCPMessageType.UDPTunnel) {
                        // Deliver incoming voice directly on the read thread to avoid UI thread stutter.
                        listener.onTCPMessageReceived(tcpMessageType, messageLength, data);
                    } else {
                        executeOnMainThread(new Runnable() {
                            @Override
                            public void run() {
                                TCPConnectionListener target = mListener;
                                if (target != null) {
                                    target.onTCPMessageReceived(tcpMessageType, messageLength, data);
                                }
                            }
                        });
                    }
                }
            }
        } catch (SocketException e) {
            error("Could not open a connection to the host", e);
        } catch (SSLHandshakeException e) {
            // Try and verify certificate manually.
            if(mSocketFactory.getServerChain() != null && mListener != null) {
                if(!mRunning || mUserDisconnected) return;
                if (mDisconnectNotified.compareAndSet(false, true)) {
                    executeOnMainThread(new Runnable() {
                        @Override
                        public void run() {
                            TCPConnectionListener listener = mListener;
                            if (listener != null) {
                                listener.onTLSHandshakeFailed(mSocketFactory.getServerChain());
                            }
                        }
                    });
                }
            } else {
                error("Could not verify host certificate", e);
            }
        } catch (IOException e) {
            error("An error occurred when communicating with the host", e);
        } finally {
            mConnected = false;
            closeStreamsAndSocketQuietly();
            mRunning = false;
            notifyDisconnectedOnce();
            stopThreads();
        }
    }

    /**
     * Attempts to send a protobuf message over TCP. Thread-safe, executes on a single threaded executor.
     * @param message The message to send.
     * @param messageType The type of the message to send.
     */
    public void sendMessage(final Message message, final HumlaTCPMessageType messageType) {
        if (!mConnected || mUserDisconnected) {
            return;
        }
        executeOnSendThread(new Runnable() {
            @Override
            public void run() {
                if (!mConnected || mUserDisconnected || mDataOutput == null) {
                    return;
                }
                if (!HumlaConnection.UNLOGGED_MESSAGES.contains(messageType))
                    Log.v(TAG, "OUT: " + messageType);
                try {
                    mDataOutput.writeShort(messageType.ordinal());
                    mDataOutput.writeInt(message.getSerializedSize());
                    message.writeTo(mDataOutput);
                    mDataOutput.flush();
                } catch (IOException e) {
                    error("Connection lost while sending data", e);
                    closeSocketQuietly();
                }
            }
        });
    }
    /**
     * Attempts to send a protobuf message over TCP. Thread-safe, executes on a single threaded executor.
     * @param message The data to send.
     * @param length The length of the byte array.
     * @param messageType The type of the message to send.
     */
    public void sendMessage(final byte[] message, final int length, final HumlaTCPMessageType messageType) {
        if (!mConnected || mUserDisconnected) {
            return;
        }
        final boolean isVoiceTunnel = messageType == HumlaTCPMessageType.UDPTunnel;
        if (isVoiceTunnel) {
            if (mPendingTunnelPackets.incrementAndGet() > MAX_PENDING_TUNNEL_PACKETS) {
                mPendingTunnelPackets.decrementAndGet();
                return;
            }
        }
        executeOnSendThread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!mConnected || mUserDisconnected || mDataOutput == null) {
                        return;
                    }
                    if (!HumlaConnection.UNLOGGED_MESSAGES.contains(messageType))
                        Log.v(TAG, "OUT: " + messageType);
                    mDataOutput.writeShort(messageType.ordinal());
                    mDataOutput.writeInt(length);
                    mDataOutput.write(message, 0, length);
                    mDataOutput.flush();
                } catch (IOException e) {
                    error("Connection lost while sending data", e);
                    closeSocketQuietly();
                } finally {
                    if (isVoiceTunnel) {
                        mPendingTunnelPackets.decrementAndGet();
                    }
                }
            }
        });
    }

    /**
     * Attempts to disconnect gracefully without blocking behind stalled writers.
     * Closes the socket right away so the TCP FIN is transmitted immediately.
     */
    public void disconnect() {
        mUserDisconnected = true;
        mRunning = false;
        mConnected = false;

        closeSocketNow();
        notifyDisconnectedOnce();
    }

    private void notifyDisconnectedOnce() {
        if (mDisconnectNotified.compareAndSet(false, true) && mListener != null) {
            executeOnMainThread(new Runnable() {
                @Override
                public void run() {
                    TCPConnectionListener listener = mListener;
                    if (listener != null) {
                        listener.onTCPConnectionDisconnect();
                    }
                }
            });
        }
    }

    private void closeSocketNow() {
        final SSLSocket socket = mTCPSocket;
        if (socket == null) {
            return;
        }
        Thread closer = new Thread(new Runnable() {
            @Override
            public void run() {
                closeSocketQuietly();
            }
        }, "HumlaTCPClose");
        closer.start();
        try {
            closer.join(250);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private void closeSocketQuietly() {
        SSLSocket socket = mTCPSocket;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void closeStreamsAndSocketQuietly() {
        try {
            if (mDataInput != null) mDataInput.close();
        } catch (IOException ignored) {
        }
        try {
            if (mDataOutput != null) mDataOutput.close();
        } catch (IOException ignored) {
        }
        closeSocketQuietly();
    }

    private void error(String desc, Exception e) {
        if (!mRunning || mUserDisconnected)
            return; // Don't handle errors post-disconnection.
        if (!mDisconnectNotified.compareAndSet(false, true)) {
            return;
        }
        final HumlaException ce = new HumlaException(desc, e,
                HumlaException.HumlaDisconnectReason.CONNECTION_ERROR);
        if(mListener != null)
            executeOnMainThread(new Runnable() {
                @Override
                public void run() {
                    TCPConnectionListener listener = mListener;
                    if (listener != null) {
                        listener.onTCPConnectionFailed(ce);
                    }
                }
            });
    }

    public interface TCPConnectionListener {
        public void onTCPConnectionEstablished();
        public void onTLSHandshakeFailed(X509Certificate[] chain);
        public void onTCPConnectionFailed(HumlaException e);
        public void onTCPConnectionDisconnect();
        public void onTCPMessageReceived(HumlaTCPMessageType type, int length, byte[] data);
    }
}
