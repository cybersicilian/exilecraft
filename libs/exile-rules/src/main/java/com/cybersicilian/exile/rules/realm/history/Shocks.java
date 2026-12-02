package com.cybersicilian.exile.rules.realm.history;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.Shock;

import java.util.ArrayList;
import java.util.List;

/**
 * What falls on the realms from the land itself (docs/lore-generation.md rule 1). Fevers start in marsh and
 * floodplain and reach the lands beside them; rivers flood the floodplains; the Starfall strikes its craters. A world
 * without those features keeps the old blanket plague, and its Starfall falls on the Foundry's ring. Pure and seeded.
 */
public final class Shocks {
    private static final int STEP = 31;
    /** Chance a season that a plague starts somewhere. */
    private static final double PLAGUE = 0.004;
    /** Chance a season that a floodplain floods: about once a decade. */
    private static final double FLOOD = 0.025;
    /** Plague and flood death chance per person, permille. */
    private static final int PLAGUE_SEVERITY = 25;
    private static final int FLOOD_SEVERITY = 15;

    private Shocks() {
    }

    /** This season's plague and floods. */
    public static List<Shock> season(long seed, int turn, List<Land> lands) {
        List<Shock> out = new ArrayList<>();
        if (Dice.roll(seed, turn, STEP, 0, 3) < PLAGUE) out.add(plague(seed, turn, lands));
        for (Land l : lands) {
            if (l.has(Feature.Kind.FLOODPLAIN) && Dice.roll(seed, turn, STEP, l.id().v(), 6) < FLOOD) {
                out.add(new Shock(Shock.Kind.FLOOD, List.of(l.id()), FLOOD_SEVERITY));
            }
        }
        return out;
    }

    /** A plague out of a wet land and into its neighbours; everywhere if no land is wet. */
    static Shock plague(long seed, int turn, List<Land> lands) {
        List<Land> wet = lands.stream().filter(l -> l.has(Feature.Kind.MARSH) || l.has(Feature.Kind.FLOODPLAIN)).toList();
        if (wet.isEmpty()) return new Shock(Shock.Kind.PLAGUE, List.of(), PLAGUE_SEVERITY);
        Land origin = wet.get(Dice.pick(seed, turn, STEP, 0, 7, wet.size()));
        List<LandId> reach = new ArrayList<>(List.of(origin.id()));
        reach.addAll(origin.neighbours());
        return new Shock(Shock.Kind.PLAGUE, reach, PLAGUE_SEVERITY);
    }

    /** The Starfall: its craters' lands, or the Foundry's ring when the map has no crater, or everywhere. */
    public static Shock starfall(List<Land> lands, int severity) {
        List<LandId> struck = lands.stream().filter(l -> l.has(Feature.Kind.CRATER)).map(Land::id).toList();
        if (struck.isEmpty()) struck = lands.stream().filter(l -> l.ring() == 0).map(Land::id).toList();
        return new Shock(Shock.Kind.STARFALL, struck, severity);
    }
}
