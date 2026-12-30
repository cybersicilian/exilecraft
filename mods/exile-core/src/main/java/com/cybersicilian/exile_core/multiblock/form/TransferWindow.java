package com.cybersicilian.exile_core.multiblock.form;

/** A shared per-tick allowance across cached views. Previews never move the window or the latch. */
final class TransferWindow {
    private long tick=Long.MIN_VALUE;
    private int spent;

    int remaining(long now,int limit,int unlimited) {
        if (limit==unlimited) return Integer.MAX_VALUE;
        return Math.max(0,limit-(now==tick?spent:0));
    }

    void commit(long now,int amount) {
        if (amount<=0) return;
        if (now!=tick) { tick=now; spent=0; }
        spent=(int)Math.min(Integer.MAX_VALUE,(long)spent+amount);
    }

    static int room(int percent,int capacity,int stored) {
        if (capacity<=0 || stored<0) return 0;
        return Math.max(0,(int)((long)percent*capacity/100)-stored);
    }

    static int admission(boolean latched,int low,int high,int capacity,int stored) {
        if (latched && low<high && (long)stored*100>(long)low*capacity) return 0;
        return room(high,capacity,stored);
    }
}
