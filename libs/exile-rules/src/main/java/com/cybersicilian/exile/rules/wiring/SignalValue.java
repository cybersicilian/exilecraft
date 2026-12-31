package com.cybersicilian.exile.rules.wiring;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Signed thousandths in the named unit. Resource identifiers are part of the unit,
 * so a litre of water never becomes a litre of fuel. An empty unit is a scalar.
 * Values outside the range are unavailable, never wrapped or silently clamped.
 */
public record SignalValue(long milli, String unit, Fault fault) {
    public enum Fault { NONE, MISSING, DISCONNECTED, CONFLICT, WRONG_UNIT, DIVIDE_BY_ZERO, OVERFLOW, INVALID, LIMIT, STARTING }
    public static final long SCALE=1_000;
    public static final String FLAG="bool";
    public static final SignalValue MISSING=error(Fault.MISSING);
    public static final SignalValue STARTING=error(Fault.STARTING);
    public static final SignalValue ZERO=scalar(0);
    public static final SignalValue TRUE=new SignalValue(SCALE,FLAG,Fault.NONE);
    public static final SignalValue FALSE=new SignalValue(0,FLAG,Fault.NONE);
    private static final Pattern DECIMAL=Pattern.compile("-?[0-9]{1,16}(?:[.][0-9]{1,3})?");

    public SignalValue {
        Objects.requireNonNull(fault);
        if (unit.length()>256 || fault!=Fault.NONE && (milli!=0 || !unit.isEmpty())
                || FLAG.equals(unit) && milli!=0 && milli!=SCALE)
            throw new IllegalArgumentException("Invalid signal");
    }

    public static SignalValue error(Fault why) {
        if (why==Fault.NONE) throw new IllegalArgumentException("Missing reason");
        return new SignalValue(0,"",why);
    }

    public static SignalValue of(long n,String unit) {
        try { return fixed(Math.multiplyExact(n,SCALE),unit); }
        catch (ArithmeticException e) { return error(Fault.OVERFLOW); }
    }

    public static SignalValue fixed(long n,String unit) {
        return new SignalValue(n,unit,Fault.NONE);
    }

    public static SignalValue scalar(long n) { return of(n,""); }
    public static SignalValue flag(boolean b) { return b?TRUE:FALSE; }
    public boolean ok() { return fault==Fault.NONE; }
    public boolean active() { return ok() && milli!=0; }

    public static SignalValue literal(String text) {
        if (text.length()>21 || !DECIMAL.matcher(text).matches()) return error(Fault.INVALID);
        try { return fixed(new BigDecimal(text).movePointRight(3).longValueExact(),""); }
        catch (ArithmeticException e) { return error(Fault.OVERFLOW); }
    }

    public String display() {
        if (!ok()) return "∅ "+fault.name();
        if (unit.equals(FLAG)) return active()?"1":"0";
        return BigDecimal.valueOf(milli,3).stripTrailingZeros().toPlainString()+(unit.isEmpty()?"":" "+unit);
    }

    public boolean compatible(SignalValue b) {
        return unit.equals(b.unit) || unit.isEmpty() || b.unit.isEmpty();
    }

    /** Contributions to one channel. Scalars never assume the unit of another source.
     * Flags and enumerated codes require consensus. */
    public SignalValue merge(SignalValue b) {
        if (!ok()) return this;
        if (!b.ok()) return b;
        if (!unit.equals(b.unit)) return error(Fault.WRONG_UNIT);
        if (unit.equals(FLAG) || unit.startsWith("enum:")) return milli==b.milli?this:error(Fault.CONFLICT);
        try { return fixed(Math.addExact(milli,b.milli),unit); }
        catch (ArithmeticException e) { return error(Fault.OVERFLOW); }
    }
}
