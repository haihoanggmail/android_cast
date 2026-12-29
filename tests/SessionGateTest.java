package com.hachihi.cast;

import java.util.List;

public class SessionGateTest {
    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        System.out.println("PASS " + name);
    }

    public static void main(String[] args) {
        SessionGate g = new SessionGate();
        long t = 1000;
        check(g.pin.matches("[0-9]{6}"), "six-digit PIN");
        check(g.maxViewers() == SessionGate.MAX_VIEWERS, "default max viewers is 6");
        check(g.pair("invalid", t).status == 401, "invalid PIN rejected");

        String[] tokens = new String[SessionGate.MAX_VIEWERS];
        for (int i = 0; i < tokens.length; i++) {
            SessionGate.Pair p = g.pair(g.pin, t + 1 + i);
            check(p.status == 200 && p.token.matches("[a-f0-9]{48}"), "viewer " + (i + 1) + " paired");
            tokens[i] = p.token;
        }
        check(g.count() == SessionGate.MAX_VIEWERS && g.full(), "gate is full at max viewers");
        check(g.pair(g.pin, t + 20).status == 409, "viewer above limit rejected with 409");
        check(!g.release("bad"), "wrong token cannot release");
        check(!g.touch("bad", t + 21), "wrong token cannot touch");

        // Keep viewer 0 alive while others expire.
        check(g.touch(tokens[0], t + 10_000), "heartbeat extends viewer 1 lease");
        List<String> expired = g.expireAll(t + 1 + SessionGate.LEASE_MS + 10);
        check(expired.size() == SessionGate.MAX_VIEWERS - 1, "stale viewers expire independently");
        check(g.count() == 1 && !g.full(), "active viewer survives expiry");

        SessionGate.Pair pNext = g.pair(g.pin, t + 40_000);
        check(pNext.status == 200 && !pNext.token.equals(tokens[0]), "new viewer joins freed slot");
        check(g.count() == 2, "two viewers active");
        check(g.release(pNext.token), "valid viewer releases");
        check(g.release(tokens[0]), "first viewer releases");
        check(!g.occupied() && g.count() == 0, "gate empty after all release");

        SessionGate g2 = new SessionGate();
        for (int i = 0; i < 5; i++) {
            check(g2.pair("invalid", t + i).status == 401, "wrong guess " + (i + 1));
        }
        check(g2.pair(g2.pin, t + 6).status == 429, "rate limit even correct PIN");
        check(g2.pair(g2.pin, t + SessionGate.WINDOW_MS + 1).status == 200, "rate limit resets");
        System.out.println("ALL TESTS PASSED");
    }
}
