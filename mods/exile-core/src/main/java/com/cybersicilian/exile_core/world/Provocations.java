package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.ProvocationRules;
import com.cybersicilian.exile.rules.ProvocationRules.Outcome;
import com.cybersicilian.exile.rules.ProvocationRules.Row;
import com.cybersicilian.exile.rules.ProvocationRules.Step;
import com.cybersicilian.exile.rules.ProvocationRules.Tracker;
import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.event.MobLevels;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Regional provocation spawns (#3375; docs/inspiration/2026-12-06-mobs-for-scaling.md § P4 and § 3 row 3):
 * tree felling, over-hunting wild animals ({@link AnimalPopulations}, #3341), and Act 6 deep drilling each advance a
 * per-region counter in 8 by 8 chunk regions. Crossing {@code warn_at} plays a diegetic warning; crossing
 * {@code spawn_at} wakes the row's response near the site.
 */
public final class Provocations extends SimpleJsonResourceReloadListener {
    public static final Provocations INSTANCE = new Provocations();
    public static final String DROP_TAG = "exile_core:provocation_drop";
    public static final int DEEP_DRILL_ACT = 6;

    private static final Map<String, Row> DEFAULTS = Map.of(
            "felling", new Row("felling", 1, 48, 64, 12000L, "creak",
                    List.of("exile_wilderness:larvikite_golem", "minecraft:iron_golem"), 1, ""),
            "over_hunting", new Row("over_hunting", 1, 10, 14, 12000L, "prowl",
                    List.of("exile_frontier:stormhound", "minecraft:ravager"), 1, ""),
            "deep_drilling", new Row("deep_drilling", 6, 8, 12, 12000L, "tremor",
                    List.of("minetorio:medium_biter", "minetorio:small_biter", "minecraft:silverfish"), 3,
                    "complicated_bees:royal_jelly"));

    private volatile Map<String, Row> rows = DEFAULTS;

    private Provocations() {
        super(new Gson(), "exile/provocations");
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Provocations::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(Provocations::onDeath);
    }

    public Map<String, Row> rows() { return rows; }

    @Nullable
    public Row row(String id) { return rows.getOrDefault(id, DEFAULTS.get(id)); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, Row> read = new LinkedHashMap<>(DEFAULTS);
        files.forEach((file, json) -> {
            try {
                for (JsonElement el : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "rows")) {
                    Row r = parse(el.getAsJsonObject());
                    read.put(r.id(), r);
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad provocation table {}: {}", file, ex.getMessage());
            }
        });
        rows = Map.copyOf(read);
    }

    private static Row parse(JsonObject o) {
        List<String> entities = new ArrayList<>();
        if (o.has("entities")) {
            for (JsonElement e : GsonHelper.getAsJsonArray(o, "entities")) entities.add(e.getAsString());
        } else if (o.has("entity")) {
            entities.add(GsonHelper.getAsString(o, "entity"));
        }
        return new Row(
                GsonHelper.getAsString(o, "id"),
                GsonHelper.getAsInt(o, "min_act", 1),
                GsonHelper.getAsInt(o, "warn_at"),
                GsonHelper.getAsInt(o, "spawn_at"),
                GsonHelper.getAsLong(o, "cooldown_ticks", 12000L),
                GsonHelper.getAsString(o, "warning_cue", "tremor"),
                entities,
                GsonHelper.getAsInt(o, "count", 1),
                GsonHelper.getAsString(o, "drop", ""));
    }

    /** Records natural log felling outside player-placed logs. */
    private static void onBlockBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || e.getPlayer() instanceof FakePlayer) return;
        if (!e.getState().is(BlockTags.LOGS)) return;
        BlockPos pos = e.getPos();
        LevelChunk chunk = level.getChunkAt(pos);
        if (chunk.hasData(ExileAttachments.PLACED_BLOCKS)) {
            Long2IntOpenHashMap placed = chunk.getData(ExileAttachments.PLACED_BLOCKS);
            if (placed.containsKey(pos.asLong())) return;
        }
        onFell(level, pos, e.getPlayer());
    }

    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level)) return;
        String dropId = e.getEntity().getPersistentData().getString(DROP_TAG);
        if (dropId.isEmpty()) return;
        ResourceLocation id = ResourceLocation.tryParse(dropId);
        if (id != null) {
            BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> e.getEntity().spawnAtLocation(new ItemStack(item)));
        }
    }

    public static Step onFell(ServerLevel level, BlockPos pos, @Nullable Entity actor) {
        return record(level, pos, "felling", 1, actAt(actor, 1), actor);
    }

    public static Step onHunt(ServerLevel level, BlockPos pos, ResourceLocation species, @Nullable Entity actor) {
        return record(level, pos, "over_hunting", "over_hunting/" + species, 1, actAt(actor, 1), actor);
    }

    public static Step onDeepDrill(ServerLevel level, BlockPos pos) {
        return record(level, pos, "deep_drilling", 1, DEEP_DRILL_ACT, null);
    }

    public static Step record(ServerLevel level, BlockPos pos, String rowId, int amount, int act, @Nullable Entity actor) {
        return record(level, pos, rowId, rowId, amount, act, actor);
    }

    private static Step record(ServerLevel level, BlockPos pos, String rowId, String counterId, int amount, int act, @Nullable Entity actor) {
        Row row = INSTANCE.row(rowId);
        if (row == null) return new Step(Outcome.QUIET, new Row(rowId, 1, 1, 2, 0, "", List.of(), 1, ""), 0);
        Data data = Data.get(level);
        Step step = data.tracker.record(AnimalPopulationData.region(pos), row, counterId, amount, act, level.getGameTime());
        data.setDirty();
        if (step.outcome() == Outcome.WARN) telegraph(level, pos, row);
        else if (step.outcome() == Outcome.SPAWN) wake(level, pos, row, actor);
        return step;
    }

    public static void reset(ServerLevel level, BlockPos pos, String rowId) {
        Data data = Data.get(level);
        data.tracker.reset(AnimalPopulationData.region(pos), rowId);
        data.setDirty();
    }

    private static int actAt(@Nullable Entity actor, int fallback) {
        if (actor == null) return fallback;
        var lv = MobLevels.levelOf(actor);
        return lv.isPresent() ? Math.max(fallback, Scaling.actForLevel(lv.getAsInt())) : fallback;
    }

    private static void telegraph(ServerLevel level, BlockPos pos, Row row) {
        switch (row.warningCue()) {
            case "creak" -> {
                level.playSound(null, pos, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.AMBIENT, 1.0F, 0.5F);
                level.sendParticles(ParticleTypes.MYCELIUM, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 16, 1.5, 1.0, 1.5, 0.02);
            }
            case "prowl" -> {
                level.playSound(null, pos, SoundEvents.WOLF_GROWL, SoundSource.HOSTILE, 1.0F, 0.7F);
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 1.0, 0.6, 1.0, 0.02);
            }
            default -> {
                level.playSound(null, pos, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.8F, 0.55F);
                level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 20, 1.5, 0.3, 1.5, 0.05);
            }
        }
    }

    private static void wake(ServerLevel level, BlockPos pos, Row row, @Nullable Entity actor) {
        Optional<EntityType<?>> type = resolveEntity(row.entities());
        if (type.isEmpty()) return;
        level.playSound(null, pos, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.0F, 0.8F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 24, 1.2, 0.8, 1.2, 0.05);
        for (int i = 0; i < row.count(); i++) {
            Entity spawned = type.get().create(level);
            if (spawned == null) continue;
            double ox = (i == 0 ? 1.5 : (level.random.nextDouble() - 0.5) * 4.0);
            double oz = (i == 0 ? 1.5 : (level.random.nextDouble() - 0.5) * 4.0);
            spawned.moveTo(pos.getX() + 0.5 + ox, pos.getY() + 0.5, pos.getZ() + 0.5 + oz, level.random.nextFloat() * 360F, 0F);
            if (spawned instanceof Mob mob) {
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
                if (actor instanceof LivingEntity target) mob.setTarget(target);
            }
            if (!row.dropItem().isEmpty()) spawned.getPersistentData().putString(DROP_TAG, row.dropItem());
            level.addFreshEntity(spawned);
        }
    }

    private static Optional<EntityType<?>> resolveEntity(List<String> candidates) {
        for (String s : candidates) {
            ResourceLocation id = ResourceLocation.tryParse(s);
            if (id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                return BuiltInRegistries.ENTITY_TYPE.getOptional(id);
            }
        }
        return Optional.empty();
    }

    private static final class Data extends SavedData {
        private static final String NAME = "exile_core_provocations";
        private static final Factory<Data> FACTORY = new Factory<>(Data::new, Data::load);
        final Tracker tracker = new Tracker();

        static Data get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag counts = new ListTag();
            tracker.allCounts().forEach((k, v) -> {
                CompoundTag e = new CompoundTag();
                e.putLong("region", k.regionKey());
                e.putString("row", k.rowId());
                e.putInt("count", v);
                counts.add(e);
            });
            tag.put("counts", counts);
            ListTag spawns = new ListTag();
            tracker.allLastSpawns().forEach((k, v) -> {
                CompoundTag e = new CompoundTag();
                e.putLong("region", k.regionKey());
                e.putString("row", k.rowId());
                e.putLong("tick", v);
                spawns.add(e);
            });
            tag.put("last_spawns", spawns);
            return tag;
        }

        private static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            ListTag counts = tag.getList("counts", Tag.TAG_COMPOUND);
            for (int i = 0; i < counts.size(); i++) {
                CompoundTag e = counts.getCompound(i);
                d.tracker.restore(e.getLong("region"), e.getString("row"), e.getInt("count"), Long.MIN_VALUE);
            }
            ListTag spawns = tag.getList("last_spawns", Tag.TAG_COMPOUND);
            for (int i = 0; i < spawns.size(); i++) {
                CompoundTag e = spawns.getCompound(i);
                d.tracker.restore(e.getLong("region"), e.getString("row"), 0, e.getLong("tick"));
            }
            return d;
        }
    }
}
