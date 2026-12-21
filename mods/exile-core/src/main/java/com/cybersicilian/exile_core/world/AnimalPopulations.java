package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.wild.RegionalPopulations;
import com.cybersicilian.exile.rules.wild.RegionalPopulations.Abundance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Regional wild animal populations (#3341): kills thin a species in its 8 by 8 chunk region, natural spawns are
 * weighted by what remains (stopping altogether when hunted out), and each new day regrows depleted regions from
 * their outdoor climate ({@link RoomClimates#outdoor}). The Bestiary reads {@link #abundance} as a local word.
 */
public final class AnimalPopulations {
    private static final long TICKS_PER_DAY = 24000L;
    private static final String BRED = "exile_core:population_bred";

    private AnimalPopulations() {}

    /** Called once from {@link FiniteWorld#init}. */
    static void init() {
        NeoForge.EVENT_BUS.addListener(AnimalPopulations::onPosition);
        NeoForge.EVENT_BUS.addListener(AnimalPopulations::onDeath);
        NeoForge.EVENT_BUS.addListener(AnimalPopulations::onBreed);
        NeoForge.EVENT_BUS.addListener(AnimalPopulations::onTick);
    }

    /** Whether {@code type} is a wild animal species tracked by regional populations. */
    public static boolean isTracked(EntityType<?> type) {
        MobCategory cat = type.getCategory();
        return cat == MobCategory.CREATURE || cat == MobCategory.WATER_CREATURE || cat == MobCategory.AXOLOTLS;
    }

    /** Whether {@code entity} counts as a wild animal for thinning and spawn gating (excludes tamed pets). */
    public static boolean isTracked(LivingEntity entity) {
        if (entity.getPersistentData().getBoolean(BRED)) return false;
        if (entity instanceof TamableAnimal tame && tame.isTame()) return false;
        return entity instanceof Animal || entity instanceof WaterAnimal || isTracked(entity.getType());
    }

    /** Current day index for daily regrowth. */
    public static long today(ServerLevel level) { return Math.floorDiv(level.getDayTime(), TICKS_PER_DAY); }

    /** Current population count of {@code species} in {@code pos}'s region. */
    public static double count(ServerLevel level, BlockPos pos, ResourceLocation species) {
        return AnimalPopulationData.get(level).count(level, pos, species, today(level));
    }

    /** Natural spawn weight in {@code [0, 1]} for {@code species} in {@code pos}'s region. */
    public static double spawnWeight(ServerLevel level, BlockPos pos, ResourceLocation species) {
        return RegionalPopulations.spawnWeight(count(level, pos, species), RegionalPopulations.DEFAULT_CAPACITY);
    }

    /** Local abundance word ({@code plenty}, {@code thinning}, {@code scarce}, {@code gone}) for {@code species} near {@code pos}. */
    public static Abundance abundance(ServerLevel level, BlockPos pos, ResourceLocation species) {
        return Abundance.of(count(level, pos, species), RegionalPopulations.DEFAULT_CAPACITY);
    }

    /** Whether a natural spawn of {@code species} at {@code pos} passes the population gate for a roll in {@code [0, 1)}. */
    public static boolean allowsNaturalSpawn(ServerLevel level, BlockPos pos, ResourceLocation species, double roll) {
        return RegionalPopulations.allowsSpawn(count(level, pos, species), RegionalPopulations.DEFAULT_CAPACITY, roll);
    }

    /** Records one wild kill of {@code species} at {@code pos}. */
    public static double recordKill(ServerLevel level, BlockPos pos, ResourceLocation species) {
        return AnimalPopulationData.get(level).recordKills(level, pos, species, 1, today(level));
    }

    /** Resets {@code species} in {@code pos}'s region back to full carrying capacity. */
    public static void resetRegion(ServerLevel level, BlockPos pos, ResourceLocation species) {
        AnimalPopulationData.get(level).reset(pos, species);
    }

    /**
     * The population gate on natural spawns. A chunk's first animals are spawned on a world-generation worker, where
     * the level's random and the population table (plain maps the server thread writes) must not be touched: the
     * level's random threw "Accessing LegacyRandomSource from multiple threads" and crashed a new world 20 s in
     * (2026-12-11). Off the server thread the gate stands aside; a new chunk's region has seen no hunting anyway.
     */
    private static void onPosition(MobSpawnEvent.PositionCheck e) {
        MobSpawnType why = e.getSpawnType();
        if (why != MobSpawnType.NATURAL && why != MobSpawnType.CHUNK_GENERATION) return;
        if (!isTracked(e.getEntity())) return;
        ServerLevel level = e.getLevel().getLevel();
        if (!level.getServer().isSameThread()) return;
        BlockPos pos = BlockPos.containing(e.getX(), e.getY(), e.getZ());
        ResourceLocation species = BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType());
        if (!allowsNaturalSpawn(level, pos, species, level.getRandom().nextDouble())) {
            e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    /** Player-bred offspring are livestock, not animals taken from the wild population. */
    private static void onBreed(BabyEntitySpawnEvent e) {
        if (e.getChild() != null) e.getChild().getPersistentData().putBoolean(BRED, true);
    }

    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level)) return;
        if (!isTracked(e.getEntity())) return;
        ResourceLocation species = BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType());
        recordKill(level, e.getEntity().blockPosition(), species);
        if (e.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player player)
            Provocations.onHunt(level, e.getEntity().blockPosition(), species, player);
    }

    private static void onTick(ServerTickEvent.Post e) {
        // Check once every 20 ticks whether any level's day counter rolled forward.
        if (e.getServer().getTickCount() % 20 != 0) return;
        for (ServerLevel level : e.getServer().getAllLevels()) {
            AnimalPopulationData.get(level).tickDay(level, today(level));
        }
    }
}
