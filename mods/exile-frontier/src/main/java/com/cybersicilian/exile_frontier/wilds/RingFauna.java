package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Tolling Ring and Shards fauna (docs/plans/mob-rosters.md, wave 2; #3520): twelve forms for Acts 1 and 2, each
 * a {@link RingBeast} with one verb, held to the plan's "Mobs feel like Minecraft" rules (few boxes, one tell and
 * one act, a verb that plays with the world's own rules).
 * <ul>
 *   <li><b>Pitfiller</b> ({@link PitfillerEntity}): the Knocker grown; brings gravel down behind you.</li>
 *   <li><b>Gallows Bird</b> and <b>Strix</b> ({@link CarrionBirdEntity}): one eats meat left lying; the other
 *   screeches and every monster in earshot turns on you.</li>
 *   <li><b>Mirejaws</b> ({@link MirejawEntity}): the Tadshoal bites only what stands in water, the Gulpjaw's tongue
 *   pulls you in, the Sump Matron swallows you whole.</li>
 *   <li><b>Reedmare</b> ({@link ReedmareEntity}): touch it and it carries you into deep water.</li>
 *   <li><b>Hookburr</b> ({@link HookburrEntity}): each one that latches on slows you more.</li>
 *   <li><b>Cairn wights</b> ({@link WightEntity}): the Barrow Thrall gets up once; the Cairn Warden sleeps until a
 *   block by its cairn is broken.</li>
 *   <li><b>Flitterfang</b> ({@link FlitterfangEntity}): a colony asleep on the cave roof, dropped by light or noise.</li>
 *   <li><b>Dronehorn</b> ({@link DronehornEntity}): hums until the shards near it burst.</li>
 * </ul>
 * Spawns are the biome modifiers {@code exile_frontier:<family>_spawns}. Written 2026-12-15, not compiled.
 */
public final class RingFauna {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** Meat a Gallows Bird comes down for when it is left lying. */
    public static final TagKey<Item> CARRION = TagKey.create(Registries.ITEM, ExileFrontier.id("carrion"));
    /** Shard blocks a Dronehorn's hum bursts. */
    public static final TagKey<Block> DRONEHORN_SHARDS = TagKey.create(Registries.BLOCK, ExileFrontier.id("dronehorn_shards"));

    public static final DeferredHolder<EntityType<?>, EntityType<PitfillerEntity>> PITFILLER =
            monster("pitfiller", PitfillerEntity::new, 0.9F, 1.8F);
    public static final DeferredHolder<EntityType<?>, EntityType<CarrionBirdEntity>> GALLOWS_BIRD =
            monster("gallows_bird", CarrionBirdEntity::new, 0.8F, 0.8F);
    public static final DeferredHolder<EntityType<?>, EntityType<CarrionBirdEntity>> STRIX =
            monster("strix", CarrionBirdEntity::new, 0.7F, 0.7F);
    public static final DeferredHolder<EntityType<?>, EntityType<MirejawEntity>> TADSHOAL =
            monster("tadshoal", MirejawEntity::new, 0.4F, 0.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<MirejawEntity>> GULPJAW =
            monster("gulpjaw", MirejawEntity::new, 0.9F, 0.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<MirejawEntity>> SUMP_MATRON =
            monster("sump_matron", MirejawEntity::new, 1.8F, 1.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<ReedmareEntity>> REEDMARE =
            monster("reedmare", ReedmareEntity::new, 1.3F, 1.7F);
    public static final DeferredHolder<EntityType<?>, EntityType<HookburrEntity>> HOOKBURR =
            monster("hookburr", HookburrEntity::new, 0.4F, 0.4F);
    public static final DeferredHolder<EntityType<?>, EntityType<WightEntity>> BARROW_THRALL =
            monster("barrow_thrall", WightEntity::new, 0.6F, 1.95F);
    public static final DeferredHolder<EntityType<?>, EntityType<WightEntity>> CAIRN_WARDEN =
            monster("cairn_warden", WightEntity::new, 0.8F, 2.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<FlitterfangEntity>> FLITTERFANG =
            monster("flitterfang", FlitterfangEntity::new, 0.5F, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<DronehornEntity>> DRONEHORN =
            monster("dronehorn", DronehornEntity::new, 1.2F, 1.8F);

    private RingFauna() {
    }

    private static <T extends Mob> DeferredHolder<EntityType<?>, EntityType<T>> monster(String id, EntityType.EntityFactory<T> factory,
            float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(RingFauna::attributes);
        modBus.addListener(RingFauna::placements);
        NeoForge.EVENT_BUS.addListener(RingFauna::onMount);
        NeoForge.EVENT_BUS.addListener(RingFauna::onBreak);
        NeoForge.EVENT_BUS.addListener(RingFauna::onPlace);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(PITFILLER.get(), PitfillerEntity.pitfiller().build());
        event.put(GALLOWS_BIRD.get(), CarrionBirdEntity.gallowsBird().build());
        event.put(STRIX.get(), CarrionBirdEntity.strix().build());
        event.put(TADSHOAL.get(), MirejawEntity.tadshoal().build());
        event.put(GULPJAW.get(), MirejawEntity.gulpjaw().build());
        event.put(SUMP_MATRON.get(), MirejawEntity.sumpMatron().build());
        event.put(REEDMARE.get(), ReedmareEntity.reedmare().build());
        event.put(HOOKBURR.get(), HookburrEntity.hookburr().build());
        event.put(BARROW_THRALL.get(), WightEntity.barrowThrall().build());
        event.put(CAIRN_WARDEN.get(), WightEntity.cairnWarden().build());
        event.put(FLITTERFANG.get(), FlitterfangEntity.flitterfang().build());
        event.put(DRONEHORN.get(), DronehornEntity.dronehorn().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        place(event, PITFILLER.get(), SpawnPlacementTypes.ON_GROUND, LandfallFauna::underStone);
        place(event, GALLOWS_BIRD.get(), SpawnPlacementTypes.ON_GROUND, LandfallFauna::byDay);
        place(event, STRIX.get(), SpawnPlacementTypes.ON_GROUND, LandfallFauna::openNight);
        place(event, TADSHOAL.get(), SpawnPlacementTypes.IN_WATER, RingFauna::inWater);
        place(event, GULPJAW.get(), SpawnPlacementTypes.ON_GROUND, LandfallFauna::anyLight);
        place(event, SUMP_MATRON.get(), SpawnPlacementTypes.ON_GROUND, LandfallFauna::anyLight);
        place(event, REEDMARE.get(), SpawnPlacementTypes.ON_GROUND, RingFauna::byWater);
        place(event, HOOKBURR.get(), SpawnPlacementTypes.ON_GROUND, LandfallFauna::anyLight);
        place(event, BARROW_THRALL.get(), SpawnPlacementTypes.ON_GROUND, Monster::checkMonsterSpawnRules);
        place(event, CAIRN_WARDEN.get(), SpawnPlacementTypes.ON_GROUND, LandfallFauna::openNight);
        place(event, FLITTERFANG.get(), SpawnPlacementTypes.ON_GROUND, LandfallFauna::underStone);
        place(event, DRONEHORN.get(), SpawnPlacementTypes.ON_GROUND, LandfallFauna::anyLight);
    }

    /** Tadshoals come in the water itself, in any light. */
    static boolean inWater(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && level.getFluidState(pos).is(FluidTags.WATER);
    }

    /** The Reedmare stands at a bank: on land in any light, with water within three blocks. */
    static boolean byWater(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return Monster.checkAnyLightMonsterSpawnRules(type, level, why, pos, random)
                && BlockPos.findClosestMatch(pos, 3, 1, at -> level.getFluidState(at).is(FluidTags.WATER)).isPresent();
    }

    private static <T extends Monster> void place(RegisterSpawnPlacementsEvent event, EntityType<T> type, SpawnPlacementType where,
            SpawnPlacements.SpawnPredicate<T> rule) {
        event.register(type, where, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rule, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /** A Reedmare's rider cannot climb down while it holds them (sneaking is the only dismount refused). */
    private static void onMount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() instanceof ReedmareEntity mare && mare.isAlive()
                && mare.holding() && event.getEntityMounting() instanceof Player rider && rider.isAlive()
                && rider.isShiftKeyDown()) {
            event.setCanceled(true);
        }
    }

    /** A block broken by a cairn wakes its Warden onto whoever broke it. */
    private static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof Level level && !level.isClientSide) wardens(level, event.getPos(), event.getPlayer(), true);
    }

    /** A block set down by a cairn sends its Warden home. */
    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof Level level && !level.isClientSide && event.getEntity() instanceof Player) {
            wardens(level, event.getPos(), null, false);
        }
    }

    private static void wardens(Level level, BlockPos at, LivingEntity who, boolean taken) {
        for (WightEntity wight : level.getEntitiesOfClass(WightEntity.class, new AABB(at).inflate(WightEntity.CAIRN),
                w -> w.guards(at))) {
            if (taken) wight.rouse(who);
            else wight.appease();
        }
    }
}
