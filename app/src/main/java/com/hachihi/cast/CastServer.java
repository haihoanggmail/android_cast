package com.hachihi.cast;

import android.content.Context;
import android.os.SystemClock;
import fi.iki.elonen.NanoHTTPD;
import org.json.JSONObject;
import java.io.*;
import java.net.InetAddress;
import java.util.*;

final class CastServer extends NanoHTTPD {
    private final Context appContext;
    private final PeerEngine engine;
    private final Lan.Address lan;
    private final String origin, host;
    private final Map<String, byte[]> assets = new HashMap<>();
    private final Map<String, String> mimes = new HashMap<>();
    private final SessionGate gate = new SessionGate();
    private volatile boolean closed;

    CastServer(Context context, Lan.Address lan, int port, PeerEngine engine) throws IOException {
        super(lan.host(), port);
        this.appContext = context.getApplicationContext();
        FileTransferStore.SHARED.init(this.appContext);
        this.engine = engine;
        this.lan = lan;
        host = lan.host() + ":" + port;
        origin = "http://" + host;
        load(context, "/", "index.html", "text/html; charset=utf-8");
        load(context, "/app.js", "app.js", "text/javascript; charset=utf-8");
        load(context, "/vendor/qrcode.js", "vendor/qrcode.js", "text/javascript; charset=utf-8");
        load(context, "/style.css", "style.css", "text/css; charset=utf-8");
        load(context, "/icon.svg", "icon.svg", "image/svg+xml");
    }

