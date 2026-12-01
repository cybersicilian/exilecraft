package net.saksolm.monsterexpansion.entity.custom;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.entity.ModEntities;

public class LeivekilthPartEntity extends LargeMonsterPartEntity<LeivekilthEntity> {
   public LeivekilthPartEntity(EntityType<? extends LivingEntity> pEntityType, Level pLevel) {
      super(pEntityType, pLevel);
   }

   public LeivekilthPartEntity(LeivekilthEntity parent, float width, float height) {
      super((EntityType<? extends LivingEntity>)ModEntities.LEIVEKILTH_PART.get(), parent, width, height);
   }

   public LeivekilthPartEntity(LeivekilthEntity parent, float width, float height, boolean pushes) {
      super((EntityType<? extends LivingEntity>)ModEntities.LEIVEKILTH_PART.get(), parent, width, height, pushes);
   }
}
