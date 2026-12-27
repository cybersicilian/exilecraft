package com.cybersicilian.exile_wilderness.block.mushroom;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.TargetBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Pigs and boars ({@code #exile_wilderness:truffle_hunters}) smell a ripe truffle within a few blocks (#1776): they walk
 * to it and root it up. A pig on a lead brings it up for whoever holds the lead; a wild boar eats it and leaves the hole.
 */
public final class TruffleHunters {
    private static final TagKey<EntityType<?>> HUNTERS = TagKey.create(Registries.ENTITY_TYPE, ExileWilderness.id("truffle_hunters"));
    private static final int NOSE = 5, EVERY = 60;

    private TruffleHunters() {}

    public static void onTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof PathfinderMob mob) || mob.tickCount % EVERY != mob.getId() % EVERY
                || !(mob.level() instanceof ServerLevel level) || !mob.getType().is(HUNTERS)) return;
        BlockPos found = null;
        BlockPos min = mob.blockPosition().offset(-NOSE, -3, -NOSE), max = mob.blockPosition().offset(NOSE, 1, NOSE);
        if (!TargetBlocks.mayContain(level, min, max, TruffleHunters::ripe)) return;
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            if (ripe(level.getBlockState(p)) && (found == null || p.distSqr(mob.blockPosition()) < found.distSqr(mob.blockPosition()))) {
                found = p.immutable();
            }
        }
        if (found == null) return;
        level.sendParticles(ParticleTypes.COMPOSTER, mob.getX(), mob.getEyeY(), mob.getZ(), 3, 0.2, 0.1, 0.2, 0);
        if (found.distSqr(mob.blockPosition()) > 6) {
            mob.getNavigation().moveTo(found.getX() + 0.5, found.getY() + 1, found.getZ() + 0.5, 1.1);
            return;
        }
        level.levelEvent(2001, found, Block.getId(level.getBlockState(found)));
        level.setBlock(found, Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_ALL);
        if (mob.isLeashed()) Block.popResource(level, found.above(), new ItemStack(WildMushrooms.item(com.cybersicilian.exile.rules.mushroom.Species.TRUFFLE)));
    }

    static boolean ripe(BlockState state) {
        return state.is(WildMushrooms.TRUFFLE_EARTH.get()) && state.getValue(WoodlandMushroomBlock.FRUITING);
    }
}
