package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.DampExposure;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.ThermalExposure;
import com.cybersicilian.exile.rules.ThermalExposure.Material;
import com.cybersicilian.exile_core.data.ExileAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Collect during the climate walk. Water and thin snow can be interior cells, not just wall or floor blocks. */
final class ThermalWeathering {
    private record Candidate(BlockPos pos, BlockState state, Material material) {}
    private final List<Candidate> candidates = new ArrayList<>();

    void visit(BlockPos at, BlockState state) {
        Material material = material(state);
        if (material != null) candidates.add(new Candidate(at.immutable(), state, material));
    }

    static Material material(BlockState s) {
        if (s.is(Blocks.WATER) && s.getFluidState().isSource()) return Material.WATER;
        if (s.is(Blocks.WATER_CAULDRON)) return Material.WATER_CAULDRON;
        if (s.is(Blocks.ICE) || s.is(Blocks.FROSTED_ICE)) return Material.ICE;
        if (s.is(Blocks.SNOW)) return Material.SNOW_LAYER;
        if (s.is(Blocks.SNOW_BLOCK)) return Material.SNOW_BLOCK;
        if (s.is(Blocks.POWDER_SNOW)) return Material.POWDER_SNOW;
        if (s.is(Blocks.POWDER_SNOW_CAULDRON)) return Material.POWDER_CAULDRON;
        if (s.is(Blocks.PACKED_ICE)) return Material.PACKED_ICE;
        return null;
    }

    /** Preserve a cauldron's fill. Loose snow recedes a layer at a time without making a water source. */
    static BlockState result(Material material, BlockState state, boolean ultraWarm) {
        return switch (material) {
            case WATER -> Blocks.ICE.defaultBlockState();
            case WATER_CAULDRON, POWDER_CAULDRON ->
                    (material == Material.WATER_CAULDRON ? Blocks.POWDER_SNOW_CAULDRON : Blocks.WATER_CAULDRON)
                            .defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, state.getValue(LayeredCauldronBlock.LEVEL));
            case SNOW_LAYER -> {
                int layers = state.getValue(SnowLayerBlock.LAYERS);
                yield layers == 1 ? Blocks.AIR.defaultBlockState() : state.setValue(SnowLayerBlock.LAYERS, layers - 1);
            }
            case SNOW_BLOCK, POWDER_SNOW, ICE -> (ultraWarm ? Blocks.AIR : Blocks.WATER).defaultBlockState();
            case PACKED_ICE -> Blocks.ICE.defaultBlockState();
        };
    }

    private static boolean exposedPool(ServerLevel level, RoomScan.Room room, BlockPos at) {
        return !level.dimensionType().ultraWarm()
                && room.interior().contains(new Pos(at.getX(), at.getY() + 1, at.getZ()))
                && level.getBlockState(at.above()).isAir()
                && level.getBrightness(LightLayer.BLOCK, at) < 12;
    }

    /** Keep the scan scheduled only while some material can change. Recheck after neighbour updates. */
    boolean apply(ServerLevel level, RoomScan.Room room, ThermalExposure mode, long now) {
        if (mode == ThermalExposure.NONE) return false;
        int changed = 0;
        boolean active = false;
        for (Candidate c : candidates) {
            int delay = mode.minutes(c.material);
            BlockPos at = c.pos;
            if (delay == 0 || level.getBlockState(at) != c.state) continue;
            boolean pool = c.material == Material.WATER;
            if (pool && !exposedPool(level, room, at)) continue;
            active = true;
            var times = level.getChunkAt(at).getData(ExileAttachments.THERMAL_EXPOSURE.get());
            long key = at.asLong();
            long previous = times.get(key);
            long next = DampExposure.consecutive(previous, now);
            if (next == previous) continue;
            times.put(key, next);
            if (DampExposure.minutes(next) < delay || changed >= RoomWeathering.MAX_CHANGES) continue;
            if (pool && !level.getEntities(null, new AABB(at)).isEmpty()) continue;
            BlockState target = result(c.material, c.state, level.dimensionType().ultraWarm());
            if (level.setBlockAndUpdate(at, target)) {
                changed++;
                // Layer count changes keep their block type. Keep the last tick so a shared wall cannot pay twice.
                if (target.is(Blocks.SNOW)) times.put(key, now << 8);
            }
        }
        return active;
    }
}
