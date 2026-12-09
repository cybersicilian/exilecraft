package com.cybersicilian.exile_legends.raids.roles;

import com.cybersicilian.exile_legends.raids.invasion.InvasionPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;

/**
 * A breacher's march: stuck at a wall, it breaks the soft block in front of it at its feet or head, once a second (doors,
 * planks, glass; never stone, {@link InvasionPlan#breakable}). Obeys mob griefing.
 */
final class BreachGoal extends MarchGoal {
    BreachGoal(Mob mob) {
        super(mob);
    }

    @Override
    void stuck(BlockPos h) {
        super.stuck(h);
        if (mob.tickCount % 20 != 0 || !(mob.level() instanceof ServerLevel level) || !EventHooks.canEntityGrief(level, mob)) return;
        BlockPos front = mob.blockPosition().relative(Direction.getNearest(h.getX() + 0.5 - mob.getX(), 0, h.getZ() + 0.5 - mob.getZ()));
        for (BlockPos p : new BlockPos[]{front, front.above()}) {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !s.getFluidState().isEmpty()) continue;
            if (!InvasionPlan.breakable(s.getDestroySpeed(level, p), s.getBlock().getExplosionResistance())) continue;
            level.playSound(null, p, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1F, 0.9F);
            level.destroyBlock(p, true, mob);
            return;
        }
    }
}
