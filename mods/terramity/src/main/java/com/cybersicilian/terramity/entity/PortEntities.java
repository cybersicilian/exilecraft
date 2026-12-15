package com.cybersicilian.terramity.entity;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.entity.boss.GobEntity;
import com.cybersicilian.terramity.entity.sniffer.SnifferBeamEntity;
import com.cybersicilian.terramity.entity.sniffer.SpiritBombEntity;
import com.cybersicilian.terramity.entity.sniffer.SuperSnifferEntity;
import com.cybersicilian.terramity.entity.sniffer.UltraSnifferEntity;
import com.cybersicilian.terramity.entity.spire.DungeonEffigyEntity;
import com.cybersicilian.terramity.entity.spire.DungeonSentryEntity;
import com.cybersicilian.terramity.entity.spire.SoulLaserEntity;
import com.cybersicilian.terramity.entity.spire.StygianSoulEntity;
import com.cybersicilian.terramity.entity.spire.TrialGuardianEntity;
import java.util.List;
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

/** The port's entity types, their attributes and spawn rules. tools/keep.json "entities" lists the same ids. */
public final class PortEntities {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Terramity.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<FairyEntity>> PINK_FAIRY = fairy(FairyEntity.Colour.pink);
    public static final DeferredHolder<EntityType<?>, EntityType<FairyEntity>> BLUE_FAIRY = fairy(FairyEntity.Colour.blue);
    public static final DeferredHolder<EntityType<?>, EntityType<FairyEntity>> GREEN_FAIRY = fairy(FairyEntity.Colour.green);

    public static final List<DeferredHolder<EntityType<?>, EntityType<FairyEntity>>> FAIRIES =
            List.of(PINK_FAIRY, BLUE_FAIRY, GREEN_FAIRY);

