package net.saksolm.monsterexpansion.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.saksolm.monsterexpansion.MonsterExpansion;
import net.saksolm.monsterexpansion.block.ModBlocks;
import org.jetbrains.annotations.Nullable;

public class EntitySpawnProcessor extends StructureProcessor {
   public static final MapCodec<EntitySpawnProcessor> CODEC = MapCodec.unit(EntitySpawnProcessor::new);

   protected StructureProcessorType<?> getType() {
      return (StructureProcessorType<?>)ModStructureProcessors.ENTITY_SPAWN_PROCESSOR.get();
   }

   @Nullable
   public StructureBlockInfo process(
      LevelReader level,
      BlockPos jigsawPiecePos,
      BlockPos pivot,
      StructureBlockInfo originalBlockInfo,
      StructureBlockInfo currentBlockInfo,
      StructurePlaceSettings settings,
      @Nullable StructureTemplate template
   ) {
      if (!currentBlockInfo.state().is((Block)ModBlocks.ENTITY_MARKER.get())) {
         return currentBlockInfo;
      } else {
         CompoundTag nbt = currentBlockInfo.nbt();
         if (nbt != null && nbt.contains("EntityType")) {
            String entityTypeId = nbt.getString("EntityType");
            ResourceLocation entityRL = ResourceLocation.parse(entityTypeId);
            EntityType<?> type = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.get(entityRL);
            if (type != null && type != EntityType.PIG) {
               if (level instanceof ServerLevelAccessor levelAccessor) {
                  Entity entity = type.create(levelAccessor.getLevel());
                  if (entity != null) {
                     BlockPos markerPos = currentBlockInfo.pos();
                     int clearanceH = (int)Math.ceil((double)entity.getBbHeight());
                     int halfW = (int)Math.ceil((double)entity.getBbWidth() / 2.0);
                     int spawnY = this.findClearSpawnY(levelAccessor, markerPos, clearanceH, halfW);
                     entity.moveTo((double)markerPos.getX() + 0.5, (double)spawnY, (double)markerPos.getZ() + 0.5, 0.0F, 0.0F);
                     if (entity instanceof Mob mob) {
                        mob.setPersistenceRequired();
                     }

                     levelAccessor.addFreshEntity(entity);
                     MonsterExpansion.LOGGER
                        .info("EntitySpawnProcessor: spawned '{}' at {},{},{}", entityTypeId, markerPos.getX(), spawnY, markerPos.getZ());
                  }
               }

               return null;
            } else {
               MonsterExpansion.LOGGER
                  .warn("EntityMarkerBlock at {} has unknown entity type '{}' - skipping spawn.", currentBlockInfo.pos(), entityTypeId);
               return null;
            }
         } else {
            MonsterExpansion.LOGGER.warn("EntityMarkerBlock at {} is missing '{}' NBT tag - skipping spawn.", currentBlockInfo.pos(), "EntityType");
            return null;
         }
      }
   }

   private int findClearSpawnY(ServerLevelAccessor level, BlockPos markerPos, int clearanceH, int halfW) {
      int baseY = markerPos.getY() + 1;

      label45:
      for (int y = baseY; y <= baseY + 32; y++) {
         for (int dy = 0; dy < clearanceH; dy++) {
            for (int dx = -halfW; dx <= halfW; dx++) {
               for (int dz = -halfW; dz <= halfW; dz++) {
                  BlockPos check = new BlockPos(markerPos.getX() + dx, y + dy, markerPos.getZ() + dz);
                  BlockState state = level.getBlockState(check);
                  if (state.isSolid() || !state.getFluidState().isEmpty()) {
                     continue label45;
                  }
               }
            }
         }

         return y;
      }

      return baseY;
   }
}
