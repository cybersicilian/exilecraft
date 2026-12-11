package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchEntity;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Act 10's rifts erupting in the overworld (#2377, kept to what the stabilizer needs; docs/progression/eldritch-end.md
 * § By act): once the Selenarch has fallen (Act 9's boss, so Act 10 has begun), each player out in the overworld has a
 * {@link #CHANCE_IN} chance a minute that a rift to a random Reach opens {@link #NEAR} to {@link #FAR} blocks away, in
 * the air over the ground, towns and bases included. The Magnum ward torch keeps them out of its radius
 * ({@link RiftWards}). A rift closes on its own unless a stabilizer's anchors hold it ({@link RiftBlock}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class RiftEruptions {
    static final int EVERY = 1_200, CHANCE_IN = 30, NEAR = 32, FAR = 96;

    private RiftEruptions() {}

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player.tickCount % EVERY != 0 || player.isSpectator()) return;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) return;
        RandomSource random = level.getRandom();
        if (random.nextInt(CHANCE_IN) != 0 || !FoundryData.get(level.getServer()).hasFlag(SelenarchEntity.FLAG)) return;
        double angle = random.nextDouble() * Math.PI * 2;
        int dist = NEAR + random.nextInt(FAR - NEAR + 1);
        int x = player.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
        int z = player.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
        if (!level.hasChunkAt(new BlockPos(x, 0, z))) return;
        BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1, z);
        if (!level.getBlockState(at).isAir() || RiftWards.warded(level, at)) return;
        Reach reach = Reach.values()[random.nextInt(Reach.values().length)];
        level.setBlockAndUpdate(at, ReachRegistry.rift(reach).defaultBlockState());
        RiftFinds.opened(level, at, reach);
        level.playSound(null, at, SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 2.0f, 0.5f);   // the Draw, until music.md's
    }
}
