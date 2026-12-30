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
    /** One minute of server time, independent of changes to daylight. */
    public static final int WARNING = 1200;
    /** How far from a raid's muster a watcher sees it start: twice the muster's distance out from a town's centre. */
    static final int SPOT = 96;

    private NightWatch() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(NightWatch::onTick);
        WatchDuty.init();
        // Core asks whether a town stands near a place (Bushcraft's wild camp, #3015): a town's ground is a circle round its centre
        ExileServices.installTownsNear((level, at, blocks) ->
                SettlementData.get(level.getServer()).nearest(level, at, SettlementData.TOWN_RADIUS + blocks).isPresent());
        // The in-game fantasy atlas reads overworld roads and live towns without depending on Commons (#3207).
        ExileServices.installAtlasRoads(NightWatch::atlasOverlay);
    }

    private static com.cybersicilian.exile_core.api.AtlasRoads.Snapshot atlasOverlay(
            net.minecraft.server.MinecraftServer server, int x0, int z0, int x1, int z1) {
        SettlementData data = SettlementData.get(server);
        String overworld = net.minecraft.world.level.Level.OVERWORLD.location().toString();
        java.util.List<com.cybersicilian.exile_core.api.AtlasRoads.Town> towns = new java.util.ArrayList<>();
        for (SettlementData.Town t : data.towns()) {
            if (!overworld.equals(t.dimension)) continue;
            int tx = t.center.getX(), tz = t.center.getZ();
            if (tx < x0 || tx > x1 || tz < z0 || tz > z1) continue;
            towns.add(new com.cybersicilian.exile_core.api.AtlasRoads.Town(
                    tx, tz, t.settlement.people.size(), t.settlement.name == null ? "" : t.settlement.name));
        }
        java.util.List<com.cybersicilian.exile_core.api.AtlasRoads.Line> roads = new java.util.ArrayList<>();
        for (com.cybersicilian.exile_commons.town.Transport.Link link : data.links()) {
            var a = data.town(link.a);
            var b = data.town(link.b);
            if (a.isEmpty() || b.isEmpty()) continue;
            if (!overworld.equals(a.get().dimension) || !overworld.equals(b.get().dimension)) continue;
            boolean dotted = link.sea || link.built == com.cybersicilian.exile_commons.town.Transport.Kind.TRAIL;
            int[] xz;
            if (link.route != null && link.route.size() >= 2) {
                int n = link.route.size();
                int step = Math.max(1, (n - 1) / 48);
                int count = (n - 1) / step + 1;
                boolean tail = ((n - 1) % step) != 0;
                xz = new int[(count + (tail ? 1 : 0)) * 2];
                int k = 0;
                int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
                for (int i = 0; i < n; i += step) {
                    int px = link.route.x(i), pz = link.route.z(i);
                    xz[k++] = px;
                    xz[k++] = pz;
                    if (px < minX) minX = px;
                    if (px > maxX) maxX = px;
                    if (pz < minZ) minZ = pz;
                    if (pz > maxZ) maxZ = pz;
                }
                if (tail) {
                    int px = link.route.x(n - 1), pz = link.route.z(n - 1);
                    xz[k++] = px;
                    xz[k++] = pz;
                    if (px < minX) minX = px;
                    if (px > maxX) maxX = px;
                    if (pz < minZ) minZ = pz;
                    if (pz > maxZ) maxZ = pz;
                }
                if (maxX < x0 || minX > x1 || maxZ < z0 || minZ > z1) continue;
            } else {
                int ax = a.get().center.getX(), az = a.get().center.getZ();
                int bx = b.get().center.getX(), bz = b.get().center.getZ();
                if (Math.max(ax, bx) < x0 || Math.min(ax, bx) > x1 || Math.max(az, bz) < z0 || Math.min(az, bz) > z1) continue;
                xz = new int[] {ax, az, bx, bz};
            }
            roads.add(new com.cybersicilian.exile_core.api.AtlasRoads.Line(xz, dotted));
        }
        return new com.cybersicilian.exile_core.api.AtlasRoads.Snapshot(roads, towns);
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

    /** Resolve the first sighting before a leader leaves camp. Any simultaneous lookout can sound the alarm. */
    public static boolean forewarn(ServerLevel level, SettlementData.Town town, BlockPos muster) {
        boolean wake = false, warn = false;
        for (var p : level.players()) {
            if (!p.isAlive() || !NicheActs.real(p) || !watching(p) || !WatchDuty.inTown(p, town.settlement.id)) continue;
            warn |= com.cybersicilian.exile_core.skills.ExileSkills.has(p,
                    com.cybersicilian.exile_core.skills.OddJobsWaveTenPerks.NEVER_SURPRISED);
            wake |= p.blockPosition().distSqr(muster) <= SPOT * SPOT && com.cybersicilian.exile_core.skills.ExileSkills.has(p,
                    com.cybersicilian.exile_core.skills.OddJobsWaveTenPerks.WAKE_THE_TOWN);
        }
        if (!wake && !warn) return false;
        if (wake) TownCall.call(level, town, true, level.getGameTime() + WARNING);
        com.cybersicilian.exile_core.skills.Naps.warning(level, town.center);
        for (var p : level.players()) {
            if (!WatchDuty.inTown(p, town.settlement.id)) continue;
            com.cybersicilian.exile_core.cue.Cue.mark(p, muster);
            p.playNotifySound(net.minecraft.sounds.SoundEvents.RAID_HORN.value(), net.minecraft.sounds.SoundSource.HOSTILE, 1, 1);
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("Raid in 60s · " + muster.toShortString()), true);
        }
        return true;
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
            if (level.hasChunkAt(out) && level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, out.getX(), out.getZ()) <= at.getY() - DROP) return true;
        }
        return false;
    }
}
