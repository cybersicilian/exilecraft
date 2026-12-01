package com.cybersicilian.exile.rules.alchemy;

import java.util.ArrayList;
import java.util.List;

/**
 * A brewing ingredient's vector (Alchemy tab, the rig and the map): its path is a list of legs heading mostly toward
 * its properties. The mortar and pestle lengthen it: unground it moves the marker a short way, fully ground its
 * whole length. A fantasy element's reagent also carries that element, which opens its far region's nodes.
 *
 * <p>Legs are 3D (#1219): herbs and creatures steer across the plan; reagents move the brew up or down, so a reagent's
 * path is a vertical leg (light ash and sky elements rise, metals and the void sink). An ingredient whose path rises
 * or sinks at all is a reagent: a node keyed to it only catches a brew that holds it.
 *
 * @param legs    the fully ground path, as steps from wherever the path ends so far
 * @param element the fantasy element it carries (resonium, tensium, ...), or null
 */
public record AlchemyIngredient(String id, List<Vec3> legs, String element) {
    public AlchemyIngredient {
        legs = List.copyOf(legs);
        if (legs.isEmpty()) throw new IllegalArgumentException(id + ": an ingredient needs a path");
    }

    /** How much of the full path a grind level gives (0 unground .. 1 fully ground). */
    public static double scaleFor(double grind, AlchemyConfig cfg) {
        double g = Math.max(0, Math.min(1, grind));
        return cfg.ungroundScale() + (1 - cfg.ungroundScale()) * g;
    }

    /** The path's legs at this grind level. */
    public List<Vec3> path(double grind, AlchemyConfig cfg) {
        double k = scaleFor(grind, cfg);
        List<Vec3> out = new ArrayList<>(legs.size());
        for (Vec3 l : legs) out.add(l.scale(k));
        return out;
    }

    /** Where the full path ends, relative to its start. */
    public Vec3 end() {
        Vec3 p = Vec3.ZERO;
        for (Vec3 l : legs) p = p.plus(l);
        return p;
    }

    /** How far the full path lifts the brew (negative sinks it). */
    public double rise() { return end().z(); }

    /** True when any leg moves the brew up or down: a reagent, which nodes and keyed curdles can be keyed to. */
    public boolean reagent() {
        for (Vec3 l : legs) if (l.z() != 0) return true;
        return false;
    }

    /** The next grind level after one more turn of the pestle. */
    public static double grindOnce(double grind, AlchemyConfig cfg) {
        return Math.min(1, Math.max(0, grind) + cfg.grindStep());
    }
}
