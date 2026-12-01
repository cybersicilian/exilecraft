package net.saksolm.monsterexpansion.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class EntityMarkerBlockEntity extends BlockEntity {
   public static final String ENTITY_TYPE_KEY = "EntityType";
   private String entityType = "";

   public EntityMarkerBlockEntity(BlockPos pos, BlockState state) {
      super((BlockEntityType)ModBlockEntities.ENTITY_MARKER.get(), pos, state);
   }

   public String getEntityType() {
      return this.entityType;
   }

   public void setEntityType(String entityType) {
      this.entityType = entityType;
      this.setChanged();
   }

   protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.saveAdditional(tag, registries);
      tag.putString("EntityType", this.entityType);
   }

   protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.loadAdditional(tag, registries);
      if (tag.contains("EntityType")) {
         this.entityType = tag.getString("EntityType");
      }
   }
}
