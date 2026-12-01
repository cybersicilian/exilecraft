package net.saksolm.monsterexpansion.event;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.entity.ModEntities;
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

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.MOD
)
public class ModEventBusEvents {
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
   public static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
      event.register((EntityType)ModEntities.RHYZA.get(), SpawnPlacementTypes.ON_GROUND, Types.MOTION_BLOCKING_NO_LEAVES, Mob::checkMobSpawnRules, Operation.REPLACE);
      event.register((EntityType)ModEntities.SKRYTHE.get(), SpawnPlacementTypes.ON_GROUND, Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, Operation.REPLACE);
      event.register((EntityType)ModEntities.LEIVEKILTH.get(), SpawnPlacementTypes.ON_GROUND, Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, Operation.REPLACE);
      event.register((EntityType)ModEntities.KOBEKO.get(), SpawnPlacementTypes.ON_GROUND, Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, Operation.REPLACE);
      event.register((EntityType)ModEntities.IGNATHOS.get(), SpawnPlacementTypes.ON_GROUND, Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, Operation.REPLACE);
   }
}
