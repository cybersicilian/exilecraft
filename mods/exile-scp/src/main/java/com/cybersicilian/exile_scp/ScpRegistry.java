package com.cybersicilian.exile_scp;

import com.cybersicilian.exile_scp.carbuncle.CarbuncleEntity;
import com.cybersicilian.exile_scp.composer.ComposerEntity;
import com.cybersicilian.exile_scp.composer.ComposerRules;
import com.cybersicilian.exile_scp.gemcrab.GemCrabEntity;
import com.cybersicilian.exile_scp.gemcrab.GemCrabRules;
import com.cybersicilian.exile_scp.glowbulb.GlowbulbBlock;
import com.cybersicilian.exile_scp.glowbulb.GlowbulbBushBlock;
import com.cybersicilian.exile_scp.glowbulb.GlowbulbItem;
import com.cybersicilian.exile_scp.glowbulb.GlowbulbRules;
import com.cybersicilian.exile_scp.leech.LeechRules;
import com.cybersicilian.exile_scp.leech.PowerLeechEntity;
import com.cybersicilian.exile_scp.pest.PestEntity;
import com.cybersicilian.exile_scp.pest.PestRules;
import com.cybersicilian.exile_scp.quiet.BreachBlock;
import com.cybersicilian.exile_scp.quiet.OverworldBreachFeature;
import com.cybersicilian.exile_scp.quiet.QuietTownFeature;
import com.cybersicilian.exile_scp.stalker.StalkerEntity;
import com.cybersicilian.exile_scp.stalker.StalkerRules;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Exile: SCP's entities and items. */
public final class ScpRegistry {
    private ScpRegistry() {}

    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileScp.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileScp.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileScp.MOD_ID);
    static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ExileScp.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<CarbuncleEntity>> CARBUNCLE = ENTITIES.register("carbuncle",
            () -> EntityType.Builder.<CarbuncleEntity>of(CarbuncleEntity::new, MobCategory.MONSTER)
                    .sized(0.8F, 0.625F).eyeHeight(0.1F).clientTrackingRange(8).build(ExileScp.MOD_ID + ":carbuncle"));

    public static final DeferredItem<Item> CARBUNCLE_SPAWN_EGG = ITEMS.register("carbuncle_spawn_egg",
            () -> new DeferredSpawnEggItem(CARBUNCLE, 0x7A1E22, 0xD9827A, new Item.Properties()));
    /** Raw carbuncle: little food and risky raw (Exile Core's food row adds the food poisoning). */
    public static final DeferredItem<Item> RAW_CARBUNCLE = ITEMS.registerSimpleItem("raw_carbuncle",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.1F).build()));
    public static final DeferredItem<Item> COOKED_CARBUNCLE = ITEMS.registerSimpleItem("cooked_carbuncle",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.5F).build()));

    public static final DeferredHolder<EntityType<?>, EntityType<ComposerEntity>> COMPOSER = ENTITIES.register("composer",
            () -> EntityType.Builder.<ComposerEntity>of(ComposerEntity::new, MobCategory.MONSTER)
                    .sized(ComposerRules.WIDTH, ComposerRules.HEIGHT).eyeHeight(2.9F).clientTrackingRange(10)
                    .build(ExileScp.MOD_ID + ":composer"));
    public static final DeferredItem<Item> COMPOSER_SPAWN_EGG = ITEMS.register("composer_spawn_egg",
            () -> new DeferredSpawnEggItem(COMPOSER, 0xE8E1D3, 0x7A1E22, new Item.Properties()));
    /** What is left of a Composer's shell. */
    public static final DeferredItem<Item> PORCELAIN_SHARD = ITEMS.registerSimpleItem("porcelain_shard");
    /** The thing that hummed in its chest. */
    public static final DeferredItem<Item> COMPOSER_ORGAN = ITEMS.registerSimpleItem("composer_organ");

    public static final DeferredHolder<EntityType<?>, EntityType<PestEntity>> PEST = ENTITIES.register("pest",
            () -> EntityType.Builder.<PestEntity>of(PestEntity::new, MobCategory.MONSTER)
                    .sized(PestRules.WIDTH, PestRules.HEIGHT).eyeHeight(0.3F).clientTrackingRange(8)
                    .build(ExileScp.MOD_ID + ":pest"));
    public static final DeferredItem<Item> PEST_SPAWN_EGG = ITEMS.register("pest_spawn_egg",
            () -> new DeferredSpawnEggItem(PEST, 0x4A3B33, 0xC9A07A, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<PowerLeechEntity>> POWER_LEECH = ENTITIES.register("power_leech",
            () -> EntityType.Builder.<PowerLeechEntity>of(PowerLeechEntity::new, MobCategory.MONSTER)
                    .sized(LeechRules.WIDTH, LeechRules.HEIGHT).eyeHeight(0.2F).clientTrackingRange(8)
                    .build(ExileScp.MOD_ID + ":power_leech"));
    public static final DeferredItem<Item> POWER_LEECH_SPAWN_EGG = ITEMS.register("power_leech_spawn_egg",
            () -> new DeferredSpawnEggItem(POWER_LEECH, 0x1E2433, 0x7FE3F0, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<GemCrabEntity>> GEM_CRAB = ENTITIES.register("gem_crab",
            () -> EntityType.Builder.<GemCrabEntity>of(GemCrabEntity::new, MobCategory.MONSTER)
                    .sized(GemCrabRules.WIDTH, GemCrabRules.HEIGHT).eyeHeight(0.35F).clientTrackingRange(8)
                    .build(ExileScp.MOD_ID + ":gem_crab"));
    public static final DeferredItem<Item> GEM_CRAB_SPAWN_EGG = ITEMS.register("gem_crab_spawn_egg",
            () -> new DeferredSpawnEggItem(GEM_CRAB, 0x3B4A52, 0xB8E6F0, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<StalkerEntity>> STALKER = ENTITIES.register("stalker",
            () -> EntityType.Builder.<StalkerEntity>of(StalkerEntity::new, MobCategory.MONSTER)
                    .sized(StalkerRules.WIDTH, StalkerRules.HEIGHT).eyeHeight(2.0F).clientTrackingRange(10)
                    .build(ExileScp.MOD_ID + ":stalker"));
    public static final DeferredItem<Item> STALKER_SPAWN_EGG = ITEMS.register("stalker_spawn_egg",
            () -> new DeferredSpawnEggItem(STALKER, 0x14141A, 0xBFC4C9, new Item.Properties()));

    /** The glowbulb plant (#1059): ripens through four ages, glowing as the bulb swells; picked, it grows again. */
    public static final DeferredBlock<GlowbulbBushBlock> GLOWBULB_BUSH = BLOCKS.registerBlock("glowbulb_plant",
            GlowbulbBushBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak()
                    .randomTicks().sound(SoundType.SWEET_BERRY_BUSH).pushReaction(PushReaction.DESTROY)
                    .lightLevel(s -> GlowbulbRules.bushLight(s.getValue(GlowbulbBushBlock.AGE))));
    /** A picked bulb set down as a light that wilts over a few days. */
    public static final DeferredBlock<GlowbulbBlock> GLOWBULB_LAMP = BLOCKS.registerBlock("glowbulb", GlowbulbBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).noCollission().instabreak().randomTicks()
                    .sound(SoundType.FUNGUS).pushReaction(PushReaction.DESTROY)
                    .lightLevel(s -> GlowbulbRules.bulbLight(s.getValue(GlowbulbBlock.WILT))));
    /** A picked glowbulb: planted on soil it grows a plant, set down elsewhere it is a light. */
    public static final DeferredItem<GlowbulbItem> GLOWBULB = ITEMS.register("glowbulb",
            () -> new GlowbulbItem(GLOWBULB_LAMP.get(), new Item.Properties()));

    /** A breach into the Quiet: found, never crafted; unbreakable like a portal frame. */
    public static final DeferredBlock<BreachBlock> BREACH = BLOCKS.registerBlock("breach", BreachBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F).noCollission()
                    .noLootTable().lightLevel(s -> 3).sound(SoundType.AMETHYST).pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> BREACH_ITEM = ITEMS.registerSimpleBlockItem(BREACH);

    public static final DeferredHolder<Feature<?>, QuietTownFeature> QUIET_TOWN =
            FEATURES.register("quiet_town", () -> new QuietTownFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, OverworldBreachFeature> OVERWORLD_BREACH =
            FEATURES.register("overworld_breach", () -> new OverworldBreachFeature(NoneFeatureConfiguration.CODEC));

    static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        FEATURES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(CARBUNCLE.get(), CarbuncleEntity.createAttributes().build());
            e.put(COMPOSER.get(), ComposerEntity.createAttributes().build());
            e.put(PEST.get(), PestEntity.createAttributes().build());
            e.put(POWER_LEECH.get(), PowerLeechEntity.createAttributes().build());
            e.put(GEM_CRAB.get(), GemCrabEntity.createAttributes().build());
            e.put(STALKER.get(), StalkerEntity.createAttributes().build());
        });
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(CARBUNCLE.get(),
                SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CarbuncleEntity::checkSpawn,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(COMPOSER.get(),
                SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ComposerEntity::checkSpawn,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(PEST.get(),
                SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, PestEntity::checkSpawn,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(POWER_LEECH.get(),
                SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, PowerLeechEntity::checkSpawn,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(GEM_CRAB.get(),
                SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR, GemCrabEntity::checkSpawn,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(STALKER.get(),
                SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, StalkerEntity::checkSpawn,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                e.accept(CARBUNCLE_SPAWN_EGG.get());
                e.accept(COMPOSER_SPAWN_EGG.get());
                e.accept(PEST_SPAWN_EGG.get());
                e.accept(POWER_LEECH_SPAWN_EGG.get());
                e.accept(GEM_CRAB_SPAWN_EGG.get());
                e.accept(STALKER_SPAWN_EGG.get());
            }
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(PORCELAIN_SHARD.get());
                e.accept(COMPOSER_ORGAN.get());
            }
            if (e.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) e.accept(GLOWBULB.get());
            if (e.getTabKey() == CreativeModeTabs.OP_BLOCKS && e.hasPermissions()) e.accept(BREACH_ITEM.get());
            if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
                e.accept(RAW_CARBUNCLE.get());
                e.accept(COOKED_CARBUNCLE.get());
            }
        });
    }
}
