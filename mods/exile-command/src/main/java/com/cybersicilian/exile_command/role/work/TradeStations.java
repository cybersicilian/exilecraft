package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreWork;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;

/**
 * Station trades work their town's stations (#2467, docs/plans/districts.md § 9): a townsperson whose trade's skill a
 * station in their town trains (a smith at a forge, a cook at a pot) works it in the work phase as a station hand would,
 * unhired and unpaid (it is their own trade), and while one did real work there today the trade makes no abstract
 * daily figure ({@link RealWork}). A town with no such station keeps the figure (never leave a hole). Stations are found
 * by a scan around the town's centre, and by the work spots of the buildings it raised (#2519), cached per town
 * for every skill at once; each is held by one tradesperson at a time.
 */
public final class TradeStations {
    /** How far from the town's centre stations are looked for, across and up or down. */
    static final int RADIUS = 48, HEIGHT = 16;
    /** Ticks a scan is kept; a claim lapses when its holder hasn't worked it for this long. */
    static final int KEEP = 1200, HOLD = 400;
    /** Ticks before a town is searched again for a trade it had no station for: one may have just been raised. */
    static final int KEEP_NONE = 100;
    /** A trade counts as worked in the world for a day after its last real stroke. */
    static final long DAY = 24000;

    private record Town(ResourceKey<Level> dimension, BlockPos center) {}
    private record Scan(long tick, Map<String, List<BlockPos>> stations) {}
    private record Claim(UUID holder, long tick) {}

    private static final Map<Town, Scan> SCANS = new HashMap<>();
    private static final Map<BlockPos, Claim> CLAIMS = new HashMap<>();
    /** Stations that could do nothing when a tradesperson tried them, and when that was: passed over for {@link #KEEP}. */
    private static final Map<BlockPos, Long> REFUSED = new HashMap<>();
    private static final Map<Town, Map<String, Long>> WORKED = new HashMap<>();

    private TradeStations() {}

    /** The station in its town {@code mob} should work for its trade, claimed for it; empty when there is none free. */
    static Optional<BlockPos> claim(ServerLevel level, PathfinderMob mob, String skill, BlockPos center) {
        long now = level.getGameTime();
        Town town = new Town(level.dimension(), center.immutable());
        Scan scan = SCANS.get(town);
        if (scan == null || now < scan.tick() || now - scan.tick() > (scan.stations().containsKey(skill) ? KEEP : KEEP_NONE)) {
            scan = new Scan(now, scan(level, center));
            SCANS.put(town, scan);
        }
        UUID me = mob.getUUID();
        Optional<BlockPos> pick = scan.stations().getOrDefault(skill, List.of()).stream()
                .filter(p -> free(p, me, now) && !refused(p, now))
                .min(Comparator.comparingDouble(p -> mob.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5)));
        pick.ifPresent(p -> CLAIMS.put(p, new Claim(me, now)));
        return pick;
    }

    /** A station may have been removed or reassigned during the walk to fetch ingredients. */
    static boolean renew(ServerLevel level, BlockPos at, PathfinderMob mob, String skill) {
        Claim claim = CLAIMS.get(at);
        if (claim == null || !claim.holder().equals(mob.getUUID()) || !level.hasChunkAt(at)
                || CoreWork.stationSkill(level, at).filter(skill::equals).isEmpty()) return false;
        CLAIMS.put(at.immutable(), new Claim(mob.getUUID(), level.getGameTime()));
        return true;
    }

    private static boolean refused(BlockPos p, long now) {
        Long at = REFUSED.get(p);
        return at != null && now >= at && now - at < KEEP;
    }

    /** {@code mob} found that the station at {@code at} can't work as it stands: it is let go, and the next one tried. */
    static void refuse(ServerLevel level, BlockPos at, PathfinderMob mob) {
        long now = level.getGameTime();
        REFUSED.values().removeIf(t -> now < t || now - t >= KEEP);
        REFUSED.put(at.immutable(), now);
        release(at, mob);
    }

    private static boolean free(BlockPos p, UUID me, long now) {
        Claim c = CLAIMS.get(p);
        return c == null || c.holder().equals(me) || now - c.tick() > HOLD || now < c.tick();
    }

    /** Every station of the town at {@code center} by the skill it trains. */
    private static Map<String, List<BlockPos>> scan(ServerLevel level, BlockPos center) {
        Map<String, List<BlockPos>> out = new HashMap<>();
        for (BlockPos p : CoreWork.stations(level, center, RADIUS, HEIGHT)) {
            if (CommonsRoles.townCenter(level, p).filter(center::equals).isPresent()) add(level, out, p);
        }
        // Stations by the work spots of buildings the town raised from blueprints (#2519), however far out they stand.
        if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) {
            for (BlockPos w : com.cybersicilian.exile_command.compat.CommonsTowns.workSpots(level, center)) {
                for (BlockPos p : BlockPos.betweenClosed(w.offset(-1, -1, -1), w.offset(1, 1, 1))) {
                    if (level.hasChunkAt(p) && CoreWork.isStation(level, p)) add(level, out, p.immutable());
                }
            }
        }
        return out;
    }

    private static void add(ServerLevel level, Map<String, List<BlockPos>> out, BlockPos p) {
        CoreWork.stationSkill(level, p).ifPresent(skill -> {
            List<BlockPos> at = out.computeIfAbsent(skill, k -> new ArrayList<>());
            if (!at.contains(p)) at.add(p);
        });
    }

    /** {@code mob} did real work at {@code station} for {@code trade}: it keeps the claim, and the trade counts as worked. */
    static void worked(ServerLevel level, PathfinderMob mob, BlockPos station, BlockPos center, String trade) {
        long now = level.getGameTime();
        CLAIMS.put(station.immutable(), new Claim(mob.getUUID(), now));
        WORKED.computeIfAbsent(new Town(level.dimension(), center.immutable()), t -> new HashMap<>()).put(trade, now);
    }

    /** Whether a tradesperson of {@code trade} did real work at a station of the town at {@code center} in the last day. */
    public static boolean workedToday(ServerLevel level, BlockPos center, String trade) {
        Long last = WORKED.getOrDefault(new Town(level.dimension(), center), Map.of()).get(trade);
        long now = level.getGameTime();
        return last != null && now >= last && now - last < DAY;
    }

    /** Who holds the station at {@code at} for their own trade now (the post's town layer, #2440), if anyone. */
    public static Optional<UUID> holder(ServerLevel level, BlockPos at) {
        Claim c = CLAIMS.get(at);
        long now = level.getGameTime();
        return c != null && now >= c.tick() && now - c.tick() <= HOLD ? Optional.of(c.holder()) : Optional.empty();
    }

    /** Lets go of a station (it is gone, or its holder stopped). */
    static void release(BlockPos station, PathfinderMob mob) {
        Claim c = CLAIMS.get(station);
        if (c != null && c.holder().equals(mob.getUUID())) CLAIMS.remove(station);
    }
}
