package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Rimekin (docs/plans/mob-rosters.md, Act 3): the frost spirits of the frozen sea and the snowy taiga, four
 * forms, each a {@link RingBeast} with one verb, held to the plan's "Mobs feel like Minecraft" rules.
 * <ul>
 *   <li><b>Rimeling</b> ({@link RimelingEntity}): glazes the water under you to frosted ice, as Frost Walker does.</li>
 *   <li><b>Whiteout</b> ({@link WhiteoutEntity}): unseen while snow falls on it; only its breath shows.</li>
 *   <li><b>Icebreaker</b> ({@link IcebreakerEntity}): charges and breaks the sea ice you stand on.</li>
 *   <li><b>Rime Mother</b> ({@link RimeMotherEntity}): the rare spawn; her breath freezes you as powder snow does.</li>
 * </ul>
 * Shared here: the cold's own rules, {@link #warm} (block light that would melt ice) and {@link #snowing}. They spawn
 * by the biome modifier {@code exile_frontier:rimekin_spawns}. Written 2026-12-15, not compiled.
 */
public final class RimekinFauna {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** Ice an Icebreaker's charge breaks: thin ice, never packed or blue. */
    public static final TagKey<Block> ICEBREAKER_ICE = TagKey.create(Registries.BLOCK, ExileFrontier.id("icebreaker_ice"));
    /** Block light at which vanilla ice melts (above 11); the Rimekin's verbs fail in it. */
    public static final int MELT_LIGHT = 12;

    public static final DeferredHolder<EntityType<?>, EntityType<RimelingEntity>> RIMELING =
            monster("rimeling", RimelingEntity::new, 0.5F, 0.8F);
    public static final DeferredHolder<EntityType<?>, EntityType<WhiteoutEntity>> WHITEOUT =
            monster("whiteout", WhiteoutEntity::new, 0.9F, 0.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<IcebreakerEntity>> ICEBREAKER =
            monster("icebreaker", IcebreakerEntity::new, 1.6F, 1.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<RimeMotherEntity>> RIME_MOTHER =
            monster("rime_mother", RimeMotherEntity::new, 1.0F, 2.7F);

    /**
     * Where the Rimekin stand: on any block with a sturdy top, plain ice included (vanilla lets only polar bears
     * spawn on ice, so {@code ON_GROUND} would keep them off the frozen sea), with room for a body above it.
     */
    static final SpawnPlacementType ON_FROST = (level, pos, type) -> {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) && open(level, pos) && open(level, pos.above());
    };

    private RimekinFauna() {
    }

    private static boolean open(LevelReader level, BlockPos at) {
        return level.getFluidState(at).isEmpty() && level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }

    /** Whether fire, a torch or a lamp warms {@code at}: block light that melts ice. */
    static boolean warm(Level level, BlockPos at) {
        return level.getBrightness(LightLayer.BLOCK, at) >= MELT_LIGHT;
    }

    /** Whether snow is falling on {@code at}: bad weather, open sky, and a biome cold enough there for snow. */
    static boolean snowing(Level level, BlockPos at) {
        return Sky.rainingNear(level, at) && level.canSeeSky(at)
                && level.getBiome(at).value().getPrecipitationAt(at) == Biome.Precipitation.SNOW;
    }

    private static <T extends Mob> DeferredHolder<EntityType<?>, EntityType<T>> monster(String id, EntityType.EntityFactory<T> factory,
            float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(RimekinFauna::attributes);
        modBus.addListener(RimekinFauna::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(RIMELING.get(), RimelingEntity.rimeling().build());
        event.put(WHITEOUT.get(), WhiteoutEntity.whiteout().build());
        event.put(ICEBREAKER.get(), IcebreakerEntity.icebreaker().build());
        event.put(RIME_MOTHER.get(), RimeMotherEntity.rimeMother().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        place(event, RIMELING.get(), RimekinFauna::inCold);
        place(event, WHITEOUT.get(), RimekinFauna::underSky);
        place(event, ICEBREAKER.get(), RimekinFauna::onIce);
        place(event, RIME_MOTHER.get(), RimekinFauna::underSky);
    }

    /** Rimelings come in any light, wherever there is footing. */
    static boolean inCold(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL;
    }

    /** The Whiteout and the Rime Mother come in the open, where snow can fall on them. */
    static boolean underSky(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && level.canSeeSky(pos);
    }

    /** The Icebreaker comes only onto ice it can break. */
    static boolean onIce(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && level.getBlockState(pos.below()).is(ICEBREAKER_ICE);
    }

    private static <T extends Monster> void place(RegisterSpawnPlacementsEvent event, EntityType<T> type,
            SpawnPlacements.SpawnPredicate<T> rule) {
        event.register(type, ON_FROST, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rule, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
