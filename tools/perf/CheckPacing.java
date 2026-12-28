package com.cybersicilian.exile_core.client.perf;

/** Deterministic windows. No client, GL, clock or monitoring agent. Run with assertions. */
public final class CheckPacing {
    private static boolean window(CompactPacing.Window w, int hitches, double cap) {
        boolean result = false;
        // Exactly five seconds. One 110 ms frame replaces eleven 10 ms frames.
        for (int i = 0; i < 500 - 10*hitches; i++)
            result |= w.frame(i < hitches ? 110_000_000 : 10_000_000, true, () -> cap);
        return result;
    }

    public static void main(String[] args) {
        boolean compact = Boolean.getBoolean("exilecraft.compact");
        assert CompactPacing.limit(30) == 30;
        assert CompactPacing.limit(260) == (compact && Boolean.getBoolean("exilecraft.optimize.lightEffects") ? 60 : 260);
        assert CompactPacing.ENABLED == Boolean.parseBoolean(System.getProperty("exilecraft.optimize.framePacing", ""+compact));
        var w = new CompactPacing.Window();
        assert !w.frame(3_000_000_000L,true,()->60);
        for (int i=0;i<4;i++) assert !window(w,1,60) && !w.slow();
        assert !window(w,6,60) && w.slow() && w.p99Millis()==110;
        assert !window(w,6,60);
        assert !w.frame(100_000_000,false,()->60) && !w.slow();
        assert !w.frame(4_000_000_000L,true,()->60);
        assert !window(w,6,60) && !window(w,6,60) && window(w,6,60);
        assert !window(w,0,60) && !w.slow();
        for(int i=0;i<4;i++) assert !window(w,6,10);
        var p=new CompactPacing.Pressure();
        p.sample(-1,0);
        p.sample(100,0);
        assert !p.tight;
        p.sample(100,0);
        assert p.tight;
        for(int i=0;i<4;i++) p.sample(1024L<<20,0);
        assert p.tight;
        for(int i=0;i<3;i++) p.sample(2048L<<20,0);
        assert !p.tight;
        p.sample(-1,180);
        p.sample(-1,360);
        assert p.tight;
        assert CompactPacing.budget(5_000_000, 1,false,false)==5_000_000;
        assert CompactPacing.budget(5_000_000, 1,true,false)==1_500_000;
        assert CompactPacing.budget(5_000_000, 64,false,true)==2_000_000;
        assert CompactPacing.budget(5_000_000, 128,true,true)==5_000_000;
        assert CompactPacing.budget(800_000, 1,true,true)==800_000;
        System.out.println("PASS pacing, recovery, queue limits, session ceiling, Compact="+compact);
    }
}
