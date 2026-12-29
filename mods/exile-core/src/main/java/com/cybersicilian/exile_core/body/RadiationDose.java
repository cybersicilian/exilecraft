package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Radiation;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The dose a player takes each second from one {@code radiating} exposure source (#875): every matching block entity
 * within its radius counts, by {@link Radiation#dose}, with the blocks on the straight line between it and the
 * player's chest as walls. A block in {@link #SHIELDING} (lead, concrete, water) is dense; any other block that
 * blocks movement is ordinary. The same number drives the Geiger counter's clicks when it lands (#875's split).
 */
public final class RadiationDose {
    /** Blocks that stop radiation three times as well as stone. */
    public static final TagKey<Block> SHIELDING = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "radiation_shielding"));
    /** Samples per block along the line of sight: fine enough not to skip a wall corner at these ranges. */
    private static final int STEPS_PER_BLOCK = 3;

    private RadiationDose() {}

    /** The summed dose per second at {@code player} from source {@code s}'s blocks in range (before worn shielding). */
    public static double at(ServerPlayer player, Source s) {
        return measure(player, s, null);
    }

    // Add the unshielded reading at this exact location to the same survey. No second world scan.
    static double measure(ServerPlayer player, Source s, double[] exposed) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.position().add(0, player.getBbHeight() * 0.6, 0);
        double r2 = (double) s.radius() * s.radius();
        double[] dose = {0};
        SicknessSources.blockEntitiesNear(level, player.blockPosition(), s.radius(), be -> {
            if (!be.getBlockState().is(s.blocks())) return;
            Vec3 c = Vec3.atCenterOf(be.getBlockPos());
            double d2 = c.distanceToSqr(eye);
            if (d2 > r2) return;
            if (exposed != null) exposed[0] += Radiation.dose(s.amount(), d2, 0, 0);
            int[] walls = walls(level, eye, c, be.getBlockPos());
            dose[0] += Radiation.dose(s.amount(), d2, walls[0], walls[1]);
        });
        return dose[0];
    }

    /** {ordinary, dense} blocks on the line from {@code from} to {@code to}, leaving out the source's own block. */
    static int[] walls(ServerLevel level, Vec3 from, Vec3 to, BlockPos source) {
        int steps = (int) Math.ceil(from.distanceTo(to) * STEPS_PER_BLOCK);
        Set<BlockPos> seen = new HashSet<>();
        int solid = 0;
        int dense = 0;
        for (int i = 1; i < steps; i++) {
            BlockPos p = BlockPos.containing(from.lerp(to, (double) i / steps));
            if (p.equals(source) || !seen.add(p) || !level.isLoaded(p)) continue;
            BlockState st = level.getBlockState(p);
            if (st.is(SHIELDING) || st.getFluidState().is(FluidTags.WATER)) dense++;
            else if (st.blocksMotion()) solid++;
        }
        return new int[]{solid, dense};
    }
}
