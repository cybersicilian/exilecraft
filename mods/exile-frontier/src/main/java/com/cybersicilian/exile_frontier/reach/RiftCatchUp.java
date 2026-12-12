package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchEntity;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Act 10's rifts run on the world's clock while nobody plays (#2377; eldritch-end.md § By act): when a player comes
 * back to an Act 10 world, the rifts that would have opened round them while they were away (one chance in
 * {@link RiftEruptions#CHANCE_IN} a real minute) open now, at most {@link #MOST}, so nobody comes home to a ruined base.
 * Each has stood a while, so it has spilled {@link #SPILLS} times already. They open one every {@link #EVERY} ticks after
 * login, once the ground round the player has loaded; a player whose ground keeps refusing them (a ward, a built-up
 * base) lets one go after {@link #MISSES} tries in a row. The time away is the wall clock between logging out and in,
 * since a single-player world's own clock stops while nobody plays.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class RiftCatchUp {
    static final String LEFT = "exile_frontier.rift_left", OWED = "exile_frontier.rifts_owed",
            MISSED = "exile_frontier.rift_misses";
    /** The most rifts one return can open. */
    static final int MOST = 3;
    /** Spill passes a caught-up rift has already made. */
    static final int SPILLS = 12;
    static final int EVERY = 100;
    /** Spots in a row that won't take a rift (warded, built on, unloaded) before one owed rift is let go. */
    static final int MISSES = 12;
    static final long MINUTE_MS = 60_000L;

    private RiftCatchUp() {}

    /** How many rifts a player away {@code minutes} is owed: the expected count, rounded by chance, capped. */
    static int owed(long minutes, RandomSource random) {
        if (minutes <= 0) return 0;
        double expected = (double) minutes / RiftEruptions.CHANCE_IN;
        int n = (int) expected;
        if (random.nextDouble() < expected - n) n++;
        return Math.min(MOST, n);
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) player.getPersistentData().putLong(LEFT, System.currentTimeMillis());
    }

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player.getServer() == null) return;
        CompoundTag data = player.getPersistentData();
        if (!data.contains(LEFT) || !FoundryData.get(player.getServer()).hasFlag(SelenarchEntity.FLAG)) return;
        long minutes = (System.currentTimeMillis() - data.getLong(LEFT)) / MINUTE_MS;
        data.remove(LEFT);
        int owed = owed(minutes, player.getRandom());
        if (owed > 0) data.putInt(OWED, Math.min(MOST, data.getInt(OWED) + owed));
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player.tickCount % EVERY != 0 || player.isSpectator()) return;
        CompoundTag data = player.getPersistentData();
        int owed = data.getInt(OWED);
        ServerLevel level = player.serverLevel();
        if (owed <= 0 || level.dimension() != Level.OVERWORLD) return;
        BlockPos at = RiftEruptions.open(level, player, level.getRandom(), false);
        if (at == null) {         // that spot wouldn't take one; try again, and after enough tries let it go
            int misses = data.getInt(MISSED) + 1;
            if (misses < MISSES) {
                data.putInt(MISSED, misses);
                return;
            }
        }
        data.remove(MISSED);
        if (at != null) for (int i = 0; i < SPILLS; i++) RiftBlock.spill(level, at, level.getRandom());
        if (owed > 1) data.putInt(OWED, owed - 1);
        else data.remove(OWED);
    }
}
