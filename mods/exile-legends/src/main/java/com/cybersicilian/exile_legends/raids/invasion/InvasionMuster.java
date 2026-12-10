package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile.rules.defence.Approach;
import com.cybersicilian.exile.rules.defence.Front;
import com.cybersicilian.exile.rules.defence.Muster;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.raids.defence.WallSurvey;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Invasions reading a town's walls (docs/invasions-and-defense.md, "The muster reads the walls"). The herald names the
 * roles the night brings, read from the walls as they stand; a muster file's waves are bought only among those, from the
 * walls as they stand when each comes; and each wave after the first strikes the side its roles pull hardest, never the
 * side the wave before came from, unless the town lured it with a bell (#1912). From the water, the edge isn't read and
 * the waves keep the old turn round the shore.
 */
public final class InvasionMuster {
    private InvasionMuster() {
    }

    /** The town's edge as raiders meet it, side 0 at {@code first}; unread (empty) for an invasion from the water. */
    static List<Front> fronts(ServerLevel level, InvasionDefinition def, BlockPos center, double first) {
        return def.fromWater() ? List.of() : WallSurvey.read(level, center, first);
    }

    /**
     * The roles the herald names. A muster file's: those its waves would bring against the walls as they stand (every
     * role its roster opens at the act, if none would). A file's own waves: every role in them.
     */
    static List<RaidRole> named(ServerLevel level, InvasionDefinition def, BlockPos center, double first) {
        if (def.muster().isEmpty()) return List.copyOf(def.roles());
        InvasionDefinition.MusterSpec m = def.muster().get();
        List<Front> fronts = fronts(level, def, center, first);
        int act = RaidManager.act(level, center);
        int players = Math.max(1, InvasionManager.watchers(level, center).size());
        Random rng = new Random(center.asLong() ^ level.getGameTime());
        Set<RaidRole> out = EnumSet.noneOf(RaidRole.class);
        for (int base : m.budget()) {
            out.addAll(Muster.roles(Muster.compose(Muster.budget(base, players, 0), m.roster(), act, Set.of(), fronts, rng)));
        }
        if (out.isEmpty()) Muster.open(m.roster(), act, Set.of()).forEach(k -> out.add(k.role()));
        return List.copyOf(out);
    }

    /**
     * Wave {@code w} of a muster file: its budget, scaled for the {@code players} watching, bought among the roles the
     * herald named against the town's edge now, grown by the repeat's steps. The counts are final: they are not scaled
     * again.
     */
    static InvasionDefinition.Wave wave(InvasionDefinition def, InvasionData.Active a, int w, List<Front> fronts, int act,
                                        int players) {
        InvasionDefinition.MusterSpec m = def.muster().orElseThrow();
        int base = m.budget().get(Math.min(w, m.budget().size() - 1));
        Random rng = new Random(a.runId.getMostSignificantBits() ^ a.runId.getLeastSignificantBits() ^ w);
        // A repeat after a win at this town comes its record's steps bigger (#1909).
        List<Muster.Pick> picks = Muster.compose(Muster.budget(base, players, a.steps), m.roster(), act, Set.copyOf(a.named),
                fronts, rng);
        return InvasionDefinition.Wave.of(picks);
    }

    /**
     * The side wave {@code w} strikes, in eighths round from the herald's: the herald's for the first; after it, the one
     * its roles pull hardest by the points each brings ({@link Approach#side}). Kept as the last side for the next wave.
     */
    static int side(InvasionData.Active a, int w, List<Front> fronts, InvasionDefinition.Wave wave) {
        Map<RaidRole, Integer> points = new EnumMap<>(RaidRole.class);
        for (InvasionDefinition.Group g : wave.groups()) points.merge(g.role(), g.count() * Math.max(1, g.points()), Integer::sum);
        int side = Approach.side(w, a.lastSide, fronts, points, a.lure);
        a.lastSide = side;
        if (w > 0) a.lure = -1; // a lure turns one wave
        return side;
    }

    /**
     * A bell rung as a lure at {@code bell} (#1912): the next wave after the herald's first comes on the bell's side of
     * the town, the side nearest its bearing from the centre. The last ring before a wave is sent is the one it heeds.
     */
    public static void lure(InvasionData.Active a, BlockPos bell) {
        lure(a, bell.getX(), bell.getZ());
    }

    /** {@link #lure(InvasionData.Active, BlockPos)} by column, so plain tests need no Minecraft classes. */
    static void lure(InvasionData.Active a, int bellX, int bellZ) {
        a.lure = Approach.nearest(a.firstAngle, Math.atan2(bellZ - a.centerZ, bellX - a.centerX));
    }
}
