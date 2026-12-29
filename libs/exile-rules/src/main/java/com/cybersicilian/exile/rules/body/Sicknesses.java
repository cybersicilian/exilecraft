package com.cybersicilian.exile.rules.body;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * A player's sicknesses (Design tab: Sickness). Exposure builds from 0 to 1 (each system reports its own exposure,
 * already scaled by perks such as Deep Lungs or Steady Hands and backgrounds such as Weak lungs); at 1 the sickness
 * sets in and runs until cured or until it wears off.
 */
public final class Sicknesses {
    private final Map<Sickness, Double> exposure = new EnumMap<>(Sickness.class);
    private final Map<Sickness, Double> remaining = new EnumMap<>(Sickness.class);

    private final Set<Sickness> relieved = EnumSet.noneOf(Sickness.class);

    /** One course of field care per bout. Leave the illness active for its full cure. */
    public boolean relieve(Sickness s) {
        if (!active(s) || !relieved.add(s)) return false;
        remaining.put(s, remaining(s) / 2);
        return true;
    }

    public boolean relieved(Sickness s) { return relieved.contains(s); }

    private void end(Sickness s) {
        remaining.remove(s);
        relieved.remove(s);
    }

    /** Adds exposure; returns true when this sets the sickness in. */
    public boolean expose(Sickness s, double amount, BodyConfig cfg) {
        if (amount <= 0 || active(s)) return false;
        double e = exposure.getOrDefault(s, 0.0) + amount;
        if (e >= 1) {
            exposure.remove(s);
            sicken(s, cfg);
            return true;
        }
        exposure.put(s, e);
        return false;
    }

    /** Sets the sickness in at once; returns false if already sick with it. */
    public boolean sicken(Sickness s, BodyConfig cfg) {
        return sicken(s, cfg, 1);
    }

    /** Meals strike at once, so susceptibility changes their duration. Other sources scale the buildup instead. */
    public boolean sicken(Sickness s, BodyConfig cfg, double susceptibility) {
        if (active(s) || susceptibility <= 0 || !Double.isFinite(susceptibility)) return false;
        remaining.put(s, cfg.sicknessSeconds() * (s == Sickness.FOOD_POISONING ? susceptibility : 1));
        return true;
    }

    /** Applies a cure; returns the sicknesses it cured (only those whose cure it is). */
    public Set<Sickness> cure(Sickness.Cure cure) {
        Set<Sickness> cured = EnumSet.noneOf(Sickness.class);
        for (Sickness s : Sickness.values()) {
            if (s.cure == cure && active(s)) {
                end(s);
                exposure.remove(s);
                cured.add(s);
            }
        }
        return cured;
    }

    /** Clean air: every exposure but those in {@code kept} (still being topped up) fades by the config's rate. */
    public void airOut(double seconds, BodyConfig cfg, Set<Sickness> kept) {
        double fade = seconds * cfg.exposureDecayPerSecond();
        if (fade <= 0) return;
        exposure.replaceAll((s, e) -> kept.contains(s) ? e : e - fade);
        exposure.values().removeIf(e -> e <= 0);
    }

    /**
     * Draws a sickness off (Arcana's Grounding): its exposure falls by {@code exposureAmount} and, once it has set in, it
     * ends {@code seconds} sooner. Returns true if anything changed.
     */
    public boolean ease(Sickness s, double exposureAmount, double seconds) {
        boolean changed = false;
        Double e = exposure.get(s);
        if (e != null && exposureAmount > 0) {
            if (e - exposureAmount <= 0) exposure.remove(s); else exposure.put(s, e - exposureAmount);
            changed = true;
        }
        Double r = remaining.get(s);
        if (r != null && seconds > 0) {
            if (r - seconds <= 0) end(s); else remaining.put(s, r - seconds);
            changed = true;
        }
        return changed;
    }

    /** Time passes: sicknesses wear off. Returns those that ended. */
    public Set<Sickness> tick(double seconds) {
        Set<Sickness> ended = EnumSet.noneOf(Sickness.class);
        for (Sickness s : Sickness.values()) {
            Double r = remaining.get(s);
            if (r == null) continue;
            double left = r - seconds;
            if (left <= 0) {
                end(s);
                ended.add(s);
            } else {
                remaining.put(s, left);
            }
        }
        return ended;
    }

    public boolean active(Sickness s) { return remaining.containsKey(s); }

    // Package-private views for the penalty calculation. Public callers receive a snapshot.
    Set<Sickness> current() { return remaining.keySet(); }
    Set<Sickness> eased() { return relieved; }

    public Set<Sickness> active() {
        Set<Sickness> out = EnumSet.noneOf(Sickness.class);
        out.addAll(remaining.keySet());
        return out;
    }

    public double exposure(Sickness s) { return exposure.getOrDefault(s, 0.0); }

    public double remaining(Sickness s) { return remaining.getOrDefault(s, 0.0); }

    /** Restores saved state. */
    public void restore(Sickness s, double exposureValue, double remainingSeconds) {
        restore(s, exposureValue, remainingSeconds, false);
    }

    public void restore(Sickness s, double exposureValue, double remainingSeconds, boolean wasRelieved) {
        if (wasRelieved && remainingSeconds > 0) relieved.add(s);
        if (exposureValue > 0) exposure.put(s, exposureValue);
        if (remainingSeconds > 0) remaining.put(s, remainingSeconds);
    }
}
