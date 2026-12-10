package com.cybersicilian.exile.rules.belt;

import java.util.Locale;
import java.util.Optional;

/**
 * What a belt is made of (#2392, docs/plans/belt-power.md): its speed cap and what it carries. The second axis beside
 * the drive, which runs a belt up to its body's cap and never past it. The same four bodies as the factory engine's
 * {@code factory_belt::Body} (libs/exile-sim), so a belt reads the same in the world and on the unattended clock.
 * Every body is fitted in place to a belt that already exists; Create's belt as it comes is {@link #KELP}.
 */
public enum BeltBody {
    /** Act 0, Create's belt as it is: in a line, one item at a time. */
    KELP(0, 64, false, false, false),
    /** Act 2, brass = precision: faster, still one item at a time. */
    BRASS_LACED(2, 128, false, false, false),
    /** Act 4, steel = quench and temper: a funnel's whole stack in a slot, and metal hot from the forge (#2617). */
    STEEL_MESH(4, 256, true, true, false),
    /** Act 7, silicon age: steel mesh's, enclosed, so a sealed room's wall stays whole where it passes. */
    SEALED(7, 256, true, true, true);

    /** Create's rule: a belt moves {@code rpm / 480} blocks a tick. */
    public static final float RPM_PER_BLOCK_TICK = 480f;

    private final int act, capRpm;
    private final boolean fullStacks, hot, sealed;

    BeltBody(int act, int capRpm, boolean fullStacks, boolean hot, boolean sealed) {
        this.act = act;
        this.capRpm = capRpm;
        this.fullStacks = fullStacks;
        this.hot = hot;
        this.sealed = sealed;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public int act() { return act; }

    /** The fastest the body lets a drive run it, RPM. */
    public int capRpm() { return capRpm; }

    /** Whether a slot carries a whole stack; otherwise one item. */
    public boolean fullStacks() { return fullStacks; }

    /**
     * Whether it carries metal still hot from the forge (#2617): steel's bodies do; kelp and brass-laced refuse it, so
     * a hot line before Act 4 runs over a depot and by hand.
     */
    public boolean carriesHot() { return hot; }

    /** Whether the belt closes the wall it passes through (a clean or sealed room stays whole). */
    public boolean sealed() { return sealed; }

    /** The most items one insertion may put in a slot, of {@code offered}. */
    public int takes(int offered) { return fullStacks ? offered : Math.min(1, offered); }

    /** A belt speed (blocks a tick, signed) held to the body's cap. */
    public float clamp(float blocksPerTick) {
        float cap = capRpm / RPM_PER_BLOCK_TICK;
        return Math.max(-cap, Math.min(cap, blocksPerTick));
    }

    public static Optional<BeltBody> byId(String id) {
        for (BeltBody b : values()) if (b.id().equals(id)) return Optional.of(b);
        return Optional.empty();
    }
}
