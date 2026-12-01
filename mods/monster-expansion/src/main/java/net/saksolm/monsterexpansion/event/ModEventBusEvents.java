package net.saksolm.monsterexpansion.event;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements.Type;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraftforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.capabilities.IPlayerStun;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.entity.client.ArborixModel;
import net.saksolm.monsterexpansion.entity.client.ArborixSaddleModel;
import net.saksolm.monsterexpansion.entity.client.DistortionOrbModel;
import net.saksolm.monsterexpansion.entity.client.IceSpikeMarkerModel;
import net.saksolm.monsterexpansion.entity.client.IgnathosModel;
import net.saksolm.monsterexpansion.entity.client.IgnathosTailModel;
import net.saksolm.monsterexpansion.entity.client.KobekoModel;
import net.saksolm.monsterexpansion.entity.client.LeivekilthModel;
import net.saksolm.monsterexpansion.entity.client.LeivekilthTailModel;
import net.saksolm.monsterexpansion.entity.client.RakothModel;
import net.saksolm.monsterexpansion.entity.client.RakothTailModel;
import net.saksolm.monsterexpansion.entity.client.RhyzaModel;
import net.saksolm.monsterexpansion.entity.client.RhyzaTailModel;
import net.saksolm.monsterexpansion.entity.client.SkrytheModel;
import net.saksolm.monsterexpansion.entity.client.SkrytheTailModel;
import net.saksolm.monsterexpansion.entity.client.SoundSphereModel;
import net.saksolm.monsterexpansion.entity.client.SupercooledOrbModel;
import net.saksolm.monsterexpansion.entity.client.TarSlugMarkerModel;
import net.saksolm.monsterexpansion.entity.client.cosmetics.ArborixRoyalCosmeticChestModel;
import net.saksolm.monsterexpansion.entity.client.cosmetics.ArborixRoyalCosmeticHeadModel;
import net.saksolm.monsterexpansion.entity.client.cosmetics.ArborixRoyalCosmeticTailModel;
import net.saksolm.monsterexpansion.entity.client.cosmetics.ArborixSkullCosmeticHeadModel;
import net.saksolm.monsterexpansion.entity.client.cosmetics.ArborixTophatCosmeticHeadModel;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;
import net.saksolm.monsterexpansion.entity.custom.IgnathosPartEntity;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthPartEntity;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.entity.custom.RakothPartEntity;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;
import net.saksolm.monsterexpansion.entity.custom.RhyzaPartEntity;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.entity.custom.SkrythePartEntity;
import net.saksolm.monsterexpansion.entity.layers.MonsterModelLayers;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosBootsModel;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosKobekoHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosLeggingsModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthBootsModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthKobekoHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthLeggingsModel;
import net.saksolm.monsterexpansion.item.armor.client.OreKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.OreKobekoHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothBootsModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothKobekoHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothLeggingsModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaBootsModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaKobekoHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaLeggingsModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheBootsModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheKobekoHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheLeggingsModel;
import net.saksolm.monsterexpansion.item.client.CharcrawModel;
import net.saksolm.monsterexpansion.item.client.DuskrendModel;
import net.saksolm.monsterexpansion.item.client.GreatSwordModel;
import net.saksolm.monsterexpansion.item.client.HornOfTheShattercryModel;
import net.saksolm.monsterexpansion.item.client.RimescourgeModel;
import net.saksolm.monsterexpansion.item.client.SpireShellBulwarkModel;
import net.saksolm.monsterexpansion.item.client.TestSwordModel;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.MOD
)
public class ModEventBusEvents {
   @SubscribeEvent
   public static void registerLayers(RegisterLayerDefinitions event) {
      event.registerLayerDefinition(MonsterModelLayers.SKRYTHE_LAYER, SkrytheModel::createBodyLayer);
      event.registerLayerDefinition(MonsterModelLayers.RHYZA_LAYER, RhyzaModel::createBodyLayer);
      event.registerLayerDefinition(MonsterModelLayers.LEIVEKILTH_LAYER, LeivekilthModel::createBodyLayer);
      event.registerLayerDefinition(MonsterModelLayers.RAKOTH_LAYER, RakothModel::createBodyLayer);
      event.registerLayerDefinition(MonsterModelLayers.IGNATHOS_LAYER, IgnathosModel::createBodyLayer);
      event.registerLayerDefinition(ArborixModel.LAYER_LOCATION, ArborixModel::createBodyLayer);
      event.registerLayerDefinition(ArborixSaddleModel.LAYER_LOCATION, ArborixSaddleModel::createBodyLayer);
      event.registerLayerDefinition(ArborixRoyalCosmeticHeadModel.LAYER_LOCATION, ArborixRoyalCosmeticHeadModel::createBodyLayer);
      event.registerLayerDefinition(ArborixRoyalCosmeticChestModel.LAYER_LOCATION, ArborixRoyalCosmeticChestModel::createBodyLayer);
      event.registerLayerDefinition(ArborixRoyalCosmeticTailModel.LAYER_LOCATION, ArborixRoyalCosmeticTailModel::createBodyLayer);
      event.registerLayerDefinition(ArborixTophatCosmeticHeadModel.LAYER_LOCATION, ArborixTophatCosmeticHeadModel::createBodyLayer);
      event.registerLayerDefinition(ArborixSkullCosmeticHeadModel.LAYER_LOCATION, ArborixSkullCosmeticHeadModel::createBodyLayer);
      event.registerLayerDefinition(KobekoModel.LAYER_LOCATION, KobekoModel::createBodyLayer);
      event.registerLayerDefinition(OreKobekoHelmetModel.LAYER_LOCATION, OreKobekoHelmetModel::createBodyLayer);
      event.registerLayerDefinition(OreKobekoChestplateModel.LAYER_LOCATION, OreKobekoChestplateModel::createBodyLayer);
      event.registerLayerDefinition(RhyzaKobekoChestplateModel.LAYER_LOCATION, RhyzaKobekoChestplateModel::createBodyLayer);
      event.registerLayerDefinition(RhyzaKobekoHelmetModel.LAYER_LOCATION, RhyzaKobekoHelmetModel::createBodyLayer);
      event.registerLayerDefinition(SkrytheKobekoChestplateModel.LAYER_LOCATION, SkrytheKobekoChestplateModel::createBodyLayer);
      event.registerLayerDefinition(SkrytheKobekoHelmetModel.LAYER_LOCATION, SkrytheKobekoHelmetModel::createBodyLayer);
      event.registerLayerDefinition(LeivekilthKobekoChestplateModel.LAYER_LOCATION, LeivekilthKobekoChestplateModel::createBodyLayer);
      event.registerLayerDefinition(LeivekilthKobekoHelmetModel.LAYER_LOCATION, LeivekilthKobekoHelmetModel::createBodyLayer);
      event.registerLayerDefinition(RakothKobekoChestplateModel.LAYER_LOCATION, RakothKobekoChestplateModel::createBodyLayer);
      event.registerLayerDefinition(RakothKobekoHelmetModel.LAYER_LOCATION, RakothKobekoHelmetModel::createBodyLayer);
      event.registerLayerDefinition(IgnathosKobekoChestplateModel.LAYER_LOCATION, IgnathosKobekoChestplateModel::createBodyLayer);
      event.registerLayerDefinition(IgnathosKobekoHelmetModel.LAYER_LOCATION, IgnathosKobekoHelmetModel::createBodyLayer);
      event.registerLayerDefinition(SupercooledOrbModel.LAYER_LOCATION, SupercooledOrbModel::createBodyLayer);
      event.registerLayerDefinition(IceSpikeMarkerModel.LAYER_LOCATION, IceSpikeMarkerModel::createBodyLayer);
      event.registerLayerDefinition(TarSlugMarkerModel.LAYER_LOCATION, TarSlugMarkerModel::createBodyLayer);
      event.registerLayerDefinition(DistortionOrbModel.LAYER_LOCATION, DistortionOrbModel::createBodyLayer);
      event.registerLayerDefinition(SoundSphereModel.LAYER_LOCATION, SoundSphereModel::createBodyLayer);
      event.registerLayerDefinition(SkrytheTailModel.LAYER_LOCATION, SkrytheTailModel::createBodyLayer);
      event.registerLayerDefinition(RhyzaTailModel.LAYER_LOCATION, RhyzaTailModel::createBodyLayer);
      event.registerLayerDefinition(LeivekilthTailModel.LAYER_LOCATION, LeivekilthTailModel::createBodyLayer);
      event.registerLayerDefinition(RakothTailModel.LAYER_LOCATION, RakothTailModel::createBodyLayer);
      event.registerLayerDefinition(IgnathosTailModel.LAYER_LOCATION, IgnathosTailModel::createBodyLayer);
      event.registerLayerDefinition(SkrytheHelmetModel.LAYER_LOCATION, SkrytheHelmetModel::createBodyLayer);
      event.registerLayerDefinition(SkrytheChestplateModel.LAYER_LOCATION, SkrytheChestplateModel::createBodyLayer);
      event.registerLayerDefinition(SkrytheLeggingsModel.LAYER_LOCATION, SkrytheLeggingsModel::createBodyLayer);
      event.registerLayerDefinition(SkrytheBootsModel.LAYER_LOCATION, SkrytheBootsModel::createBodyLayer);
      event.registerLayerDefinition(LeivekilthHelmetModel.LAYER_LOCATION, LeivekilthHelmetModel::createBodyLayer);
      event.registerLayerDefinition(LeivekilthChestplateModel.LAYER_LOCATION, LeivekilthChestplateModel::createBodyLayer);
      event.registerLayerDefinition(LeivekilthLeggingsModel.LAYER_LOCATION, LeivekilthLeggingsModel::createBodyLayer);
      event.registerLayerDefinition(LeivekilthBootsModel.LAYER_LOCATION, LeivekilthBootsModel::createBodyLayer);
      event.registerLayerDefinition(RhyzaChestplateModel.LAYER_LOCATION, RhyzaChestplateModel::createBodyLayer);
      event.registerLayerDefinition(RhyzaLeggingsModel.LAYER_LOCATION, RhyzaLeggingsModel::createBodyLayer);
      event.registerLayerDefinition(RhyzaHelmetModel.LAYER_LOCATION, RhyzaHelmetModel::createBodyLayer);
      event.registerLayerDefinition(RhyzaBootsModel.LAYER_LOCATION, RhyzaBootsModel::createBodyLayer);
      event.registerLayerDefinition(RakothChestplateModel.LAYER_LOCATION, RakothChestplateModel::createBodyLayer);
      event.registerLayerDefinition(RakothLeggingsModel.LAYER_LOCATION, RakothLeggingsModel::createBodyLayer);
      event.registerLayerDefinition(RakothHelmetModel.LAYER_LOCATION, RakothHelmetModel::createBodyLayer);
      event.registerLayerDefinition(RakothBootsModel.LAYER_LOCATION, RakothBootsModel::createBodyLayer);
      event.registerLayerDefinition(IgnathosHelmetModel.LAYER_LOCATION, IgnathosHelmetModel::createBodyLayer);
      event.registerLayerDefinition(IgnathosChestplateModel.LAYER_LOCATION, IgnathosChestplateModel::createBodyLayer);
      event.registerLayerDefinition(IgnathosLeggingsModel.LAYER_LOCATION, IgnathosLeggingsModel::createBodyLayer);
      event.registerLayerDefinition(IgnathosBootsModel.LAYER_LOCATION, IgnathosBootsModel::createBodyLayer);
      event.registerLayerDefinition(TestSwordModel.LAYER_LOCATION, TestSwordModel::createBodyLayer);
      event.registerLayerDefinition(RimescourgeModel.LAYER_LOCATION, RimescourgeModel::createBodyLayer);
      event.registerLayerDefinition(CharcrawModel.LAYER_LOCATION, CharcrawModel::createBodyLayer);
      event.registerLayerDefinition(DuskrendModel.LAYER_LOCATION, DuskrendModel::createBodyLayer);
      event.registerLayerDefinition(HornOfTheShattercryModel.LAYER_LOCATION, HornOfTheShattercryModel::createBodyLayer);
      event.registerLayerDefinition(GreatSwordModel.LAYER_LOCATION, GreatSwordModel::createBodyLayer);
      event.registerLayerDefinition(SpireShellBulwarkModel.LAYER_LOCATION, SpireShellBulwarkModel::createBodyLayer);
   }

