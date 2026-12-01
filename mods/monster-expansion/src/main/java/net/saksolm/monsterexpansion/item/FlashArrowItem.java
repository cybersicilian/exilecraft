package net.saksolm.monsterexpansion.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.entity.custom.projectile.FlashArrowEntity;

public class FlashArrowItem extends ArrowItem {
   public FlashArrowItem(Properties properties) {
      super(properties);
   }

   public AbstractArrow createArrow(Level pLevel, ItemStack pStack, LivingEntity pShooter) {
      return new FlashArrowEntity(pLevel, pShooter);
   }
}
