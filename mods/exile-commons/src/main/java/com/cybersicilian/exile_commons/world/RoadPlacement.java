package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.world.update.WorldUpdates;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** One paid tile, shared by the hand tamper and the paver's screed. A refusal leaves the ground and stock intact. */
final class RoadPlacement {
    private RoadPlacement() {}

    @Nullable
    static Why lay(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState road, ItemStack tool, Direction face) {
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) return Why.PLACE;
        BlockState ground = level.getBlockState(pos);
        if (ground.is(road.getBlock())) return Why.DONE;
        if ((!RoadWorks.paveable(ground) && !RoadSurfaces.isRoad(ground)) || ground.hasBlockEntity()
                || !ground.getFluidState().isEmpty()) return Why.PLACE;
        BlockPos above = pos.above();
        BlockState over = level.getBlockState(above);
        if (!over.isAir() && (!over.canBeReplaced() || over.hasBlockEntity() || !over.getFluidState().isEmpty()))
            return Why.PLACE;
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, face, tool)
                || (!over.isAir() && !level.mayInteract(player, above))) return Why.OWNED;
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, ground, player)).isCanceled()) return Why.OWNED;
        if (level.getBlockState(pos) != ground || !level.setBlock(pos, road, Block.UPDATE_ALL)) return Why.PLACE;
        if (RoadSurfaces.isRoad(ground) && !ground.is(RoadSurfaces.bare().getBlock()))
            Block.dropResources(ground, level, pos, null, player, tool);
        if (!over.isAir() && level.getBlockState(above) == over) level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        WorldUpdates.settle(level.getChunkAt(pos));
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, road));
        level.playSound(null, pos, road.getSoundType(level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1f, .8f);
        ExileXp.award(player, Skill.CONSTRUCTION, 1);
        return null;
    }
}
