package com.hachihi.cast;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;

/** Single-viewer pairing, bounded PIN guesses and heartbeat lease. No persistent secrets. */
final class SessionGate {
    static final long LEASE_MS = 35_000, WINDOW_MS = 60_000;
    private static final int MAX_FAILURES = 5;
    private final SecureRandom random = new SecureRandom();
    final String pin = String.format(Locale.US, "%06d", random.nextInt(1_000_000));
    private String token;
    private long lastSeen, windowStart;
    private int failures;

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

    synchronized Pair pair(String supplied, long now) {
        if (token != null) return new Pair(409, null);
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
        token = b.toString();
        lastSeen = now;
        failures = 0;
        windowStart = 0;
        return new Pair(200, token);
    }

    synchronized boolean touch(String candidate, long now) {
        if (token == null || !constantTimeEquals(token, candidate) || now - lastSeen >= LEASE_MS) {
            return false;
        }
        lastSeen = now;
        return true;
    }

    synchronized boolean release(String candidate) {
        if (token == null || !constantTimeEquals(token, candidate)) return false;
        token = null;
        return true;
    }

    synchronized String expire(long now) {
        if (token != null && now - lastSeen >= LEASE_MS) {
            String old = token;
            token = null;
            return old;
        }
        return null;
    }

    synchronized boolean occupied() { return token != null; }
}
