package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchEntity;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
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
import org.jetbrains.annotations.Nullable;

/**
 * Rifts opening near players, by act (#2377; docs/progression/eldritch-end.md § By act). Once a minute each player
 * outside a ward ({@link RiftWards}) may see one open {@link #NEAR} to {@link #FAR} blocks away, in the air over the
 * ground, leading to a random Reach:
 * <ul>
 *   <li><b>Act 8</b>, once the Ender Dragon has fallen: small brief rifts on the End's outer islands (past
 *   {@link #OUTER} blocks from the centre), 1 in {@link #END_CHANCE_IN}.</li>
 *   <li><b>Act 9</b>, the Dragon down but the Selenarch standing: small brief rifts in the overworld, at night only,
 *   1 in {@link #NIGHT_CHANCE_IN}.</li>
 *   <li><b>Act 10</b>, once the Selenarch has fallen: full rifts anywhere in the overworld, towns and bases included,
 *   day or night, 1 in {@link #CHANCE_IN}. A stabilizer's anchors can hold these open ({@link RiftBlock}).</li>
 * </ul>
 * Brief rifts ({@link RiftBlock#BRIEF}) close within minutes and leave their scar like any other. Act 10 rifts missed
 * while a player was away are caught up when they come back, with a cap ({@link RiftCatchUp}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class RiftEruptions {
    static final int EVERY = 1_200, CHANCE_IN = 30, NIGHT_CHANCE_IN = 90, END_CHANCE_IN = 60, NEAR = 32, FAR = 96;
    /** How far from the End's centre the outer islands begin. */
    static final int OUTER = 1_000;

    private RiftEruptions() {}

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player.tickCount % EVERY != 0 || player.isSpectator()) return;
        ServerLevel level = player.serverLevel();
        RandomSource random = level.getRandom();
        MinecraftServer server = level.getServer();
        if (level.dimension() == Level.OVERWORLD) {
            if (FoundryData.get(server).hasFlag(SelenarchEntity.FLAG)) {
                if (random.nextInt(CHANCE_IN) == 0) open(level, player, random, false);
            } else if (level.isNight() && dragonDown(server) && random.nextInt(NIGHT_CHANCE_IN) == 0) {
                open(level, player, random, true);
            }
        } else if (level.dimension() == Level.END) {
            boolean outer = player.getX() * player.getX() + player.getZ() * player.getZ() > (double) OUTER * OUTER;
            if (outer && dragonDown(server) && random.nextInt(END_CHANCE_IN) == 0) open(level, player, random, true);
        }
    }

    /** Whether the End remembers its Dragon falling (Act 8 is done). */
    static boolean dragonDown(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        return end != null && end.getDragonFight() != null && end.getDragonFight().hasPreviouslyKilledDragon();
    }

    /**
     * Opens a rift to a random Reach over the ground somewhere round the player, unless the spot is unloaded, void or
     * warded; where it opened, or null.
     */
    static @Nullable BlockPos open(ServerLevel level, ServerPlayer player, RandomSource random, boolean brief) {
        double angle = random.nextDouble() * Math.PI * 2;
        int dist = NEAR + random.nextInt(FAR - NEAR + 1);
        int x = player.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
        int z = player.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
        if (!level.hasChunkAt(new BlockPos(x, 0, z))) return null;
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        if (ground <= level.getMinBuildHeight()) return null;   // over the void
        BlockPos at = new BlockPos(x, ground + 1, z);
        if (!level.getBlockState(at).isAir() || RiftWards.warded(level, at)) return null;
        Reach reach = Reach.values()[random.nextInt(Reach.values().length)];
        level.setBlockAndUpdate(at, ReachRegistry.rift(reach).defaultBlockState().setValue(RiftBlock.BRIEF, brief));
        RiftFinds.opened(level, at, reach);
        level.playSound(null, at, SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, brief ? 1.2f : 2.0f, 0.5f);   // the Draw, until music.md's
        return at;
    }
}
