package net.saksolm.monsterexpansion.worldgen;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModStructureProcessors {
   public static final DeferredRegister<StructureProcessorType<?>> PROCESSORS = DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, "monsterexpansion");
   public static final RegistryObject<StructureProcessorType<EntitySpawnProcessor>> ENTITY_SPAWN_PROCESSOR = PROCESSORS.register(
      "entity_spawner", () -> () -> EntitySpawnProcessor.CODEC
   );

   public static void register(IEventBus eventBus) {
      PROCESSORS.register(eventBus);
   }
}
