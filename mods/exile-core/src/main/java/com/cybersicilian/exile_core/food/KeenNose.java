package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The keen_nose table effect (#97): while it lasts, forage close by gives off a scent only the diner sees, a few motes
 * drifting up from each find. What smells is the block tag {@code exile_core:scents} (mushrooms, wild crops, ripe
 * berries); a block with a berries property scents only while it carries them. Every {@link #EVERY} ticks it looks
 * through a small box around the player and marks the {@link #MOST} nearest finds; nothing ticks per block.
 */
public final class KeenNose {
    public static final TagKey<Block> SCENTS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "scents"));
    static final int EVERY = 40, REACH = 10, HEIGHT = 4, MOST = 6;

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || p.tickCount % EVERY != 0) return;
        if (!TableEffects.has(p, TableEffects.KEEN_NOSE)) return;
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        List<BlockPos> finds = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-REACH, -HEIGHT, -REACH), at.offset(REACH, HEIGHT, REACH))) {
            BlockState state = level.getBlockState(pos);
            if (!state.is(SCENTS)) continue;
            if (state.hasProperty(BlockStateProperties.BERRIES) && !state.getValue(BlockStateProperties.BERRIES)) continue;
            finds.add(pos.immutable());
        }
        finds.sort(Comparator.comparingDouble(pos -> pos.distSqr(at)));
        for (BlockPos pos : finds.subList(0, Math.min(MOST, finds.size()))) {
            level.sendParticles(p, ParticleTypes.COMPOSTER, false, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    4, 0.25, 0.3, 0.25, 0.01);
        }
    }
}
