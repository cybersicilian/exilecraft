package com.cybersicilian.exile_frontier.sandswimmer;

import com.cybersicilian.exile.rules.weather.Storm;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The sand-swimmer (#2183; docs/progression/terraria/enemies.md thin spot 5): a desert mob that swims under loose sand
 * and has to be made to surface ({@link SandSwim}). Its type, attributes, parts and spawn rule are kept here so the
 * Frontier's main registry does not grow. It spawns on sand in the deserts, the Scintillant Sands and the Stormglass
 * Erg ({@code neoforge/biome_modifier/sand_swimmer_spawns.json}, tag {@code exile_frontier:sand_swimmer_habitat}); a
 * sandstorm over the spot lets every roll through, clear air one in three ({@link #canSpawn}), so storms bring more.
 *
 * <p>One model, two sizes (Ian's card, 2026-12-04): the young here are drawn at {@link #YOUNG_SCALE}; the sand boss
 * (docs/progression/terraria/bosses.md thin spot 7, not built) is to take {@link #spec} at its own scale, so the player
 * learns the boss's tell from its young. Stand-in: the model, clips and skin are the Mare Lurker's
 * ({@code geo/entity/mare_lurker}), until the swimmer has its own.
 */
public final class SandSwimmers {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** The model the young and the boss share, and the young's size on it. */
    public static final String MODEL = "mare_lurker";
    public static final float YOUNG_SCALE = 0.6F;
    public static final String BODY = "body", MAW = "maw";

    public static final DeferredHolder<EntityType<?>, EntityType<SandSwimmerEntity>> SAND_SWIMMER = ENTITIES.register("sand_swimmer",
            () -> EntityType.Builder.<SandSwimmerEntity>of(SandSwimmerEntity::new, MobCategory.MONSTER)
                    .sized(1.8F * YOUNG_SCALE, 1.2F * YOUNG_SCALE).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":sand_swimmer"));

    /** The young's parts: the body never breaks; the maw is a weak spot, open only while it is up. */
    public static final BossParts.Spec PARTS = spec(YOUNG_SCALE);

    private SandSwimmers() {
    }

    /** The sand-swimmer's parts at {@code scale} of the shared model: the young's, or the boss's. */
    public static BossParts.Spec spec(float scale) {
        return new BossParts.Spec(ExileFrontier.id(MODEL), scale,
                List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(MAW)),
                List.of(BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F), BossParts.Zone.weak(MAW, 2.0F)),
                Blocks.SANDSTONE.defaultBlockState(), SoundEvents.SAND_HIT, SoundEvents.SAND_BREAK);
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(SAND_SWIMMER.get(), SandSwimmerEntity.attributes().build()));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(SAND_SWIMMER.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, SandSwimmers::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        NeoForge.EVENT_BUS.addListener(SandLures::onNote);
        NeoForge.EVENT_BUS.addListener(SandLures::onPiston);
    }

    /** On loose sand, by day or night; in a sandstorm every roll, in clear air one in three. */
    static boolean canSpawn(EntityType<SandSwimmerEntity> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
                            RandomSource random) {
        if (!level.getBlockState(pos.below()).is(BlockTags.SAND)) return false;
        if (!Monster.checkAnyLightMonsterSpawnRules(type, level, why, pos, random)) return false;
        // World generation reads no weather (it runs off the server thread): it gets the clear-air share.
        if (why == MobSpawnType.NATURAL && level instanceof ServerLevel server && sandstorm(server, pos)) return true;
        return random.nextInt(3) == 0;
    }

    static boolean sandstorm(ServerLevel level, BlockPos pos) {
        Storm s = Sky.whiteoutAt(level, pos);
        return s != null && s.kind() == Storm.Kind.SANDSTORM;
    }
}
