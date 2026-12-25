package com.hachihi.cast;
public class SessionGateTest {
    private static void check(boolean condition,String name){if(!condition)throw new AssertionError(name);System.out.println("PASS "+name);}
    public static void main(String[] args){
        SessionGate g=new SessionGate();long t=1000;
        check(g.pin.matches("[0-9]{6}"),"six-digit PIN");
        check(g.pair("invalid",t).status==401,"invalid PIN rejected");
        SessionGate.Pair p=g.pair(g.pin,t+1);
        check(p.status==200&&p.token.matches("[a-f0-9]{48}"),"valid PIN creates random 192-bit token");
        check(g.pair(g.pin,t+2).status==409,"one viewer only");
        check(!g.release("bad"),"wrong token cannot release");
        check(!g.touch("bad",t+3),"wrong token cannot touch");
        check(g.touch(p.token,t+5000),"heartbeat extends lease");
        check(g.expire(t+SessionGate.LEASE_MS)==null,"lease survives heartbeat");
        check(p.token.equals(g.expire(t+5000+SessionGate.LEASE_MS)),"stale viewer expires");
        SessionGate.Pair p2=g.pair(g.pin,t+50_000);
        check(p2.status==200&&!p2.token.equals(p.token),"new viewer has different token");
        check(g.release(p2.token),"valid viewer releases");
        SessionGate g2=new SessionGate();
        for(int i=0;i<5;i++)check(g2.pair("invalid",t+i).status==401,"wrong guess "+(i+1));
        check(g2.pair(g2.pin,t+6).status==429,"rate limit even correct PIN");
        check(g2.pair(g2.pin,t+SessionGate.WINDOW_MS+1).status==200,"rate limit resets");
        System.out.println("ALL TESTS PASSED");
    }
}
