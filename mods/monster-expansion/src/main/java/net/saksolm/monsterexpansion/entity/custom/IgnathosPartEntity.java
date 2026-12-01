package net.saksolm.monsterexpansion.entity.custom;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.entity.ModEntities;

public class IgnathosPartEntity extends LargeMonsterPartEntity<IgnathosEntity> {
   public IgnathosPartEntity(EntityType<? extends LivingEntity> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
   }

   public IgnathosPartEntity(IgnathosEntity parent, float width, float height) {
      super((EntityType<? extends LivingEntity>)ModEntities.IGNATHOS_PART.get(), parent, width, height);
   }
}
