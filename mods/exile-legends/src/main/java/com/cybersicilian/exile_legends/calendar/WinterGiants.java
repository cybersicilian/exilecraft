package com.cybersicilian.exile_legends.calendar;

import com.cybersicilian.exile.rules.SeasonalGiants;
import com.cybersicilian.exile.rules.SeasonalGiants.Hemisphere;
import com.cybersicilian.exile.rules.SeasonalGiants.TownCandidate;
import com.cybersicilian.exile.rules.SeasonalGiants.Tracker;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.raids.invasion.InvasionData;
import com.cybersicilian.exile_legends.raids.invasion.InvasionManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Wires {@link SeasonalGiants} into the world calendar and invasion system (#3381): from Act 3 onward, once per local
 * winter in each hemisphere, heralds a {@code exile_legends:winter_giant} invasion targeting the biggest settlement in
 * range.
 */
public final class WinterGiants {
    static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ExileLegends.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<WinterGiantEntity>> WINTER_GIANT =
            ENTITIES.register("winter_giant", () -> EntityType.Builder.<WinterGiantEntity>of(
                    WinterGiantEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(12)
                    .build(ExileLegends.MOD_ID + ":winter_giant"));

    private WinterGiants() {}

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) ->
                e.put(WINTER_GIANT.get(), WinterGiantEntity.createAttributes().build()));
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(WinterGiantGameTest.class));
        NeoForge.EVENT_BUS.addListener(WinterGiants::onJoin);
    }

    /** Called periodically from {@link CalendarHooks#tick}. */
    static void check(MinecraftServer server) {
        if (!FoundryData.get(server).hasFlag(SeasonalGiants.UNLOCK_FLAG)) return;
        ServerLevel overworld = server.overworld();
        if (overworld.players().isEmpty()) return;

        long today = WorldCalendar.today(server);
        double dayOfYear = WorldCalendar.date(server).dayOfYear();
        String overworldId = Level.OVERWORLD.location().toString();

        List<TownCandidate> candidates = new ArrayList<>();
        // Select only towns the invasion system can actually herald, or a larger unwatched town can starve a nearer one.
        for (SettlementData.Town t : InvasionManager.eligibleTowns(server, SeasonalGiants.INVASION_ID)) {
            if (!overworldId.equals(t.dimension)) continue;
            double lat = LocalSeasons.latitude(overworld, t.center.getX() + 0.5, t.center.getZ() + 0.5);
            candidates.add(new TownCandidate(t.settlement.id, t.center.getX() + 0.5, t.center.getZ() + 0.5,
                    t.settlement.population(), t.settlement.tier.ordinal(), lat));
        }
        if (candidates.isEmpty()) return;

        WinterGiantData state = WinterGiantData.get(server);
        for (Hemisphere hemisphere : Hemisphere.values()) {
            long cycle = SeasonalGiants.winterCycle(today, hemisphere);
            if (state.hasClaimed(hemisphere, cycle)) continue;

            Optional<TownCandidate> target = findTargetForPlayers(overworld, hemisphere, dayOfYear, candidates);
            if (target.isEmpty()) continue;

            TownCandidate chosen = target.get();
            if (InvasionManager.heraldNow(server, SeasonalGiants.INVASION_ID,
                    t -> t.settlement.id.equals(chosen.id()))) {
                state.markClaimed(hemisphere, cycle);
                break; // InvasionManager holds one heralded invasion at a time
            }
        }
    }

    private static Optional<TownCandidate> findTargetForPlayers(ServerLevel level, Hemisphere hemisphere,
                                                              double dayOfYear, List<TownCandidate> candidates) {
        List<TownCandidate> picked = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            SeasonalGiants.pickTarget(hemisphere, dayOfYear, player.getX(), player.getZ(),
                    SeasonalGiants.DEFAULT_RANGE, candidates).ifPresent(picked::add);
        }
        if (picked.isEmpty()) return Optional.empty();
        return SeasonalGiants.pickTarget(hemisphere, dayOfYear, picked);
    }

    /** Gives an invasion-spawned giant its target settlement centre so it smashes structures toward town. */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!(event.getEntity() instanceof WinterGiantEntity giant) || giant.townTarget() != null) return;
        InvasionData.Active active = InvasionData.get(level.getServer()).active;
        if (active != null && SeasonalGiants.INVASION_ID.equals(active.id)) {
            giant.setTownTarget(new BlockPos(active.centerX, active.centerY, active.centerZ));
        }
    }

    /** SavedData recording claimed {@code (hemisphere, winterCycle)} keys across restarts. */
    public static final class WinterGiantData extends SavedData {
        private static final String NAME = "exile_legends_winter_giants";
        private final Tracker tracker = new Tracker();

        public static WinterGiantData get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(
                    new SavedData.Factory<>(WinterGiantData::new, WinterGiantData::load, null), NAME);
        }

        public boolean hasClaimed(Hemisphere hemisphere, long winterCycle) {
            return tracker.hasClaimed(hemisphere, winterCycle);
        }

        public void markClaimed(Hemisphere hemisphere, long winterCycle) {
            tracker.markClaimed(hemisphere, winterCycle);
            setDirty();
        }

        public void clearForTest() {
            tracker.restore(List.of());
            setDirty();
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (String key : tracker.snapshot()) list.add(StringTag.valueOf(key));
            tag.put("claimed", list);
            return tag;
        }

        public static WinterGiantData load(CompoundTag tag, HolderLookup.Provider registries) {
            WinterGiantData data = new WinterGiantData();
            List<String> keys = new ArrayList<>();
            ListTag list = tag.getList("claimed", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) keys.add(list.getString(i));
            data.tracker.restore(keys);
            return data;
        }
    }
}
