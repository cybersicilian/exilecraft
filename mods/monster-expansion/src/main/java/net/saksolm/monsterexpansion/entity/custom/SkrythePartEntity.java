package net.saksolm.monsterexpansion.entity.custom;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.entity.ModEntities;

public class SkrythePartEntity extends LargeMonsterPartEntity<SkrytheEntity> {
   public SkrythePartEntity(EntityType<? extends LivingEntity> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
   }

   public SkrythePartEntity(SkrytheEntity parent, float width, float height, boolean pushes) {
      super((EntityType<? extends LivingEntity>)ModEntities.SKRYTHE_PART.get(), parent, width, height, pushes);
   }

   public SkrythePartEntity(SkrytheEntity parent, float width, float height) {
      super((EntityType<? extends LivingEntity>)ModEntities.SKRYTHE_PART.get(), parent, width, height);
   }
}
