package net.saksolm.monsterexpansion.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.entity.custom.IgnathosPartEntity;
import net.saksolm.monsterexpansion.entity.custom.IgnathosTailEntity;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthPartEntity;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthTailEntity;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.entity.custom.RakothPartEntity;
import net.saksolm.monsterexpansion.entity.custom.RakothTailEntity;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.entity.custom.RhyzaPartEntity;
import net.saksolm.monsterexpansion.entity.custom.RhyzaTailEntity;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.entity.custom.SkrythePartEntity;
import net.saksolm.monsterexpansion.entity.custom.SkrytheTailEntity;
import net.saksolm.monsterexpansion.entity.custom.SoundMineEntity;
import net.saksolm.monsterexpansion.entity.custom.effect.HeavingGroundEffectEntity;
import net.saksolm.monsterexpansion.entity.custom.effect.ShockwaveEntity;
import net.saksolm.monsterexpansion.entity.custom.effect.SmashedGroundEffectEntity;
import net.saksolm.monsterexpansion.entity.custom.effect.YellowLightningMarkerEntity;
import net.saksolm.monsterexpansion.entity.custom.projectile.BigFlameGlobEntity;
import net.saksolm.monsterexpansion.entity.custom.projectile.DistortionOrbProjectile;
import net.saksolm.monsterexpansion.entity.custom.projectile.FlameGlobEntity;
import net.saksolm.monsterexpansion.entity.custom.projectile.FlashArrowEntity;
import net.saksolm.monsterexpansion.entity.custom.projectile.IceSpikeMarkerEntity;
import net.saksolm.monsterexpansion.entity.custom.projectile.SoundSphereProjectile;
import net.saksolm.monsterexpansion.entity.custom.projectile.SupercooledOrbEntity;
import net.saksolm.monsterexpansion.entity.custom.projectile.TarSlugMarkerEntity;
import net.saksolm.monsterexpansion.entity.custom.projectile.VolatileGlobEntity;

