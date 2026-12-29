package com.hachihi.cast;

import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjection;
import android.os.SystemClock;
import org.webrtc.*;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

/** Capture once per Android consent; fan out the shared VideoTrack to multiple PeerConnections. */
final class PeerEngine implements AutoCloseable {
    private static final long DISCONNECTED_GRACE_MS = 6_000;
    private static final long ICE_COMPLETE_WAIT_MS = 6_000;
    private static final long ICE_GRACE_AFTER_LAN_MS = 1_500;

    private static final class PeerSession {
        final String token;
        PeerConnection pc;
        volatile String state = "CONNECTING";
        volatile long failedAtMs;
        volatile boolean immediateFailure;

        PeerSession(String token) {
            this.token = token;
        }
    }

    private EglBase egl;
    private PeerConnectionFactory factory;
    private SurfaceTextureHelper texture;
    private ScreenCapturerAndroid capture;
    private VideoSource source;
    private VideoTrack track;
    private final Map<String, PeerSession> peers = new LinkedHashMap<>();
    private final Lan.Address lan;
    private final int maxEdge, fps, maxBitrate, minBitrate;
    private int width, height;
    volatile String state = "WAITING";
    private boolean closed;
    private static boolean initialized;

    private static synchronized void init(Context c) {
        if (!initialized) {
            PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(c)
                            .createInitializationOptions());
            initialized = true;
        }
    }

    PeerEngine(Context context, Intent consent, MediaProjection.Callback callback,
               int w, int h, int quality, Lan.Address lan) {
        this.lan = lan;
        maxEdge = quality == 2 ? 1920 : quality == 0 ? 960 : 1280;
        fps = quality == 0 ? 20 : 30;
        maxBitrate = quality == 2 ? 5_000_000 : quality == 0 ? 1_500_000 : 3_000_000;
        minBitrate = quality == 2 ? 600_000 : quality == 0 ? 250_000 : 400_000;
        try {
            init(context);
            egl = EglBase.create();
            factory = PeerConnectionFactory.builder()
                    .setVideoEncoderFactory(
                            new DefaultVideoEncoderFactory(egl.getEglBaseContext(), true, true))
                    .setVideoDecoderFactory(
                            new DefaultVideoDecoderFactory(egl.getEglBaseContext()))
                    .createPeerConnectionFactory();
            texture = SurfaceTextureHelper.create("cast-frames", egl.getEglBaseContext());
            source = factory.createVideoSource(true);
            capture = new ScreenCapturerAndroid(consent, callback);
            capture.initialize(texture, context, source.getCapturerObserver());
            int[] size = scaled(w, h);
            width = size[0];
            height = size[1];
            source.adaptOutputFormat(width, height, fps);
            capture.startCapture(width, height, fps);
            track = factory.createVideoTrack("hachihi-screen", source);
        } catch (RuntimeException e) {
            close();
            throw e;
        }
    }

    private int[] scaled(int w, int h) {
        double ratio = Math.min(1.0, (double) maxEdge / Math.max(Math.max(w, h), 1));
        return new int[]{
                Math.max(2, ((int) (w * ratio)) & ~1),
                Math.max(2, ((int) (h * ratio)) & ~1)
        };
    }

    synchronized void resize(int w, int h) {
        if (closed || capture == null || w < 2 || h < 2) return;
        int[] size = scaled(w, h);
        if (size[0] == width && size[1] == height) return;
        width = size[0];
        height = size[1];
        capture.changeCaptureFormat(width, height, fps);
        source.adaptOutputFormat(width, height, fps);
    }

    private boolean isLanCandidate(IceCandidate c) {
        if (c == null || c.sdp == null || lan == null) return false;
        String[] f = c.sdp.split("\\s+");
        if (f.length < 8 || !"typ".equals(f[6]) || !"host".equals(f[7])) return false;
        String ip = f[4];
        if (!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return false;
        try {
            return lan.contains(InetAddress.getByName(ip));
        } catch (Exception ignored) {
            return false;
        }
    }

    private static final class SdpWait implements SdpObserver {
        final CountDownLatch latch = new CountDownLatch(1);
        SessionDescription result;
        String error;

        @Override public void onCreateSuccess(SessionDescription s) { result = s; latch.countDown(); }
        @Override public void onSetSuccess() { latch.countDown(); }
        @Override public void onCreateFailure(String s) { error = s; latch.countDown(); }
        @Override public void onSetFailure(String s) { error = s; latch.countDown(); }

        void await() throws Exception {
            if (!latch.await(5, TimeUnit.SECONDS)) throw new TimeoutException("SDP timeout");
            if (error != null) throw new IllegalStateException(error);
        }
    }

    private void refreshAggregateStateLocked() {
        if (peers.isEmpty()) {
            state = "WAITING";
            return;
        }
        boolean anyConnected = false, anyConnecting = false, anyDisconnected = false;
        String last = "WAITING";
        for (PeerSession ps : peers.values()) {
            last = ps.state;
            if ("CONNECTED".equals(last) || "COMPLETED".equals(last)) anyConnected = true;
            else if ("CONNECTING".equals(last) || "CHECKING".equals(last)) anyConnecting = true;
            else if ("DISCONNECTED".equals(last)) anyDisconnected = true;
        }
        if (anyConnected) state = "CONNECTED";
        else if (anyConnecting) state = "CONNECTING";
        else if (anyDisconnected) state = "DISCONNECTED";
        else state = last;
    }

    private static void closePeer(PeerConnection old) {
        if (old != null) {
            try { old.close(); } catch (Exception ignored) {}
            try { old.dispose(); } catch (Exception ignored) {}
        }
    }

    private void applySenderLimits(RtpSender sender) {
        if (sender == null) return;
        try {
            RtpParameters params = sender.getParameters();
            if (params == null || params.encodings == null || params.encodings.isEmpty()) return;
            for (RtpParameters.Encoding encoding : params.encodings) {
                encoding.maxBitrateBps = maxBitrate;
                encoding.maxFramerate = fps;
            }
            sender.setParameters(params);
        } catch (Exception ignored) {
            // Optional bitrate/framerate hint must never abort WebRTC negotiation.
        }
    }

    String answer(String token, String offer) throws Exception {
        final PeerSession session = new PeerSession(token);
        final PeerConnection pc;
        final CountDownLatch gathered = new CountDownLatch(1);
        final CountDownLatch lanReady = new CountDownLatch(1);

        synchronized (this) {
            if (closed) throw new IllegalStateException("Capture closed");
            PeerSession prev = peers.remove(token);
            if (prev != null) closePeer(prev.pc);

            PeerConnection.RTCConfiguration config =
                    new PeerConnection.RTCConfiguration(Collections.emptyList());
            config.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
            config.continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_ONCE;

            pc = factory.createPeerConnection(config, new PeerConnection.Observer() {
                @Override public void onSignalingChange(PeerConnection.SignalingState s) {}

                @Override public void onIceConnectionChange(PeerConnection.IceConnectionState s) {
                    synchronized (PeerEngine.this) {
                        if (peers.get(token) != session) return;
                        session.state = s.name();
                        if (s == PeerConnection.IceConnectionState.FAILED
                                || s == PeerConnection.IceConnectionState.CLOSED) {
                            session.failedAtMs = SystemClock.elapsedRealtime();
                            session.immediateFailure = true;
                        } else if (s == PeerConnection.IceConnectionState.DISCONNECTED) {
                            if (session.failedAtMs == 0) {
                                session.failedAtMs = SystemClock.elapsedRealtime();
                            }
                            session.immediateFailure = false;
                        } else if (s == PeerConnection.IceConnectionState.CONNECTED
                                || s == PeerConnection.IceConnectionState.COMPLETED
                                || s == PeerConnection.IceConnectionState.CHECKING) {
                            session.failedAtMs = 0;
                            session.immediateFailure = false;
                        }
                        refreshAggregateStateLocked();
                    }
                }

                @Override public void onIceConnectionReceivingChange(boolean b) {}

                @Override public void onIceGatheringChange(PeerConnection.IceGatheringState s) {
                    if (s == PeerConnection.IceGatheringState.COMPLETE) {
                        gathered.countDown();
                        lanReady.countDown();
                    }
                }

                @Override public void onIceCandidate(IceCandidate c) {
                    if (isLanCandidate(c)) lanReady.countDown();
                }

                @Override public void onIceCandidatesRemoved(IceCandidate[] c) {}
                @Override public void onAddStream(MediaStream s) {}
                @Override public void onRemoveStream(MediaStream s) {}
                @Override public void onDataChannel(DataChannel c) { c.close(); }
                @Override public void onRenegotiationNeeded() {}
                @Override public void onAddTrack(RtpReceiver r, MediaStream[] s) {}
            });
            if (pc == null) throw new IllegalStateException("Peer unavailable");
            session.pc = pc;
            peers.put(token, session);
            refreshAggregateStateLocked();
        }

        try {
            SdpWait remote = new SdpWait();
            pc.setRemoteDescription(remote,
                    new SessionDescription(SessionDescription.Type.OFFER, offer));
            remote.await();

            RtpSender sender;
            synchronized (this) {
                if (closed || peers.get(token) != session || track == null) {
                    throw new IllegalStateException("Session revoked");
                }
                track.setEnabled(true);
                sender = pc.addTrack(track, Collections.singletonList("hachihi"));
                if (sender == null) throw new IllegalStateException("Video sender unavailable");
            }

            SdpWait create = new SdpWait();
            pc.createAnswer(create, new MediaConstraints());
            create.await();

            SdpWait local = new SdpWait();
            pc.setLocalDescription(local, create.result);
            local.await();

            applySenderLimits(sender);

            if (pc.iceGatheringState() != PeerConnection.IceGatheringState.COMPLETE) {
                // Fast path: once a valid LAN IPv4 candidate appears, give gathering a brief grace
                // window rather than blocking or failing on slow IPv6/mDNS interfaces.
                if (lanReady.await(ICE_COMPLETE_WAIT_MS, TimeUnit.MILLISECONDS)) {
                    gathered.await(ICE_GRACE_AFTER_LAN_MS, TimeUnit.MILLISECONDS);
                } else {
                    gathered.await(4_000, TimeUnit.MILLISECONDS);
                }
            }
            SessionDescription answer;
            synchronized (this) {
                if (closed || peers.get(token) != session) {
                    throw new IllegalStateException("Session revoked");
                }
                answer = pc.getLocalDescription();
            }
            if (answer == null || !answer.description.contains("a=candidate:")) {
                throw new IllegalStateException("No LAN ICE candidate");
            }
            return answer.description;
        } catch (Exception e) {
            disconnect(token);
            throw e;
        }
    }

    /** Returns tokens for all peer connections that failed or stayed disconnected too long. */
    synchronized List<String> staleOwners(long nowElapsed) {
        List<String> stale = new ArrayList<>();
        for (PeerSession ps : peers.values()) {
            long failedAt = ps.failedAtMs;
            if (failedAt != 0 && (ps.immediateFailure || nowElapsed - failedAt >= DISCONNECTED_GRACE_MS)) {
                stale.add(ps.token);
            }
        }
        return stale;
    }

    void disconnect(String token) {
        if (token == null) return;
        PeerSession removed;
        synchronized (this) {
            removed = peers.remove(token);
            refreshAggregateStateLocked();
        }
        if (removed != null) closePeer(removed.pc);
    }

    @Override public void close() {
        List<PeerSession> toClose;
        synchronized (this) {
            if (closed) return;
            closed = true;
            toClose = new ArrayList<>(peers.values());
            peers.clear();
            state = "WAITING";
        }
        for (PeerSession ps : toClose) {
            closePeer(ps.pc);
        }
        synchronized (this) {
            if (track != null) try { track.dispose(); } catch (Exception ignored) {}
            if (capture != null) {
                try { capture.stopCapture(); } catch (Exception ignored) {}
                try { capture.dispose(); } catch (Exception ignored) {}
            }
            if (source != null) try { source.dispose(); } catch (Exception ignored) {}
            if (texture != null) try { texture.dispose(); } catch (Exception ignored) {}
            if (factory != null) try { factory.dispose(); } catch (Exception ignored) {}
            if (egl != null) try { egl.release(); } catch (Exception ignored) {}
        }
    }
}
