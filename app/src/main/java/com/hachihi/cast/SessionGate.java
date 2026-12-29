package com.hachihi.cast;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Multi-viewer pairing (up to MAX_VIEWERS), bounded PIN guesses and per-viewer heartbeat leases. */
final class SessionGate {
    static final int MAX_VIEWERS = 6;
    static final long LEASE_MS = 35_000, WINDOW_MS = 60_000;
    private static final int MAX_FAILURES = 5;
    private final SecureRandom random = new SecureRandom();
    private final int maxViewers;
    final String pin = String.format(Locale.US, "%06d", random.nextInt(1_000_000));
    private final Map<String, Long> sessions = new LinkedHashMap<>();
    private long windowStart;
    private int failures;

    SessionGate() {
        this(MAX_VIEWERS);
    }

    SessionGate(int maxViewers) {
        this.maxViewers = Math.max(1, maxViewers);
    }

    static final class Pair {
        final int status;
        final String token;
        Pair(int status, String token) { this.status = status; this.token = token; }
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }

    private String findTokenKey(String candidate) {
        if (candidate == null) return null;
        String match = null;
        for (String key : sessions.keySet()) {
            if (constantTimeEquals(key, candidate)) {
                match = key;
            }
        }
        return match;
    }

    synchronized Pair pair(String supplied, long now) {
        purgeExpiredLocked(now);
        if (sessions.size() >= maxViewers) return new Pair(409, null);
        if (windowStart == 0 || now - windowStart >= WINDOW_MS) {
            windowStart = now;
            failures = 0;
        }
        if (failures >= MAX_FAILURES) return new Pair(429, null);
        if (!constantTimeEquals(pin, supplied)) {
            failures++;
            return new Pair(401, null);
        }
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        StringBuilder b = new StringBuilder(48);
        for (byte v : bytes) b.append(String.format(Locale.US, "%02x", v & 255));
        String token = b.toString();
        sessions.put(token, now);
        failures = 0;
        windowStart = 0;
        return new Pair(200, token);
    }

    synchronized boolean touch(String candidate, long now) {
        String key = findTokenKey(candidate);
        if (key == null) return false;
        Long last = sessions.get(key);
        if (last == null || now - last >= LEASE_MS) return false;
        sessions.put(key, now);
        return true;
    }

    synchronized boolean release(String candidate) {
        String key = findTokenKey(candidate);
        if (key == null) return false;
        sessions.remove(key);
        return true;
    }

    private List<String> purgeExpiredLocked(long now) {
        List<String> expired = new ArrayList<>();
        Iterator<Map.Entry<String, Long>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Long> e = it.next();
            if (now - e.getValue() >= LEASE_MS) {
                expired.add(e.getKey());
                it.remove();
            }
        }
        return expired;
    }

    synchronized List<String> expireAll(long now) {
        return purgeExpiredLocked(now);
    }

    synchronized String expire(long now) {
        List<String> expired = purgeExpiredLocked(now);
        return expired.isEmpty() ? null : expired.get(0);
    }

    synchronized int count() { return sessions.size(); }
    synchronized int maxViewers() { return maxViewers; }
    synchronized boolean full() { return sessions.size() >= maxViewers; }
    synchronized boolean occupied() { return !sessions.isEmpty(); }
}
