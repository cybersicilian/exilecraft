package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Watchkeeping (#1008): standing watch at night on a wall, tower or roof in a town. Every 30 seconds a player inside a
 * town's bounds ({@link SettlementData#townAt}) at night over that spot ({@link LocalSky#nightAt}), standing under the
 * open sky with a drop of at least {@link #DROP} blocks within {@link #EDGE} of them, trains Watchkeeping: act
 * {@code exile_commons:night_watch}, its row in Core's {@code act_xp/niche.json}. A hilltop has no drop beside it, so
 * only a height you stand on counts, not high ground. A raid that musters within {@link #SPOT} of someone on watch
 * pays them too ({@link #raidSeen}). It also installs Core's {@code TownsNear} from the same towns.
 */
public final class NightWatch {
    public static final ResourceLocation ACT = ExileCommons.id("night_watch");
    /** A raid seen as it musters by someone on watch (#3017). */
    public static final ResourceLocation SPOT_RAID = ExileCommons.id("spot_raid");
    /** Ticks between checks: the niche table's seconds acts pay per 30 s. */
    static final int EVERY = 600;
    /** How far down the ground beside a lookout must be. */
    static final int DROP = 4;
    /** How far out the drop is looked for. */
    static final int EDGE = 2;
    /** How far from a raid's muster a watcher sees it start: twice the muster's distance out from a town's centre. */
    static final int SPOT = 96;

    private NightWatch() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(NightWatch::onTick);
        // Core asks whether a town stands near a place (Bushcraft's wild camp, #3015): a town's ground is a circle round its centre
        ExileServices.installTownsNear((level, at, blocks) ->
                SettlementData.get(level.getServer()).nearest(level, at, SettlementData.TOWN_RADIUS + blocks).isPresent());
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || (p.tickCount + p.getId()) % EVERY != 0 || !NicheActs.real(p)) return;
        if (watching(p)) NicheActs.credit(p, ACT, null, 0);
    }

    /**
     * A raid musters at {@code muster} (Exile Legends' {@code RaidManager.start}, #3017): everyone standing watch
     * ({@link #watching}) within {@link #SPOT} of it saw it start and trains Watchkeeping, act
     * {@code exile_commons:spot_raid}. How many were credited.
     */
    public static int raidSeen(ServerLevel level, BlockPos muster) {
        return raidSeen(level, muster, NightWatch::watching);
    }

    /** The same, with who counts as on watch given; GameTests stand a watcher in without a town or a night. */
    public static int raidSeen(ServerLevel level, BlockPos muster, Predicate<ServerPlayer> onWatch) {
        int seen = 0;
        for (ServerPlayer p : level.players()) {
            if (!NicheActs.real(p) || p.blockPosition().distSqr(muster) > (double) SPOT * SPOT || !onWatch.test(p)) continue;
            NicheActs.credit(p, SPOT_RAID, null, 0);
            seen++;
        }
        return seen;
    }

    /** Whether {@code p} stands watch now: a town's lookout, at night, on their feet. */
    static boolean watching(ServerPlayer p) {
        if (!p.onGround() || p.isSleeping() || p.isSpectator() || p.isPassenger()) return false;
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        return level.canSeeSky(at) && LocalSky.nightAt(level, at) && overDrop(level, at)
                && SettlementData.get(p.server).townAt(level, at).isPresent();
    }

    /** A wall's or roof's edge: the ground somewhere {@link #EDGE} blocks out lies {@link #DROP} or more below the feet. */
    static boolean overDrop(ServerLevel level, BlockPos at) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos out = at.relative(d, EDGE);
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, out.getX(), out.getZ()) <= at.getY() - DROP) return true;
        }
        return false;
    }
}
