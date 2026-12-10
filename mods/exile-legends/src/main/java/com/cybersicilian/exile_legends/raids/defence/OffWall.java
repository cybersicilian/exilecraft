package com.cybersicilian.exile_legends.raids.defence;

import com.cybersicilian.exile.rules.defence.Approach;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.defense.TurretBlock;
import com.cybersicilian.exile_legends.raids.Eruption;
import com.cybersicilian.exile_legends.raids.Eruptions;
import com.cybersicilian.exile_legends.raids.invasion.InvasionSpawner;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The prep list's answers off the wall (#1946), each read where its role's own goal looks, so the post counts what the
 * raiders would find: the landing points a lander takes along the shore ({@link InvasionSpawner#landings}, which a
 * harbour boom closes), the bare ground round the wave's goal an erupter can burst up through ({@link Eruptions#open},
 * in the eruption's ring), and the sides whose stand-off a bombard would shell from, out at the muster ring, that no
 * armed gun reaches. Loaded ground only: nothing is generated or loaded to read it.
 */
public final class OffWall {
    private OffWall() {
    }

    /** Landing points open along the town's shore: none for a town with no sea, or one its booms close all round. */
    public static int landings(ServerLevel level, BlockPos center) {
        return InvasionSpawner.landings(level, center).size();
    }

    /**
     * Columns {@link Eruption#RING_MIN} to {@link Eruption#RING_MAX} blocks from {@code goal} (the polluter, or the
     * centre), inside the town, that an eruption could come up through: earth with no burrow-proof floor over it.
     */
    public static int bareGround(ServerLevel level, BlockPos goal, BlockPos center) {
        int n = 0, max = Eruption.RING_MAX, min = Eruption.RING_MIN;
        double town = (double) SettlementData.TOWN_RADIUS * SettlementData.TOWN_RADIUS;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -max; dx <= max; dx++) {
            for (int dz = -max; dz <= max; dz++) {
                int d = dx * dx + dz * dz;
                if (d < min * min || d > max * max) continue;
                int x = goal.getX() + dx, z = goal.getZ() + dz;
                double cx = x - center.getX(), cz = z - center.getZ();
                if (cx * cx + cz * cz > town || !level.isLoaded(p.set(x, goal.getY(), z))) continue;
                if (Eruptions.open(level, x, z)) n++;
            }
        }
        return n;
    }

    /**
     * The sides, of the eight from {@code first}, whose stand-off (the muster ring, {@link WallSurvey#OUTER} out) no
     * gun in {@code guns} reaches across the ground: where a bombard shells the walls with nothing to answer it. An
     * Exile Core turret reaches as far as its launcher; any other mod's as far as the arrow turret.
     */
    public static int outranged(ServerLevel level, BlockPos center, double first, List<BlockPos> guns) {
        int n = 0;
        for (int s = 0; s < Approach.SIDES; s++) {
            double a = Approach.angle(first, s);
            double x = center.getX() + Math.cos(a) * WallSurvey.OUTER, z = center.getZ() + Math.sin(a) * WallSurvey.OUTER;
            boolean answered = false;
            for (BlockPos g : guns) {
                double r = TurretBlock.range(level, g);
                if (r < 0) r = WallSurvey.REACH;
                double gx = g.getX() + 0.5 - x, gz = g.getZ() + 0.5 - z;
                if (gx * gx + gz * gz <= r * r) {
                    answered = true;
                    break;
                }
            }
            if (!answered) n++;
        }
        return n;
    }
}
