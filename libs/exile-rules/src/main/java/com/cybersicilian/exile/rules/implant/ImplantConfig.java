package com.cybersicilian.exile.rules.implant;

/**
 * The numbers of the implant rules (Design tab: Body, movement and implants).
 *
 * @param strengthFloor the share of its effect an implant keeps when its part is at zero health
 * @param baseSlots     implants each part holds at first
 * @param frameSlots    extra slots per part once the implant frame is fitted (Act 9)
 */
public record ImplantConfig(double strengthFloor, int baseSlots, int frameSlots) {
    public static final ImplantConfig DEFAULTS = new ImplantConfig(0.25, 1, 1);

    public ImplantConfig {
        strengthFloor = Math.max(0, Math.min(1, strengthFloor));
        baseSlots = Math.max(0, baseSlots);
        frameSlots = Math.max(0, frameSlots);
    }

    /** Implants one part holds. */
    public int slots(boolean frameFitted) { return baseSlots + (frameFitted ? frameSlots : 0); }

    /**
     * Sockets open in a zone of another mod's surgery (CelesTech's, #3389): the {@code opened} its own rule gives
     * (there, the chair's level), plus {@code frameSlots} once the frame is fitted, never past that mod's {@code cap}
     * sockets per zone, and never fewer than it opened itself.
     */
    public int sockets(int opened, int cap, boolean frameFitted) {
        if (!frameFitted || opened >= cap) return opened;
        return Math.min(cap, opened + frameSlots);
    }

    /**
     * The share of an implant's effect that works while its part is at {@code healthFraction} (0 to 1): a hurt limb
     * weakens its implant until it heals, never below the floor.
     */
    public double strength(double healthFraction) {
        double f = Math.max(0, Math.min(1, healthFraction));
        return strengthFloor + (1 - strengthFloor) * f;
    }
}
