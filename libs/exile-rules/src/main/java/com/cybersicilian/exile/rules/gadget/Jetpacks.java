package com.cybersicilian.exile.rules.gadget;

import java.util.List;

/**
 * Jetpacks (docs/accessories-catalogue.md): worn on the back in place of wings or a pack, and fed, where wings run on
 * the wearer's own stamina. Each has one {@link Verb}; Create Jetpack's hover pack (Act 4) keeps hovering for itself.
 * Fuel is kept on the pack in seconds of thrust; an empty pack takes one piece of its fuel from the bag. Pure rules.
 */
public final class Jetpacks {
    public enum Verb {
        /** Hold jump to rise on a steady jet. */
        LIFT,
        /** Jump in the air for one blast upward: no steady thrust. */
        BURST,
        /** Hold jump to fly the way you look. */
        VECTOR
    }

    /**
     * One pack.
     *
     * @param id     its item's path
     * @param act    the act it is made in
     * @param verb   its one verb
     * @param thrust blocks a tick it reaches ({@link Verb#BURST}: the blast's speed)
     * @param burn   seconds of thrust one piece of fuel gives ({@link Verb#BURST}: blasts)
     * @param tank   the most fuel it holds, in the same unit
     */
    public record Pack(String id, int act, Verb verb, double thrust, int burn, int tank) {}

    public static final List<Pack> ALL = List.of(
            new Pack("kettle_pack", 3, Verb.LIFT, 0.36, 8, 64),
            new Pack("powder_harness", 5, Verb.BURST, 1.25, 1, 16),
            new Pack("arc_pack", 7, Verb.VECTOR, 0.62, 3, 30));

    /** The share of the gap to full thrust closed each tick. */
    public static final double GATHER = 0.2;
    /** Ticks between two blasts of a {@link Verb#BURST} pack. */
    public static final int BURST_COOLDOWN = 16;

    private Jetpacks() {}

    public static Pack byId(String id) {
        for (Pack p : ALL) if (p.id().equals(id)) return p;
        return null;
    }

    /** The wearer's velocity after one tick of steady thrust (not for {@link Verb#BURST}). */
    public static V step(Pack pack, V v, V look) {
        if (pack.verb() == Verb.VECTOR) return v.add(look.scale(pack.thrust()).sub(v).scale(GATHER));
        return new V(v.x(), v.y() + (pack.thrust() - v.y()) * GATHER, v.z());
    }

    /** The wearer's velocity after a blast: thrown up at the blast's speed, keeping what they had sideways. */
    public static V burst(Pack pack, V v) {
        return new V(v.x(), Math.max(v.y(), 0) * 0.25 + pack.thrust(), v.z());
    }

    /** Fuel after topping up with {@code pieces} pieces: never past the tank. */
    public static int refuel(Pack pack, int fuel, int pieces) {
        return Math.min(pack.tank(), Math.max(0, fuel) + Math.max(0, pieces) * pack.burn());
    }

    /** How many pieces fit in the tank now. */
    public static int room(Pack pack, int fuel) {
        return Math.max(0, (pack.tank() - Math.max(0, fuel)) / pack.burn());
    }

    /** The fuel bar's width out of {@code width} pixels. */
    public static int bar(Pack pack, int fuel, int width) {
        return Math.max(0, Math.min(width, Math.round((float) width * fuel / pack.tank())));
    }
}
