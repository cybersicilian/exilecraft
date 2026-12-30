package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.model.Beast;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.people.BeastKind;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_legends.delve.DelveBeasts;
import com.cybersicilian.exile_legends.delve.DelveData;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * On-screen beast raids on towns near players after the Wake (#1694): {@code step/Beasts} skips player-owned and
 * player-near towns so their raids are fought in play. When a post-Wake season turns, any living historical beast
 * within reach of such a town rolls its {@code raidPermille} and attacks at the town's edge with a diegetic horn.
 */
public final class RealmBeastRaids {
    /** Approximate block distance per land hop for matching a beast's reach to an overworld town. */
    private static final double BLOCKS_PER_HOP = 1024.0;
    /** Player proximity radius (same as RealmSeasons.NEAR). */
    private static final double NEAR_PLAYER = 2.0 * SettlementData.TOWN_RADIUS;

    private RealmBeastRaids() {}

    /** Evaluates post-Wake beast raids against player-near towns when a live season turns. */
    static void onSeason(MinecraftServer server, int turn) {
        Optional<RealmState> optState = ExileServices.sim().records();
        Optional<RealmData.Made> optMade = RealmData.get(server).made();
        if (optState.isEmpty() || optMade.isEmpty()) return;

        ServerLevel overworld = server.overworld();
        String dim = Level.OVERWORLD.location().toString();
        DelveData delveData = DelveData.get(server);
        LandSurvey survey = optMade.get().survey();
        Map<Integer, Site> sites = optState.get().sites().stream()
                .collect(java.util.stream.Collectors.toMap(s -> s.id().v(), s -> s, (a, b) -> a));
        long seed = overworld.getSeed();

        for (Beast beast : optState.get().beasts()) {
            if (!beast.alive() || delveData.isBeastSlain(beast.id().v())) continue;
            Optional<RealmPeoples.BeastEntry> entry = RealmPeoples.INSTANCE.beast(beast.kind());
            if (entry.isEmpty()) continue;
            BeastKind kind = entry.get().kind();
            SplittableRandom rng = new SplittableRandom(seed ^ (turn * 0x9E3779B97F4A7C15L) ^ beast.id().v());
            if (rng.nextInt(1000) >= kind.raidPermille()) continue;

            Site lair = sites.get(beast.lair().v());
            if (lair == null) continue;
            LandSurvey.Spot spot = survey.at(lair);
            double maxDistSq = Math.pow(Math.max(1, kind.reach()) * BLOCKS_PER_HOP, 2);

            SettlementData.Town prey = null;
            double bestDistSq = maxDistSq;
            for (SettlementData.Town t : SettlementData.get(server).towns()) {
                if (!dim.equals(t.dimension)) continue;
                boolean nearPlayer = overworld.getNearestPlayer(
                        t.center.getX(), t.center.getY(), t.center.getZ(), NEAR_PLAYER, false) != null;
                boolean owned = t.charteredBy != null;
                if (!nearPlayer && !owned) continue;
                double dx = t.center.getX() - spot.x();
                double dz = t.center.getZ() - spot.z();
                double d2 = dx * dx + dz * dz;
                if (d2 <= bestDistSq) {
                    bestDistSq = d2;
                    prey = t;
                }
            }
            if (prey == null) continue;
            DelveData.LairBeast info = delveData.beast(beast.id().v())
                    .orElse(new DelveData.LairBeast(beast.id().v(), beast.kind(), "", 0, List.of(), 0));
            raidTown(overworld, prey, beast.lair().v(), beast.id().v(), info);
        }
    }

    /** Spawns a raiding beast on the edge of {@code town}, sounding a diegetic horn and recording the raid. */
    public static Optional<Mob> raidTown(ServerLevel level, SettlementData.Town town, int lairSite, int beastId,
                                         @Nullable DelveData.LairBeast info) {
        int offset = SettlementData.TOWN_RADIUS + 12;
        int rx = town.center.getX() + offset;
        int rz = town.center.getZ();
        int ry = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rx, rz);
        BlockPos at = new BlockPos(rx, Math.max(level.getMinBuildHeight() + 1, ry), rz);
        Optional<Mob> spawned = DelveBeasts.spawn(level, at, lairSite, beastId, info);
        if (spawned.isPresent()) {
            // The horn is public evidence here. A distant lair or an unsuccessful spawn is not.
            SettlementData.get(level.getServer()).incident(town,
                    com.cybersicilian.exile_commons.finance.Perils.Cause.BEAST,level.getDayTime()/24000L,0);
            level.playSound(null, town.center, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64F, 0.75F);
            String townName = town.settlement.name == null ? "" : town.settlement.name;
            ChronicleData.record(level, "beast_raid", town.center,
                    Map.of("beast", spawned.get().getDisplayName().getString(), "town", townName), List.of(), true);
        }
        return spawned;
    }
}