    private void load(Context c, String path, String filename, String mime) throws IOException {
        try (InputStream in = c.getAssets().open("viewer/" + filename);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) != -1) out.write(b, 0, n);
            assets.put(path, out.toByteArray());
            mimes.put(path, mime);
        }
    }

    String pin() { return gate.pin; }
    String url() { return origin; }
    boolean occupied() { return gate.occupied(); }
    int viewerCount() { return gate.count(); }
    int maxViewers() { return gate.maxViewers(); }

    void tick() {
        long now = SystemClock.elapsedRealtime();
        for (String expired : gate.expireAll(now)) {
            engine.disconnect(expired);
        }
        for (String stale : engine.staleOwners(now)) {
            gate.release(stale);
            engine.disconnect(stale);
        }
    }

    private Response secure(Response r) {
        r.addHeader("Cache-Control", "no-store");
        r.addHeader("X-Content-Type-Options", "nosniff");
        r.addHeader("X-Frame-Options", "DENY");
        r.addHeader("Referrer-Policy", "no-referrer");
        r.addHeader("Content-Security-Policy",
                "default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self'; "
                        + "connect-src 'self'; media-src 'self' blob:; font-src 'self'; "
                        + "object-src 'none'; frame-src 'none'; worker-src 'none'; "
                        + "base-uri 'none'; form-action 'none'; frame-ancestors 'none'");
        return r;
    }

    private Response json(int code, String error) {
        JSONObject obj = new JSONObject();
        try {
            if (error != null) obj.put("error", error);
            else obj.put("ok", true);
        } catch (Exception ignored) {}
        return data(code, obj);
    }

    private Response data(int code, JSONObject obj) {
        Response.Status status = Response.Status.lookup(code);
        return secure(newFixedLengthResponse(
                status == null ? Response.Status.INTERNAL_ERROR : status,
                "application/json; charset=utf-8",
                obj.toString()));
    }

    @Override public Response serve(IHTTPSession s) {
        try {
            if (closed) return json(503, "closed");
            if (!lan.contains(InetAddress.getByName(s.getRemoteIpAddress()))) {
                return json(403, "lan_only");
            }
            Map<String, String> h = s.getHeaders();
            if (!host.equals(h.get("host"))) return json(403, "invalid_host");
            if (s.getMethod() == Method.GET) {
                byte[] bytes = assets.get(s.getUri());
                if (bytes != null) {
                    return secure(newFixedLengthResponse(
                            Response.Status.OK,
                            mimes.get(s.getUri()),
                            new ByteArrayInputStream(bytes),
                            bytes.length));
                }
                if ("/api/status".equals(s.getUri())) {
                    return data(200, new JSONObject()
                            .put("ready", true)
                            .put("occupied", gate.full())
                            .put("viewers", gate.count())
                            .put("maxViewers", gate.maxViewers())
                            .put("version", BuildConfig.VERSION_NAME));
                }
                return json(404, "not_found");
            }
            if (s.getMethod() != Method.POST) return json(405, "method");
            if (!origin.equals(h.get("origin"))) return json(403, "origin");
            if (h.containsKey("transfer-encoding")) return json(400, "transfer_encoding");
            long now = SystemClock.elapsedRealtime();

            // Raw streaming upload (bypasses JSON body size limit, strictly token-authenticated).
            if ("/api/files/upload".equals(s.getUri())) {
                return handleFileUpload(s, h, now);
            }

            String ct = h.get("content-type");
            if (ct == null || !ct.startsWith("application/json")) {
                return json(400, "content_type");
            }
            int length = Integer.parseInt(h.getOrDefault("content-length", "0"));
            if (length < 2 || length > 100_000) return json(400, "request_size");
            Map<String, String> files = new HashMap<>();
            s.parseBody(files);
            JSONObject body = new JSONObject(files.getOrDefault("postData", "{}"));
            if ("/api/offer".equals(s.getUri())) {
                if (closed) return json(503, "closed");
                String pin = body.optString("pin"), offer = body.optString("sdp");
                if (!pin.matches("[0-9]{6}") || offer.length() < 20
                        || offer.length() > 90_000 || !offer.startsWith("v=0")) {
                    return json(400, "bad_offer");
                }
                SessionGate.Pair pair = gate.pair(pin, now);
                if (pair.status != 200) {
                    return json(pair.status, pair.status == 409 ? "busy"
                            : pair.status == 429 ? "rate_limit" : "pin");
                }
                try {
                    String answer = engine.answer(pair.token, Lan.localOffer(offer, lan));
                    if (closed || !gate.touch(pair.token, SystemClock.elapsedRealtime())) {
                        throw new IllegalStateException("Lease expired");
                    }
                    return data(200, new JSONObject()
                            .put("type", "answer")
                            .put("sdp", answer)
                            .put("token", pair.token)
                            .put("viewers", gate.count())
                            .put("maxViewers", gate.maxViewers()));
                } catch (Exception e) {
                    gate.release(pair.token);
                    engine.disconnect(pair.token);
                    String reason = e.getClass().getSimpleName()
                            + (e.getMessage() == null ? "" : ": " + e.getMessage());
                    if (reason.length() > 140) reason = reason.substring(0, 140);
                    CastService.error = "OFFER: " + reason;
                    JSONObject err = new JSONObject();
                    try {
                        err.put("error", "negotiation");
                        err.put("detail", reason);
                    } catch (Exception ignored) {}
                    return data(503, err);
                }
            }
            String token = body.optString("token");
            if ("/api/heartbeat".equals(s.getUri())) {
                if (!gate.touch(token, now)) return json(401, "expired");
                return data(200, new JSONObject()
                        .put("ok", true)
                        .put("state", engine.state)
                        .put("viewers", gate.count())
                        .put("maxViewers", gate.maxViewers()));
            }
            if ("/api/leave".equals(s.getUri())) {
                if (gate.release(token)) engine.disconnect(token);
                return json(200, null);
            }
            if (s.getUri().startsWith("/api/draw/")) {
                if (!gate.touch(token, now)) return json(401, "expired");
                if ("/api/draw/state".equals(s.getUri())) {
                    long since = body.optLong("since", -1L);
                    return data(200, DrawStore.SHARED.snapshotJson(since));
                }
                if ("/api/draw/stroke".equals(s.getUri())) {
                    org.json.JSONArray ptsJson = body.optJSONArray("points");
                    if (ptsJson == null || ptsJson.length() < 2
                            || ptsJson.length() > DrawStore.MAX_POINTS * 2) {
                        return json(400, "bad_stroke");
                    }
                    float[] pts = new float[ptsJson.length()];
                    for (int i = 0; i < ptsJson.length(); i++) {
                        pts[i] = (float) ptsJson.optDouble(i, 0.0);
                    }
                    String color = body.optString("color", "#EF4444");
                    float width = (float) body.optDouble("width", 0.008);
                    boolean eraser = body.optBoolean("eraser", false);
                    DrawStore.Stroke stroke = DrawStore.SHARED.addStroke(color, width, eraser, "pc", pts);
                    if (stroke == null) return json(400, "bad_stroke");
                    return data(200, new JSONObject()
                            .put("ok", true)
                            .put("id", stroke.id)
                            .put("version", DrawStore.SHARED.version()));
                }
                if ("/api/draw/action".equals(s.getUri())) {
                    String action = body.optString("action");
                    if ("undo".equals(action)) {
                        DrawStore.SHARED.undo("pc");
                    } else if ("clear".equals(action)) {
                        DrawStore.SHARED.clear();
                    } else {
                        return json(400, "bad_action");
                    }
                    return data(200, new JSONObject()
                            .put("ok", true)
                            .put("version", DrawStore.SHARED.version()));
                }
            }
            if (s.getUri().startsWith("/api/files/")) {
                if (!gate.touch(token, now)) return json(401, "expired");
                if ("/api/files/state".equals(s.getUri())) {
                    long since = body.optLong("since", -1L);
                    return data(200, FileTransferStore.SHARED.snapshotJson(since));
                }
                if ("/api/files/download".equals(s.getUri())) {
                    return handleFileDownload(s, body);
                }
                if ("/api/files/delete".equals(s.getUri())) {
                    String id = body.optString("id");
                    boolean ok = FileTransferStore.SHARED.removeFile(id);
                    return data(200, new JSONObject()
                            .put("ok", ok)
                            .put("version", FileTransferStore.SHARED.version()));
                }
                if ("/api/files/clear-history".equals(s.getUri())) {
                    FileTransferStore.SHARED.clearHistory();
                    return data(200, new JSONObject()
                            .put("ok", true)
                            .put("version", FileTransferStore.SHARED.version()));
                }
            }
            return json(404, "not_found");
        } catch (Exception e) {
            return json(400, "invalid_request");
        }
    }

    private String decodeHeader(Map<String, String> h, String key, String fallback) {
        String raw = h.get(key);
        if (raw == null || raw.trim().isEmpty()) return fallback;
        try {
            return java.net.URLDecoder.decode(raw, "UTF-8");
        } catch (Exception e) {
            return fallback;
        }
    }

    private String viewerLabel(String requestedName, String remoteIp) {
        String cleanIp = (remoteIp == null || remoteIp.trim().isEmpty()) ? "LAN" : remoteIp.trim();
        if (requestedName != null && !requestedName.trim().isEmpty()) {
            return FileTransferStore.sanitizeLabel(requestedName + " (" + cleanIp + ")", "PC (" + cleanIp + ")");
        }
        return "PC (" + cleanIp + ")";
    }

    private Response handleFileUpload(IHTTPSession s, Map<String, String> h, long now) {
        String token = h.getOrDefault("x-token", "");
        if (!gate.touch(token, now)) {
            Response r = json(401, "expired");
            r.addHeader("Connection", "close");
            return r;
        }
        String rawName = decodeHeader(h, "x-file-name", "file");
        String deviceName = decodeHeader(h, "x-device-name", "");
        String mime = h.getOrDefault("content-type", "application/octet-stream");
        String sender = viewerLabel(deviceName, s.getRemoteIpAddress());
        String receiver = FileTransferStore.androidDeviceName();

        long contentLength;
        try {
            contentLength = Long.parseLong(h.getOrDefault("content-length", "0"));
        } catch (NumberFormatException e) {
            contentLength = -1;
        }
        if (contentLength <= 0) {
            FileTransferStore.SHARED.recordHistory(rawName, 0, sender, receiver, false, "Empty file");
            Response r = json(400, "empty_file");
            r.addHeader("Connection", "close");
            return r;
        }
        if (contentLength > FileTransferStore.MAX_FILE_BYTES) {
            FileTransferStore.SHARED.recordHistory(rawName, contentLength, sender, receiver,
                    false, "File exceeds 200 MB limit");
            Response r = json(413, "file_too_large");
            r.addHeader("Connection", "close");
            return r;
        }
        try {
            FileTransferStore.FileEntry entry = FileTransferStore.SHARED.saveUploadStream(
                    appContext, s.getInputStream(), contentLength, rawName, mime, sender, receiver);
            Response r = data(200, new JSONObject()
                    .put("ok", true)
                    .put("id", entry.id)
                    .put("name", entry.name)
                    .put("sizeBytes", entry.sizeBytes)
                    .put("version", FileTransferStore.SHARED.version()));
            r.addHeader("Connection", "close");
            return r;
        } catch (Exception e) {
            Response r = json(500, "upload_failed");
            r.addHeader("Connection", "close");
            return r;
        }
    }

    private Response handleFileDownload(IHTTPSession s, JSONObject body) {
        String id = body.optString("id");
        String deviceName = body.optString("deviceName", "");
        String target = viewerLabel(deviceName, s.getRemoteIpAddress());
        FileTransferStore.FileEntry entry = FileTransferStore.SHARED.findFile(id);
        if (entry == null || !entry.file.isFile()) {
            FileTransferStore.SHARED.recordHistory("file", 0, "—", target, false, "File not found");
            return json(404, "not_found");
        }
        try {
            FileInputStream fis = new FileInputStream(entry.file);
            long len = entry.file.length();
            Response r = secure(newFixedLengthResponse(
                    Response.Status.OK, "application/octet-stream", fis, len));
            String asciiName = entry.name.replaceAll("[^A-Za-z0-9._-]", "_");
            String utf8Name = java.net.URLEncoder.encode(entry.name, "UTF-8").replace("+", "%20");
            r.addHeader("Content-Disposition",
                    "attachment; filename=\"" + asciiName + "\"; filename*=UTF-8''" + utf8Name);
            r.addHeader("Connection", "close");
            FileTransferStore.SHARED.recordHistory(entry.name, len, entry.sender, target, true, "");
            return r;
        } catch (Exception e) {
            FileTransferStore.SHARED.recordHistory(entry.name, entry.sizeBytes, entry.sender,
                    target, false, e.getMessage());
            return json(500, "download_failed");
        }
    }

    @Override public void stop() {
        closed = true;
        super.stop();
    }
}
