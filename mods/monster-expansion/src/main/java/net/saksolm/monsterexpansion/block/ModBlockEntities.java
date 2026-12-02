package net.saksolm.monsterexpansion.block;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModBlockEntities {
   public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "monsterexpansion");
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EntityMarkerBlockEntity>> ENTITY_MARKER = BLOCK_ENTITIES.register(
      "entity_marker", () -> Builder.of(EntityMarkerBlockEntity::new, new Block[]{(Block)ModBlocks.ENTITY_MARKER.get()}).build(null)
   );

   public static void register(IEventBus eventBus) {
      BLOCK_ENTITIES.register(eventBus);
   }
}
