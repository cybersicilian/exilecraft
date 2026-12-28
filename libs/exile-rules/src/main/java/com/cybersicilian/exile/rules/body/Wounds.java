package com.cybersicilian.exile.rules.body;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * Wound care per part (Design tab: The body; Sickness). A part under the wound line is a wound. A wound that is
 * neither bandaged nor splinted counts up toward infection. A new hit on a part takes its bandage off; a splint stays
 * until the limb has healed. Both come off once the part is whole again.
 */
public final class Wounds {
    private final Map<BodyPart, Double> untreated = new EnumMap<>(BodyPart.class);
    private final Map<BodyPart, Boolean> bandaged = new EnumMap<>(BodyPart.class);
    private final Map<BodyPart, Boolean> splinted = new EnumMap<>(BodyPart.class);

    public boolean isWound(BodyPart p, BodyHealth body, BodyConfig cfg) {
        return body.fraction(p) < cfg.woundLine();
    }

    public boolean bandaged(BodyPart p) { return bandaged.getOrDefault(p, false); }

    public boolean splinted(BodyPart p) { return splinted.getOrDefault(p, false); }

    public boolean treated(BodyPart p) { return bandaged(p) || splinted(p); }

    public double untreatedSeconds(BodyPart p) { return untreated.getOrDefault(p, 0.0); }

    public void bandage(BodyPart p) {
        bandaged.put(p, true);
        untreated.remove(p);
    }

    public void splint(BodyPart p) {
        splinted.put(p, true);
        untreated.remove(p);
    }

    /** The part was hit again: the bandage is spoiled. */
    public void hit(BodyPart p) { bandaged.remove(p); }

    /**
     * Time passes. Untreated wounds count toward infection; whole parts drop their dressings. Returns true when an
     * untreated wound has just crossed the infection line (the caller sickens the player).
     */
    public boolean tick(BodyHealth body, double seconds, BodyConfig cfg) {
        return tick(body, seconds, cfg, () -> 1);
    }

    /** Count effective untreated seconds. Only resolve the character's susceptibility for an open wound, once per tick. */
    public boolean tick(BodyHealth body, double seconds, BodyConfig cfg, DoubleSupplier susceptibility) {
        double rate = -1;
        boolean infected = false;
        for (BodyPart p : BodyPart.values()) {
            if (body.fraction(p) >= 1) {
                bandaged.remove(p);
                splinted.remove(p);
                untreated.remove(p);
                continue;
            }
            if (!isWound(p, body, cfg) || treated(p)) {
                untreated.remove(p);
                continue;
            }
            double before = untreatedSeconds(p);
            if (rate < 0) rate = Math.max(0, susceptibility.getAsDouble());
            double after = before + seconds * rate;
            untreated.put(p, after);
            if (before < cfg.infectionAfterSeconds() && after >= cfg.infectionAfterSeconds()) infected = true;
        }
        return infected;
    }

    /** Restores saved state. */
    public void restore(BodyPart p, double untreatedSeconds, boolean isBandaged, boolean isSplinted) {
        if (untreatedSeconds > 0) untreated.put(p, untreatedSeconds);
        if (isBandaged) bandaged.put(p, true);
        if (isSplinted) splinted.put(p, true);
    }
}
