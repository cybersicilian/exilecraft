package net.saksolm.monsterexpansion.entity.custom;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * A part of one of this mod's large monsters. The hitbox itself is {@link MonsterPartEntity} (lifted out for the pack
 * so other mods' mobs can own parts); this keeps upstream's type, whose parent is always an
 * {@link AbstractLargeMonster}, so its callers read the monster's own state through {@code part.parent}.
 */
public abstract class LargeMonsterPartEntity<T extends AbstractLargeMonster> extends MonsterPartEntity<T> {
   public LargeMonsterPartEntity(EntityType<? extends LivingEntity> type, Level level) {
      super(type, level);
   }

   public LargeMonsterPartEntity(EntityType<? extends LivingEntity> type, T parent, float width, float height) {
      super(type, parent, width, height, true);
   }

   public LargeMonsterPartEntity(EntityType<? extends LivingEntity> type, T parent, float width, float height, boolean pushes) {
      super(type, parent, width, height, pushes);
   }
}
