package com.cybersicilian.exile.rules.multiblock.upgrade;

/** Add physically installed assemblies to the existing additive upgrade rule.
 * Multiplying pre-inverted fuel or duration factors would double count each bank.
 * Storage and distinct equipped heads remain additive. Drive improvements beyond
 * one full extra base rate give diminishing returns, without a slot cutoff. */
public final class MountedStats {
    private double speed, efficiency, capacity, extraYield;
    private long heads, count;

    public void add(UpgradeEffect effect,int installed) {
        if (installed<1 || effect.equals(UpgradeEffect.NONE)) return;
        speed+=installed*effect.speed();
        efficiency+=installed*effect.efficiency();
        capacity+=installed*effect.capacity();
        extraYield+=installed*effect.yield();
        heads+=(long)installed*effect.chambers();
        count+=installed;
    }
    private static double gain(double v) {
        return v<=1?v:1+Math.log(v);
    }
    public UpgradeStats addTo(UpgradeStats original) {
        if (count==0) return original;
        double work=1/(1/original.workTime()+gain(speed));
        double old=original.fuel()>1?1-original.fuel():1/original.fuel()-1;
        double fuel=old+gain(efficiency);
        return new UpgradeStats(work,fuel<0?1-fuel:1/(1+fuel),original.capacity()+capacity,
                (int)Math.min(Integer.MAX_VALUE,original.jobs()+heads),Math.min(1,original.yield()+extraYield),
                (int)Math.min(Integer.MAX_VALUE,original.count()+count));
    }
}
