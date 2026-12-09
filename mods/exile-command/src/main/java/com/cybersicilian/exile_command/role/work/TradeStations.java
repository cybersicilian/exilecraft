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
 * by a scan around the town's centre, and by the work spots of the buildings it raised (#2519), cached per town and
 * skill; each is held by one tradesperson at a time.
 */
public final class TradeStations {
    /** How far from the town's centre stations are looked for, across and up or down. */
    static final int RADIUS = 24, HEIGHT = 8;
    /** Ticks a scan is kept; a claim lapses when its holder hasn't worked it for this long. */
    static final int KEEP = 1200, HOLD = 400;
    /** A trade counts as worked in the world for a day after its last real stroke. */
    static final long DAY = 24000;

    private record Town(ResourceKey<Level> dimension, BlockPos center) {}
    private record Scan(long tick, List<BlockPos> stations) {}
    private record Claim(UUID holder, long tick) {}

    private static final Map<Town, Map<String, Scan>> SCANS = new HashMap<>();
    private static final Map<BlockPos, Claim> CLAIMS = new HashMap<>();
    private static final Map<Town, Map<String, Long>> WORKED = new HashMap<>();

    private TradeStations() {}

    /** The station in its town {@code mob} should work for its trade, claimed for it; empty when there is none free. */
    static Optional<BlockPos> claim(ServerLevel level, PathfinderMob mob, String skill, BlockPos center) {
        long now = level.getGameTime();
        Town town = new Town(level.dimension(), center.immutable());
        Scan scan = SCANS.computeIfAbsent(town, t -> new HashMap<>()).get(skill);
        if (scan == null || now - scan.tick() > KEEP || now < scan.tick()) {
            scan = new Scan(now, scan(level, center, skill));
            SCANS.get(town).put(skill, scan);
        }
        UUID me = mob.getUUID();
        Optional<BlockPos> pick = scan.stations().stream()
                .filter(p -> free(p, me, now))
                .min(Comparator.comparingDouble(p -> mob.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5)));
        pick.ifPresent(p -> CLAIMS.put(p, new Claim(me, now)));
        return pick;
    }

    private static boolean free(BlockPos p, UUID me, long now) {
        Claim c = CLAIMS.get(p);
        return c == null || c.holder().equals(me) || now - c.tick() > HOLD || now < c.tick();
    }

    private static List<BlockPos> scan(ServerLevel level, BlockPos center, String skill) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                m.set(center.getX() + x, center.getY(), center.getZ() + z);
                if (!level.hasChunkAt(m)) continue;
                for (int y = -HEIGHT; y <= HEIGHT; y++) {
                    m.setY(center.getY() + y);
                    if (!CoreWork.isStation(level, m)) continue;
                    BlockPos p = m.immutable();
                    if (!CoreWork.stationSkill(level, p).filter(skill::equals).isPresent()) continue;
                    if (CommonsRoles.townCenter(level, p).filter(center::equals).isPresent()) out.add(p);
                }
            }
        }
        // Stations by the work spots of buildings the town raised from blueprints (#2519), however far out they stand.
        if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) {
            for (BlockPos w : com.cybersicilian.exile_command.compat.CommonsTowns.workSpots(level, center)) {
                for (BlockPos p : BlockPos.betweenClosed(w.offset(-1, -1, -1), w.offset(1, 1, 1))) {
                    if (!level.hasChunkAt(p) || !CoreWork.isStation(level, p)) continue;
                    BlockPos q = p.immutable();
                    if (!out.contains(q) && CoreWork.stationSkill(level, q).filter(skill::equals).isPresent()) out.add(q);
                }
            }
        }
        return List.copyOf(out);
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
