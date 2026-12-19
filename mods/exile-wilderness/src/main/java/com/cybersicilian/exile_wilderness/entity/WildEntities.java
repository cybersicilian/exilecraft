package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Exile Wilderness's creatures: the glowworm of the Foxfire Hollows and the overworld's birds (#1777),
 * insects (#1778), salamanders and tree frogs (#1779), the sky critters of the floating islands (#2703), and the
 * crystalback, the gem critter of the caves (#1514). */
public final class WildEntities {
    public static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileWilderness.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Glowworm>> GLOWWORM = TYPES.register("glowworm",
            () -> EntityType.Builder.of(Glowworm::new, MobCategory.AMBIENT).sized(0.3F, 0.75F).clientTrackingRange(8)
                    .build(ExileWilderness.id("glowworm").toString()));

    /** Each bird's type; also which kind a type is, which a bird's constructor asks before its own field is set. */
    public static final Map<WildBird.Kind, DeferredHolder<EntityType<?>, EntityType<WildBird>>> BIRDS = new EnumMap<>(WildBird.Kind.class);

    static {
        for (WildBird.Kind kind : WildBird.Kind.values()) {
            boolean wader = kind.build == WildBird.Build.WADING;
            BIRDS.put(kind, TYPES.register(kind.id(), () -> EntityType.Builder.<WildBird>of((t, l) -> new WildBird(t, l, kind), MobCategory.CREATURE)
                    .sized(wader ? 0.5F : 0.3F, wader ? 1.2F : 0.4F).eyeHeight(wader ? 1.05F : 0.32F).clientTrackingRange(8)
                    .build(ExileWilderness.id(kind.id()).toString())));
        }
    }

    /** The singing insects and the mantis (#1778): ambient creatures, which a jar holds. */
    public static final Map<WildInsect.Kind, DeferredHolder<EntityType<?>, EntityType<WildInsect>>> INSECTS = new EnumMap<>(WildInsect.Kind.class);

    static {
        for (WildInsect.Kind kind : WildInsect.Kind.values()) {
            INSECTS.put(kind, TYPES.register(kind.id(), () -> EntityType.Builder.<WildInsect>of((t, l) -> new WildInsect(t, l, kind), MobCategory.AMBIENT)
                    .sized(0.3F, kind == WildInsect.Kind.MANTIS ? 0.5F : 0.25F).clientTrackingRange(5)
                    .build(ExileWilderness.id(kind.id()).toString())));
        }
    }

    /** The salamanders and the tree frog (#1779). */
    public static final Map<Salamander.Kind, DeferredHolder<EntityType<?>, EntityType<Salamander>>> SALAMANDERS = new EnumMap<>(Salamander.Kind.class);
    public static final DeferredHolder<EntityType<?>, EntityType<TreeFrog>> TREE_FROG = TYPES.register("tree_frog",
            () -> EntityType.Builder.<TreeFrog>of(TreeFrog::new, MobCategory.CREATURE).sized(0.3F, 0.3F).clientTrackingRange(8)
                    .build(ExileWilderness.id("tree_frog").toString()));

    static {
        for (Salamander.Kind kind : Salamander.Kind.values()) {
            SALAMANDERS.put(kind, TYPES.register(kind.id(), () -> EntityType.Builder.<Salamander>of((t, l) -> new Salamander(t, l, kind), MobCategory.CREATURE)
                    .sized(0.4F, 0.25F).eyeHeight(0.15F).clientTrackingRange(8).build(ExileWilderness.id(kind.id()).toString())));
        }
    }

    /** The sky critters (#2703): the skyjelly and the sky moth, ambient fliers of the floating islands, jar critters. */
    public static final Map<SkyCritter.Kind, DeferredHolder<EntityType<?>, EntityType<SkyCritter>>> SKY_CRITTERS = new EnumMap<>(SkyCritter.Kind.class);

    static {
        for (SkyCritter.Kind kind : SkyCritter.Kind.values()) {
            boolean jelly = kind == SkyCritter.Kind.SKYJELLY;
            SKY_CRITTERS.put(kind, TYPES.register(kind.id(), () -> EntityType.Builder.<SkyCritter>of((t, l) -> new SkyCritter(t, l, kind), MobCategory.AMBIENT)
                    .sized(jelly ? 0.5F : 0.35F, jelly ? 0.6F : 0.3F).clientTrackingRange(8)
                    .build(ExileWilderness.id(kind.id()).toString())));
        }
    }

    /** The sea creatures of our own (#3624): twenty-five kinds, one class ({@link com.cybersicilian.exile_wilderness.entity.sea.SeaCreature}). */
    public static final Map<com.cybersicilian.exile_wilderness.entity.sea.SeaCreature.Kind,
            DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_wilderness.entity.sea.SeaCreature>>> SEA_CREATURES =
            new EnumMap<>(com.cybersicilian.exile_wilderness.entity.sea.SeaCreature.Kind.class);

    static {
        for (var kind : com.cybersicilian.exile_wilderness.entity.sea.SeaCreature.Kind.values()) {
            SEA_CREATURES.put(kind, TYPES.register(kind.id(), () -> EntityType.Builder
                    .<com.cybersicilian.exile_wilderness.entity.sea.SeaCreature>of(
                            (t, l) -> new com.cybersicilian.exile_wilderness.entity.sea.SeaCreature(t, l, kind), kind.category())
                    .sized(kind.width, kind.height).clientTrackingRange(10).build(ExileWilderness.id(kind.id()).toString())));
        }
    }

    /** A spawn egg for each sea creature, in its own colours ({@link com.cybersicilian.exile_wilderness.entity.sea.SeaEggs}). */
    public static final Map<com.cybersicilian.exile_wilderness.entity.sea.SeaCreature.Kind,
            net.neoforged.neoforge.registries.DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem>> SEA_EGGS =
            new EnumMap<>(com.cybersicilian.exile_wilderness.entity.sea.SeaCreature.Kind.class);

    static {
        for (var kind : com.cybersicilian.exile_wilderness.entity.sea.SeaCreature.Kind.values()) {
            var colours = com.cybersicilian.exile_wilderness.entity.sea.SeaEggs.of(kind);
            var type = SEA_CREATURES.get(kind);
            SEA_EGGS.put(kind, com.cybersicilian.exile_wilderness.block.WildBlocks.ITEMS.register(kind.id() + "_spawn_egg",
                    () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(type, colours.shell(), colours.spots(),
                            new net.minecraft.world.item.Item.Properties())));
        }
    }

    /** The crystalback (#1514): one cave critter for every gem, its gem the place's ({@link GemCritterHomes}). */
    public static final DeferredHolder<EntityType<?>, EntityType<Crystalback>> CRYSTALBACK = TYPES.register("crystalback",
            () -> EntityType.Builder.<Crystalback>of(Crystalback::new, MobCategory.AMBIENT).sized(0.4F, 0.35F).eyeHeight(0.2F)
                    .clientTrackingRange(8).build(ExileWilderness.id("crystalback").toString()));

    /** Invisible anchor entity for sittable Larvikite and Marble chairs and couches. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_wilderness.block.cavern.CavernSeatEntity>> CAVERN_SEAT =
            TYPES.register("cavern_seat", () -> EntityType.Builder.of(
                    com.cybersicilian.exile_wilderness.block.cavern.CavernSeatEntity::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F).noSummon().clientTrackingRange(8).build(ExileWilderness.id("cavern_seat").toString()));

    // ---- Larvikite Caverns & Marble Galleries guardians -----------------------------------------------------------
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_wilderness.entity.cavern.LarvikiteElemental>> LARVIKITE_ELEMENTAL =
            TYPES.register("larvikite_elemental", () -> EntityType.Builder.of(
                    com.cybersicilian.exile_wilderness.entity.cavern.LarvikiteElemental::new, MobCategory.MONSTER)
                    .sized(0.95F, 1.35F).eyeHeight(0.75F).clientTrackingRange(10)
                    .build(ExileWilderness.id("larvikite_elemental").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_wilderness.entity.cavern.LarvikiteGolem>> LARVIKITE_GOLEM =
            TYPES.register("larvikite_golem", () -> EntityType.Builder.of(
                    com.cybersicilian.exile_wilderness.entity.cavern.LarvikiteGolem::new, MobCategory.MONSTER)
                    .sized(1.05F, 2.25F).eyeHeight(1.95F).clientTrackingRange(10)
                    .build(ExileWilderness.id("larvikite_golem").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_wilderness.entity.cavern.Hoplite>> HOPLITE =
            TYPES.register("hoplite", () -> EntityType.Builder.of(
                    com.cybersicilian.exile_wilderness.entity.cavern.Hoplite::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.98F).eyeHeight(1.74F).clientTrackingRange(10)
                    .build(ExileWilderness.id("hoplite").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_wilderness.entity.cavern.ThrownJavelin>> THROWN_JAVELIN =
            TYPES.register("thrown_javelin", () -> EntityType.Builder.<com.cybersicilian.exile_wilderness.entity.cavern.ThrownJavelin>of(
                    com.cybersicilian.exile_wilderness.entity.cavern.ThrownJavelin::new, MobCategory.MISC)
                    .sized(0.35F, 0.35F).clientTrackingRange(8).updateInterval(10)
                    .build(ExileWilderness.id("thrown_javelin").toString()));
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_wilderness.entity.cavern.Gorgon>> GORGON =
            TYPES.register("gorgon", () -> EntityType.Builder.of(
                    com.cybersicilian.exile_wilderness.entity.cavern.Gorgon::new, MobCategory.MONSTER)
                    .sized(0.65F, 2.05F).eyeHeight(1.78F).clientTrackingRange(10)
                    .build(ExileWilderness.id("gorgon").toString()));

    public static final net.neoforged.neoforge.registries.DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> LARVIKITE_ELEMENTAL_EGG =
            com.cybersicilian.exile_wilderness.block.WildBlocks.ITEMS.register("larvikite_elemental_spawn_egg",
                    () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(LARVIKITE_ELEMENTAL, 0x212D46, 0x7CD3EE, new net.minecraft.world.item.Item.Properties()));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> LARVIKITE_GOLEM_EGG =
            com.cybersicilian.exile_wilderness.block.WildBlocks.ITEMS.register("larvikite_golem_spawn_egg",
                    () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(LARVIKITE_GOLEM, 0x172033, 0x4AA6CC, new net.minecraft.world.item.Item.Properties()));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> HOPLITE_EGG =
            com.cybersicilian.exile_wilderness.block.WildBlocks.ITEMS.register("hoplite_spawn_egg",
                    () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(HOPLITE, 0xDAD5CC, 0xA8783A, new net.minecraft.world.item.Item.Properties()));
    public static final net.neoforged.neoforge.registries.DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GORGON_EGG =
            com.cybersicilian.exile_wilderness.block.WildBlocks.ITEMS.register("gorgon_spawn_egg",
                    () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(GORGON, 0xEBE7DF, 0x309468, new net.minecraft.world.item.Item.Properties()));

    /** The amphibians' reagents (#1779): each one road on the Alchemy map (exile/alchemy_ingredients/amphibians.json). */
    public static final java.util.List<net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item>> REAGENTS =
            java.util.stream.Stream.of("salamander_milk", "eye_of_newt", "tree_frog_slime")
                    .map(com.cybersicilian.exile_wilderness.block.WildBlocks.ITEMS::registerSimpleItem).toList();

    static WildBird.Kind kindOf(EntityType<?> type) {
        for (var e : BIRDS.entrySet()) if (e.getValue().get() == type) return e.getKey();
        throw new IllegalArgumentException(type + " is no wild bird");
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        WildSounds.SOUNDS.register(modBus);
        TreeFrog.VARIANTS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            SALAMANDERS.values().forEach(type -> e.put(type.get(), Salamander.attributes().build()));
            e.put(TREE_FROG.get(), TreeFrog.createAttributes().build());
            e.put(LARVIKITE_ELEMENTAL.get(), com.cybersicilian.exile_wilderness.entity.cavern.LarvikiteElemental.attributes().build());
            e.put(LARVIKITE_GOLEM.get(), com.cybersicilian.exile_wilderness.entity.cavern.LarvikiteGolem.attributes().build());
            e.put(HOPLITE.get(), com.cybersicilian.exile_wilderness.entity.cavern.Hoplite.attributes().build());
            e.put(GORGON.get(), com.cybersicilian.exile_wilderness.entity.cavern.Gorgon.attributes().build());
        });
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> {
            SALAMANDERS.values().forEach(type -> e.register(type.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, level, reason, pos, random) -> Salamander.checkSpawnRules(level, reason, pos, random),
                    RegisterSpawnPlacementsEvent.Operation.REPLACE));
            e.register(TREE_FROG.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING, TreeFrog::checkSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(LARVIKITE_ELEMENTAL.get(), SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    com.cybersicilian.exile_wilderness.entity.cavern.LarvikiteElemental::checkSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(LARVIKITE_GOLEM.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    com.cybersicilian.exile_wilderness.entity.cavern.LarvikiteGolem::checkSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(HOPLITE.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    com.cybersicilian.exile_wilderness.entity.cavern.Hoplite::checkSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(GORGON.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    com.cybersicilian.exile_wilderness.entity.cavern.Gorgon::checkSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });
        modBus.addListener((EntityAttributeCreationEvent e) -> INSECTS.forEach((kind, type) -> e.put(type.get(), WildInsect.attributes(kind).build())));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> INSECTS.forEach((kind, type) -> e.register(type.get(),
                SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING,
                (t, level, reason, pos, random) -> WildInsect.checkSpawnRules(level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE)));
        modBus.addListener((EntityAttributeCreationEvent e) -> BIRDS.forEach((kind, type) -> e.put(type.get(), WildBird.attributes(kind).build())));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> BIRDS.forEach((kind, type) -> e.register(type.get(),
                SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING,
                (t, level, reason, pos, random) -> WildBird.checkSpawnRules(kind, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE)));
        modBus.addListener((EntityAttributeCreationEvent e) -> SKY_CRITTERS.forEach((kind, type) -> e.put(type.get(), SkyCritter.attributes(kind).build())));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> SKY_CRITTERS.forEach((kind, type) -> e.register(type.get(),
                SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (t, level, reason, pos, random) -> SkyCritter.checkSpawnRules(kind, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE)));
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(CRYSTALBACK.get(), Crystalback.attributes().build()));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(CRYSTALBACK.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Crystalback::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        GemCritterHomes.register();
        modBus.addListener((EntityAttributeCreationEvent e) -> SEA_CREATURES.forEach((kind, type) ->
                e.put(type.get(), com.cybersicilian.exile_wilderness.entity.sea.SeaCreature.attributes(kind).build())));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> SEA_CREATURES.forEach((kind, type) -> e.register(type.get(),
                kind.move == com.cybersicilian.exile_wilderness.entity.sea.SeaCreature.Move.SHORE ? SpawnPlacementTypes.ON_GROUND : SpawnPlacementTypes.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (t, level, reason, pos, random) -> com.cybersicilian.exile_wilderness.entity.sea.SeaCreature.checkSpawnRules(kind, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE)));
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(GLOWWORM.get(), Glowworm.attributes().build()));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(GLOWWORM.get(), SpawnPlacementTypes.NO_RESTRICTIONS,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Glowworm::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
    }

    private WildEntities() {
    }
}
