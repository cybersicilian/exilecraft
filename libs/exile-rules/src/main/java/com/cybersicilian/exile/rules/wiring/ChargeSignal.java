package com.cybersicilian.exile.rules.wiring;

/** Integer joules. Missing telemetry is distinct from an empty battery.
 * Limit one aggregate to 8192 store identities, each backed by a 32-bit FE handler. */
public record ChargeSignal(long joules, long capacity, int sources) {
    public static final ChargeSignal NONE = new ChargeSignal(0,0,0);
    public ChargeSignal {
        if (sources<0 || sources>8192 || joules<0 || capacity<joules || capacity>Long.MAX_VALUE/100
                || (sources==0)!=(capacity==0)) throw new IllegalArgumentException("Invalid charge");
    }
    public ChargeSignal plus(ChargeSignal other) {
        return new ChargeSignal(joules+other.joules,capacity+other.capacity,sources+other.sources);
    }
    public boolean demand(boolean previous,int low,int high) {
        if (low<0 || low>=high || high>100) throw new IllegalArgumentException("Invalid thresholds");
        if (sources==0) return false;
        return previous ? joules*100<capacity*high : joules*100<=capacity*low;
    }
    public int analog() { return joules==0 ? 0 : 1+(int)(joules*14/capacity); }
}
