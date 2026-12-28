package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.DampExposure.Material;
import com.cybersicilian.exile.rules.DryExposure;
import com.cybersicilian.exile.rules.RoomExposure;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Drying advances on the existing room clock. Fire queries never walk rooms or load chunks. */
public final class DryWeathering {
    private static final TagKey<Block> FUEL = RoomWeathering.tag("dry_fuels");

    private DryWeathering() {}

    static void apply(ServerLevel level, Set<BlockPos> shell, long now, RoomExposure exposure) {
        int changed = 0;
        for (BlockPos at : shell) {
            BlockState state = level.getBlockState(at);
            if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()) continue;
            if (state.is(FUEL)) {
                var fuel = level.getChunkAt(at).getData(ExileAttachments.DRY_FUEL.get());
                long key = at.asLong();
                fuel.put(key, DryExposure.fuel(fuel.get(key), now, exposure.fire()));
            }
            // Even a large mud floor must not delay sampling the timber above it.
            if (exposure.parched() && !exposure.frozen() && changed < RoomWeathering.MAX_CHANGES
                    && dry(level, at, state, now, exposure)) changed++;
        }
    }

    private static boolean dry(ServerLevel level, BlockPos at, BlockState state, long now, RoomExposure exposure) {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return false;
        Material material;
        Block target;
        if (state.is(Blocks.MUD) || state.is(Blocks.MUDDY_MANGROVE_ROOTS)) {
            material = Material.MUD;
            target = state.is(Blocks.MUD) ? Blocks.DIRT : Blocks.MANGROVE_ROOTS;
        } else if (state.is(Blocks.WET_SPONGE)) {
            material = Material.SPONGE;
            target = Blocks.SPONGE;
        } else {
            material = Material.MOSS;
            target = RoomWeathering.stage(material, state.getBlock());
        }
        return RoomWeathering.advance(level, at, state, material, target, now, exposure, ExileAttachments.DRY_EXPOSURE.get());
    }

    public static int odds(BlockGetter world, BlockPos pos, BlockState state, int base) {
        if (base <= 0 || !(world instanceof ServerLevel level) || !state.is(FUEL)
                || !state.getFluidState().isEmpty() || !LoadedBlockGrid.ready(level, pos)) return base;
        return rating(level, pos, base, level.getGameTime());
    }

    static int rating(ServerLevel level, BlockPos pos, int base, long now) {
        var fuel = level.getChunkAt(pos).getExistingDataOrNull(ExileAttachments.DRY_FUEL.get());
        return fuel == null ? base : DryExposure.odds(base, fuel.get(pos.asLong()), now);
    }
}