    // S4: gnomes and Gob (specs/gnomes.md). Ids are upstream's.
    public static final DeferredHolder<EntityType<?>, EntityType<GnomeEntity>> CAVE_GNOME = gnome("cave_gnome", GnomeEntity.Kind.cave);
    public static final DeferredHolder<EntityType<?>, EntityType<GnomeEntity>> ROYAL_GNOME = gnome("royal_gnome", GnomeEntity.Kind.royal);
    public static final DeferredHolder<EntityType<?>, EntityType<GobEntity>> GOB = TYPES.register("gob", () ->
            EntityType.Builder.of(GobEntity::new, MobCategory.MONSTER)
                    .sized(0.8F * GobEntity.SCALE, 1.8F * GobEntity.SCALE).eyeHeight(2.4F)
                    .clientTrackingRange(8).updateInterval(3).build("gob"));
    public static final DeferredHolder<EntityType<?>, EntityType<SoulshotEntity>> SOULSHOT =
            TYPES.register("soulshot_projectile_projectile", () -> EntityType.Builder.<SoulshotEntity>of(SoulshotEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(1).build("soulshot_projectile_projectile"));

    private PortEntities() {
    }

    private static DeferredHolder<EntityType<?>, EntityType<FairyEntity>> fairy(FairyEntity.Colour colour) {
        String id = colour.name() + "_fairy";
        return TYPES.register(id, () -> EntityType.Builder.<FairyEntity>of((t, level) -> new FairyEntity(t, level, colour),
                        MobCategory.AMBIENT)
                .sized(0.6F, 0.6F).clientTrackingRange(4).updateInterval(3)
                .build(id));
    }

    // S5: the Trial Spire (specs/trial-spire.md). The guardian's hand is cut: only the cut grimoire made one.
    public static final DeferredHolder<EntityType<?>, EntityType<TrialGuardianEntity>> TRIAL_GUARDIAN = TYPES.register("trial_guardian", () ->
            EntityType.Builder.of(TrialGuardianEntity::new, MobCategory.MONSTER).fireImmune()
                    .sized(2.1F * TrialGuardianEntity.SCALE, 2.6F * TrialGuardianEntity.SCALE).eyeHeight(2.5F)
                    .clientTrackingRange(6).updateInterval(3).build("trial_guardian"));
    public static final DeferredHolder<EntityType<?>, EntityType<DungeonEffigyEntity>> DUNGEON_EFFIGY = TYPES.register("dungeon_effigy", () ->
            EntityType.Builder.of(DungeonEffigyEntity::new, MobCategory.MONSTER).fireImmune()
                    .sized(1.1F * DungeonEffigyEntity.SCALE, 1.8F * DungeonEffigyEntity.SCALE)
                    .clientTrackingRange(8).updateInterval(3).build("dungeon_effigy"));
    public static final DeferredHolder<EntityType<?>, EntityType<DungeonSentryEntity>> DUNGEON_SENTRY = TYPES.register("dungeon_sentry", () ->
            EntityType.Builder.of(DungeonSentryEntity::new, MobCategory.MISC).sized(0.9F, 1.0F).eyeHeight(1.0F)
                    .clientTrackingRange(4).updateInterval(3).build("dungeon_sentry"));
    public static final DeferredHolder<EntityType<?>, EntityType<StygianSoulEntity>> STYGIAN_SOUL = TYPES.register("stygian_soul", () ->
            EntityType.Builder.of(StygianSoulEntity::new, MobCategory.MONSTER).sized(0.7F, 0.7F)
                    .clientTrackingRange(6).updateInterval(2).build("stygian_soul"));
    public static final DeferredHolder<EntityType<?>, EntityType<SoulLaserEntity>> SOUL_LASER = TYPES.register("soul_laser_projectile", () ->
            EntityType.Builder.<SoulLaserEntity>of(SoulLaserEntity::new, MobCategory.MISC).sized(0.5F, 0.5F)
                    .clientTrackingRange(4).updateInterval(1).build("soul_laser_projectile"));

    // S6: the Super and Ultra Sniffer, their beams and the spirit bomb (specs/sniffers.md).
    public static final DeferredHolder<EntityType<?>, EntityType<SuperSnifferEntity>> SUPER_SNIFFER = TYPES.register("super_sniffer", () ->
            EntityType.Builder.of(SuperSnifferEntity::new, MobCategory.MONSTER).fireImmune()
                    .sized(1.8F * SuperSnifferEntity.SCALE, 5.0F * SuperSnifferEntity.SCALE).eyeHeight(4.7F)
                    .clientTrackingRange(6).updateInterval(3).build("super_sniffer"));
    public static final DeferredHolder<EntityType<?>, EntityType<UltraSnifferEntity>> ULTRA_SNIFFER = TYPES.register("ultra_sniffer", () ->
            EntityType.Builder.of(UltraSnifferEntity::new, MobCategory.MONSTER).fireImmune()
                    .sized(1.8F * UltraSnifferEntity.SCALE, 5.0F * UltraSnifferEntity.SCALE).eyeHeight(4.5F)
                    .clientTrackingRange(6).updateInterval(3).build("ultra_sniffer"));
    public static final DeferredHolder<EntityType<?>, EntityType<SnifferBeamEntity>> SNIFFER_KAMEHAMEHA = beam(SnifferBeamEntity.Kind.kamehameha, "sniffer_kamehameha");
    public static final DeferredHolder<EntityType<?>, EntityType<SnifferBeamEntity>> GALICK_GUN = beam(SnifferBeamEntity.Kind.galick_gun, "galick_gun");
    public static final DeferredHolder<EntityType<?>, EntityType<SnifferBeamEntity>> FINAL_KAMEHAMEHA = beam(SnifferBeamEntity.Kind.final_kamehameha, "final_kamehameha");
    public static final List<DeferredHolder<EntityType<?>, EntityType<SnifferBeamEntity>>> BEAMS =
            List.of(SNIFFER_KAMEHAMEHA, GALICK_GUN, FINAL_KAMEHAMEHA);
    public static final DeferredHolder<EntityType<?>, EntityType<SpiritBombEntity>> SPIRIT_BOMB = TYPES.register("spirit_bomb", () ->
            EntityType.Builder.<SpiritBombEntity>of(SpiritBombEntity::new, MobCategory.MISC).sized(0.2F, 0.2F)
                    .clientTrackingRange(8).updateInterval(2).build("spirit_bomb"));

    private static DeferredHolder<EntityType<?>, EntityType<SnifferBeamEntity>> beam(SnifferBeamEntity.Kind kind, String id) {
        return TYPES.register(id, () -> EntityType.Builder.<SnifferBeamEntity>of((t, level) -> new SnifferBeamEntity(t, level, kind),
                        MobCategory.MISC)
                .sized(0.2F, 0.2F).clientTrackingRange(4).updateInterval(1).build(id));
    }

    private static DeferredHolder<EntityType<?>, EntityType<GnomeEntity>> gnome(String id, GnomeEntity.Kind kind) {
        return TYPES.register(id, () -> EntityType.Builder.<GnomeEntity>of((t, level) -> new GnomeEntity(t, level, kind),
                        MobCategory.AMBIENT)
                .sized(0.6F, 1.0F).clientTrackingRange(8).updateInterval(3).build(id));
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        modBus.addListener(PortEntities::attributes);
        modBus.addListener(PortEntities::spawnPlacements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        FAIRIES.forEach(t -> event.put(t.get(), FairyEntity.attributes().build()));
        event.put(CAVE_GNOME.get(), GnomeEntity.attributes(GnomeEntity.Kind.cave).build());
        event.put(ROYAL_GNOME.get(), GnomeEntity.attributes(GnomeEntity.Kind.royal).build());
        event.put(GOB.get(), GobEntity.attributes().build());
        event.put(TRIAL_GUARDIAN.get(), TrialGuardianEntity.attributes().build());
        event.put(DUNGEON_EFFIGY.get(), DungeonEffigyEntity.attributes().build());
        event.put(DUNGEON_SENTRY.get(), DungeonSentryEntity.attributes().build());
        event.put(STYGIAN_SOUL.get(), StygianSoulEntity.attributes().build());
        event.put(SUPER_SNIFFER.get(), SuperSnifferEntity.attributes().build());
        event.put(ULTRA_SNIFFER.get(), UltraSnifferEntity.attributes().build());
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        FAIRIES.forEach(t -> event.register(t.get(), SpawnPlacementTypes.NO_RESTRICTIONS,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, FairyEntity::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        event.register(CAVE_GNOME.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GnomeEntity::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