public class ModEntities {
   public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, "monsterexpansion");
   public static final DeferredHolder<EntityType<?>, EntityType<KobekoEntity>> KOBEKO = ENTITIES.register(
      "kobeko", () -> Builder.<KobekoEntity>of(KobekoEntity::new, MobCategory.CREATURE).sized(0.5F, 1.0F).build("kobeko")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<ArborixEntity>> ARBORIX = ENTITIES.register(
      "arborix", () -> Builder.<ArborixEntity>of(ArborixEntity::new, MobCategory.CREATURE).sized(0.75F, 1.9F).build("arborix")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<SkrytheEntity>> SKRYTHE = ENTITIES.register(
      "skrythe", () -> Builder.<SkrytheEntity>of(SkrytheEntity::new, MobCategory.CREATURE).sized(3.5F, 5.0F).fireImmune().build("skrythe")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<SkrytheTailEntity>> SKRYTHE_TAIL = ENTITIES.register(
      "skrythe_tail", () -> Builder.<SkrytheTailEntity>of(SkrytheTailEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).build("skrythe_tail")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<RhyzaEntity>> RHYZA = ENTITIES.register(
      "rhyza", () -> Builder.<RhyzaEntity>of(RhyzaEntity::new, MobCategory.MONSTER).sized(2.0F, 3.0F).fireImmune().build("rhyza")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<RhyzaTailEntity>> RHYZA_TAIL = ENTITIES.register(
      "rhyza_tail", () -> Builder.<RhyzaTailEntity>of(RhyzaTailEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).build("rhyza_tail")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<LeivekilthEntity>> LEIVEKILTH = ENTITIES.register(
      "leivekilth", () -> Builder.<LeivekilthEntity>of(LeivekilthEntity::new, MobCategory.CREATURE).sized(5.5F, 7.0F).fireImmune().build("leivekilth")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<LeivekilthTailEntity>> LEIVEKILTH_TAIL = ENTITIES.register(
      "leivekilth_tail", () -> Builder.<LeivekilthTailEntity>of(LeivekilthTailEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).build("leivekilth_tail")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<RakothEntity>> RAKOTH = ENTITIES.register(
      "rakoth", () -> Builder.<RakothEntity>of(RakothEntity::new, MobCategory.CREATURE).sized(3.5F, 4.0F).fireImmune().build("rakoth")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<RakothTailEntity>> RAKOTH_TAIL = ENTITIES.register(
      "rakoth_tail", () -> Builder.<RakothTailEntity>of(RakothTailEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).build("rakoth_tail")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<IgnathosEntity>> IGNATHOS = ENTITIES.register(
      "ignathos", () -> Builder.<IgnathosEntity>of(IgnathosEntity::new, MobCategory.CREATURE).sized(2.0F, 3.0F).fireImmune().build("ignathos")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<IgnathosTailEntity>> IGNATHOS_TAIL = ENTITIES.register(
      "ignathos_tail", () -> Builder.<IgnathosTailEntity>of(IgnathosTailEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).build("ignathos_tail")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<SoundMineEntity>> SOUND_MINE = ENTITIES.register(
      "sound_mine", () -> Builder.<SoundMineEntity>of(SoundMineEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(1).build("sound_mine")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<DistortionOrbProjectile>> DISTORTION_ORB = ENTITIES.register(
      "distortion_orb",
      () -> Builder.<DistortionOrbProjectile>of(DistortionOrbProjectile::new, MobCategory.MISC).sized(2.0F, 2.0F).clientTrackingRange(4).updateInterval(10).build("distortion_orb")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<SupercooledOrbEntity>> SUPERCOOLED_ORB = ENTITIES.register(
      "supercooled_orb",
      () -> Builder.<SupercooledOrbEntity>of(SupercooledOrbEntity::new, MobCategory.MISC).sized(2.0F, 2.0F).clientTrackingRange(4).updateInterval(10).build("supercooled_orb")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<ShockwaveEntity>> SHOCKWAVE = ENTITIES.register(
      "shockwave", () -> Builder.<ShockwaveEntity>of(ShockwaveEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().noSave().build("shockwave")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<SoundSphereProjectile>> SOUND_SPHERE = ENTITIES.register(
      "sound_sphere",
      () -> Builder.<SoundSphereProjectile>of(SoundSphereProjectile::new, MobCategory.MISC).sized(1.0F, 1.0F).clientTrackingRange(4).updateInterval(10).build("sound_shere")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<VolatileGlobEntity>> VOLATILE_GLOB = ENTITIES.register(
      "volatile_glob",
      () -> Builder.<VolatileGlobEntity>of(VolatileGlobEntity::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build("volatile_glob")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<FlameGlobEntity>> FLAME_GLOB = ENTITIES.register(
      "flame_glob", () -> Builder.<FlameGlobEntity>of(FlameGlobEntity::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build("flame_glob")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<BigFlameGlobEntity>> BIG_FLAME_GLOB = ENTITIES.register(
      "big_flame_glob",
      () -> Builder.<BigFlameGlobEntity>of(BigFlameGlobEntity::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build("big_flame_glob")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<IceSpikeMarkerEntity>> ICE_SPIKE_MARKER = ENTITIES.register(
      "ice_spike_marker", () -> Builder.<IceSpikeMarkerEntity>of(IceSpikeMarkerEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(8).build("ice_spike_marker")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<TarSlugMarkerEntity>> TAR_SLUG_MARKER = ENTITIES.register(
      "tar_slug_marker", () -> Builder.<TarSlugMarkerEntity>of(TarSlugMarkerEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(8).build("tar_slug_marker")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<FlashArrowEntity>> FLASH_ARROW = ENTITIES.register(
      "flash_arrow", () -> Builder.<FlashArrowEntity>of(FlashArrowEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(20).build("flash_arrow")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<HeavingGroundEffectEntity>> HEAVING_GROUND_EFFECT = ENTITIES.register(
      "heaving_ground_effect",
      () -> Builder.<HeavingGroundEffectEntity>of(HeavingGroundEffectEntity::new, MobCategory.MISC)
            .sized(0.1F, 0.1F)
            .fireImmune()
            .noSave()
            .clientTrackingRange(128)
            .build("heaving_ground_effect")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<SmashedGroundEffectEntity>> SMASHED_GROUND_EFFECT = ENTITIES.register(
      "smashed_ground_effect",
      () -> Builder.<SmashedGroundEffectEntity>of(SmashedGroundEffectEntity::new, MobCategory.MISC)
            .sized(0.1F, 0.1F)
            .fireImmune()
            .noSave()
            .setTrackingRange(128)
            .updateInterval(1)
            .clientTrackingRange(128)
            .build("smashed_ground_effect")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<SkrythePartEntity>> SKRYTHE_PART = ENTITIES.register(
      "skrythe_part",
      () -> Builder.<SkrythePartEntity>of(SkrythePartEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).noSave().noSummon().fireImmune().build("skrythe_part")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<RhyzaPartEntity>> RHYZA_PART = ENTITIES.register(
      "rhyza_part", () -> Builder.<RhyzaPartEntity>of(RhyzaPartEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).noSave().noSummon().fireImmune().build("rhyza_part")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<LeivekilthPartEntity>> LEIVEKILTH_PART = ENTITIES.register(
      "leivekilth_part",
      () -> Builder.<LeivekilthPartEntity>of(LeivekilthPartEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).noSave().noSummon().fireImmune().build("leivekilth_part")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<RakothPartEntity>> RAKOTH_PART = ENTITIES.register(
      "rakoth_part",
      () -> Builder.<RakothPartEntity>of(RakothPartEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).noSave().noSummon().fireImmune().build("rakoth_part")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<IgnathosPartEntity>> IGNATHOS_PART = ENTITIES.register(
      "ignathos_part",
      () -> Builder.<IgnathosPartEntity>of(IgnathosPartEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).noSave().noSummon().fireImmune().build("ignathos_part")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<YellowLightningMarkerEntity>> YELLOW_LIGHTNING_MARKER = ENTITIES.register(
      "yellow_lightning_marker",
      () -> Builder.<YellowLightningMarkerEntity>of(YellowLightningMarkerEntity::new, MobCategory.MISC)
            .sized(0.1F, 0.1F)
            .clientTrackingRange(16)
            .updateInterval(1)
            .build("yellow_lightning_marker")
   );

   public static void register(IEventBus eventBus) {
      ENTITIES.register(eventBus);
   }
}
