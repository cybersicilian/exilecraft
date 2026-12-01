package net.saksolm.monsterexpansion.util;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.item.armor.MonsterArmorItem;

public final class DefenseArmorContext {
   private static final ThreadLocal<LivingEntity> CURRENT_DEFENDER = new ThreadLocal<>();

   private DefenseArmorContext() {
   }

   public static void set(LivingEntity entity) {
      CURRENT_DEFENDER.set(entity);
   }

   public static void clear() {
      CURRENT_DEFENDER.remove();
   }

   public static boolean currentDefenderUsesDefenseArmor() {
      LivingEntity entity = CURRENT_DEFENDER.get();
      if (entity == null) {
         return false;
      } else {
         for (ItemStack stack : entity.getArmorSlots()) {
            if (stack.getItem() instanceof MonsterArmorItem) {
               return true;
            }
         }

         return false;
      }
   }
}