   @SubscribeEvent
   public static void registerAttributes(EntityAttributeCreationEvent event) {
      event.put((EntityType)ModEntities.SKRYTHE.get(), SkrytheEntity.createAttributes().build());
      event.put((EntityType)ModEntities.SKRYTHE_PART.get(), SkrythePartEntity.createAttributes().build());
      event.put((EntityType)ModEntities.RHYZA.get(), RhyzaEntity.createAttributes().build());
      event.put((EntityType)ModEntities.RHYZA_PART.get(), RhyzaPartEntity.createAttributes().build());
      event.put((EntityType)ModEntities.LEIVEKILTH.get(), LeivekilthEntity.createAttributes().build());
      event.put((EntityType)ModEntities.LEIVEKILTH_PART.get(), LeivekilthPartEntity.createAttributes().build());
      event.put((EntityType)ModEntities.RAKOTH.get(), RakothEntity.createAttributes().build());
      event.put((EntityType)ModEntities.RAKOTH_PART.get(), RakothPartEntity.createAttributes().build());
      event.put((EntityType)ModEntities.IGNATHOS.get(), IgnathosEntity.createAttributes().build());
      event.put((EntityType)ModEntities.IGNATHOS_PART.get(), IgnathosPartEntity.createAttributes().build());
      event.put((EntityType)ModEntities.KOBEKO.get(), KobekoEntity.createAttributes().build());
      event.put((EntityType)ModEntities.ARBORIX.get(), ArborixEntity.createAttributes().build());
   }

   @SubscribeEvent
   public static void registerSpawnPlacements(SpawnPlacementRegisterEvent event) {
      event.register((EntityType)ModEntities.RHYZA.get(), Type.ON_GROUND, Types.MOTION_BLOCKING_NO_LEAVES, Mob::checkMobSpawnRules, Operation.REPLACE);
      event.register((EntityType)ModEntities.SKRYTHE.get(), Type.ON_GROUND, Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, Operation.REPLACE);
      event.register((EntityType)ModEntities.LEIVEKILTH.get(), Type.ON_GROUND, Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, Operation.REPLACE);
      event.register((EntityType)ModEntities.KOBEKO.get(), Type.ON_GROUND, Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, Operation.REPLACE);
      event.register((EntityType)ModEntities.IGNATHOS.get(), Type.ON_GROUND, Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, Operation.REPLACE);
   }

   @SubscribeEvent
   public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
      event.register(IPlayerStun.class);
   }
}
