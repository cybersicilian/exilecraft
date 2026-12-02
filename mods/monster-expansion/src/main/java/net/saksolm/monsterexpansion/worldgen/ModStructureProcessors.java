package net.saksolm.monsterexpansion.worldgen;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModStructureProcessors {
   public static final DeferredRegister<StructureProcessorType<?>> PROCESSORS = DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, "monsterexpansion");
   public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<EntitySpawnProcessor>> ENTITY_SPAWN_PROCESSOR = PROCESSORS.register(
      "entity_spawner", () -> (StructureProcessorType<EntitySpawnProcessor>) () -> EntitySpawnProcessor.CODEC
   );

   public static void register(IEventBus eventBus) {
      PROCESSORS.register(eventBus);
   }
}
