package com.cybersicilian.exile.rules.alchemy;

import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile.rules.chemistry.Makeup.Part;
import com.cybersicilian.exile.rules.chemistry.Makeup.Property;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * An ingredient's brew-map path read from what it is made of (#976): chemistry is the map. Each compound that carries
 * a direction property is one leg, largest first, pointing by its properties (restorative north, stimulant east,
 * toxic south, volatile west) and as long as its share of the whole. The legs are then scaled together so the path
 * ends {@link #LENGTH} from where it starts, the roster's fully ground length; the mortar scales it from there as it
 * does any path. Compounds with no direction (water, cellulose, silica) only dilute: they add no leg, but a watery
 * herb still ends as far out as a dry one, so a makeup steers and the grind sets the reach.
 *
 * <p>Hand-written paths in the roster win over this for the items they list (signature ingredients).
 */
public final class MakeupPath {
    /** How far a fully ground derived path runs, as the roster's hand-written ones do. */
    public static final double LENGTH = 2.0;

    private MakeupPath() {}

    /** The heading a property gives, as (east, north); zero for the properties that don't steer. */
    public static Vec3 heading(Property p) {
        return switch (p) {
            case RESTORATIVE -> new Vec3(0, 1, 0);
            case STIMULANT -> new Vec3(1, 0, 0);
            case TOXIC -> new Vec3(0, -1, 0);
            case VOLATILE -> new Vec3(-1, 0, 0);
            case CATALYTIC, RESONANT -> Vec3.ZERO;
        };
    }

    /** The legs of the path {@code m} gives, or empty when nothing in it steers (or its headings cancel out). */
    public static Optional<List<Vec3>> legs(Makeup m) {
        int total = 0;
        for (Part p : m.parts()) total += p.parts();
        if (total == 0) return Optional.empty();
        List<Vec3> raw = new ArrayList<>();
        Vec3 end = Vec3.ZERO;
        for (Part p : m.parts()) {
            Vec3 dir = Vec3.ZERO;
            for (Property q : p.compound().properties()) dir = dir.plus(heading(q));
            if (dir.length() < 1e-9) continue;
            Vec3 leg = dir.scale(1 / dir.length() * p.parts() / total);
            raw.add(leg);
            end = end.plus(leg);
        }
        if (end.length() < 1e-9) return Optional.empty();
        double k = LENGTH / end.length();
        List<Vec3> out = new ArrayList<>(raw.size());
        for (Vec3 l : raw) out.add(l.scale(k));
        return Optional.of(List.copyOf(out));
    }

    /** The ingredient an item of makeup {@code m} brews as, under the item's own id, or empty when it doesn't steer. */
    public static Optional<AlchemyIngredient> of(String id, Makeup m) {
        return legs(m).map(l -> new AlchemyIngredient(id, l, null));
    }
}
