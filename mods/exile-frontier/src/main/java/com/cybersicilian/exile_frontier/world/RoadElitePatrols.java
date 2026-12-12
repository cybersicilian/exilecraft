package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile.rules.RoadElites;
import com.cybersicilian.exile.rules.RoadElites.EliteSpec;
import com.cybersicilian.exile.rules.RoadElites.PatrolTracker;
import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_commons.world.RoadWorks;
import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.event.MobBudgets;
import com.cybersicilian.exile_core.event.MobLevelTable;
import com.cybersicilian.exile_core.event.MobLevels;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.variant.MobTraits;
import com.cybersicilian.exile_core.variant.VariantRules;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Via Romana night road elites (#3378; docs/inspiration/2026-12-06-mobs-for-scaling.md § P6 and § 3 row 6):
 * in Act 2+ regions, places at most one named Hollowed Outrider elite per 8 by 8 chunk region along a charted Via
 * Romana road at night, scaled to the region's act level. Its kill pays the region's road bounty.
 */
public final class RoadElitePatrols {
    public static final String TAG_REGION = "exile_frontier:road_elite_region";
    public static final String TAG_ACT = "exile_frontier:road_elite_act";
    private static final int CHECK_INTERVAL = 200;
    private static final long TICKS_PER_DAY = 24000L;

    private static final Map<ResourceLocation, PatrolTracker> TRACKERS = new ConcurrentHashMap<>();

    private RoadElitePatrols() {}

    static PatrolTracker tracker(ServerLevel level) {
        return TRACKERS.computeIfAbsent(level.dimension().location(), k -> new PatrolTracker());
    }

    static void resetForTest(ServerLevel level) {
        TRACKERS.remove(level.dimension().location());
    }

    /** Computes the 8x8 chunk region key for {@code pos}. */
    public static long regionKey(BlockPos pos) {
        ChunkPos c = new ChunkPos(pos);
        return ChunkPos.asLong(c.x >> 3, c.z >> 3);
    }

    /** Estimates the local act at {@code pos} from {@link MobLevelTable}. */
    public static int regionAct(ServerLevel level, BlockPos pos) {
        Mob probe = EntityType.PILLAGER.create(level);
        if (probe == null) return 0;
        return MobLevelTable.INSTANCE.bandFor(probe, level, pos)
                .map(band -> Scaling.actForLevel(band.min()))
                .orElse(0);
    }

    /**
     * Attempts to place a road elite at {@code pos} using explicit {@code act}, {@code night}, and {@code onRoad}
     * state (used by world ticks and GameTests).
     */
    public static Optional<Mob> trySpawnAt(ServerLevel level, BlockPos pos, int act, boolean night, boolean onRoad) {
        long region = regionKey(pos);
        long nightIndex = Math.floorDiv(level.getDayTime(), TICKS_PER_DAY);
        Optional<EliteSpec> specOpt = tracker(level).tryPlace(region, act, night, onRoad, nightIndex, "Hollowed Outrider");
        if (specOpt.isEmpty()) return Optional.empty();
        EliteSpec spec = specOpt.get();
        Pillager mob = EntityType.PILLAGER.create(level);
        if (mob == null) return Optional.empty();
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360F, 0F);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        mob.setCustomName(Component.translatable("exile_frontier.road_elite.name"));
        mob.setCustomNameVisible(true);
        mob.setPersistenceRequired();
        mob.getPersistentData().putInt(MobLevels.TAG, spec.level());
        MobBudgets.normalise(mob, spec.level());
        VariantRules.INSTANCE.apothic().ifPresent(r -> MobTraits.apply(mob, r, level));
        CompoundTag data = mob.getPersistentData();
        data.putLong(TAG_REGION, region);
        data.putInt(TAG_ACT, spec.act());
        level.addFreshEntity(mob);
        return Optional.of(mob);
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % CHECK_INTERVAL != 0) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.isSpectator() || !(player.level() instanceof ServerLevel level)) continue;
            BlockPos pos = player.blockPosition();
            if (!LocalSky.isNightAt(level, pos) || !RoadWorks.network.charted(level, pos)) continue;
            int act = regionAct(level, pos);
            if (act >= RoadElites.MIN_ACT) {
                trySpawnAt(level, pos, act, true, true);
            }
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        CompoundTag data = event.getEntity().getPersistentData();
        if (!data.contains(TAG_ACT)) return;
        int act = data.getInt(TAG_ACT);
        long region = data.getLong(TAG_REGION);
        long nightIndex = Math.floorDiv(level.getDayTime(), TICKS_PER_DAY);
        long paid = tracker(level).recordKill(region, act, nightIndex);
        if (paid > 0 && event.getSource().getEntity() instanceof ServerPlayer hunter && !(hunter instanceof FakePlayer)) {
            Purse.add(hunter, paid);
            CrimeActs.bountyHunted(hunter, 1);
        }
    }
}
