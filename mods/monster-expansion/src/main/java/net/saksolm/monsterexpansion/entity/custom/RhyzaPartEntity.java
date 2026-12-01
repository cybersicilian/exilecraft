package net.saksolm.monsterexpansion.entity.custom;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.entity.ModEntities;

public class RhyzaPartEntity extends LargeMonsterPartEntity<RhyzaEntity> {
   public RhyzaPartEntity(EntityType<? extends LivingEntity> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
   }

   public RhyzaPartEntity(RhyzaEntity parent, float width, float height) {
      super((EntityType<? extends LivingEntity>)ModEntities.RHYZA_PART.get(), parent, width, height);
   }
}
