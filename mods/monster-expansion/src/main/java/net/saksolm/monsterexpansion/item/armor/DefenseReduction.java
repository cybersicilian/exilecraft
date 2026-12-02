package net.saksolm.monsterexpansion.item.armor;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.ItemStack;

public final class DefenseReduction {
   private DefenseReduction() {
   }

   public static float apply(LivingEntity entity, float amount) {
      double totalDefense = 0.0;

      for (ItemStack stack : entity.getArmorSlots()) {
         if (stack.getItem() instanceof MonsterArmorItem armor) {
            totalDefense += (double)armor.getDefenseValue();
         }
      }

      AttributeInstance defenseAttribute = entity.getAttribute(ModAttributes.DEFENSE);
      if (defenseAttribute != null) {
         totalDefense += defenseAttribute.getValue();
      }

      if (totalDefense <= 0.0) {
         return amount;
      } else {
         double ratio = 30.0 / (30.0 + totalDefense);
         float reduction = (float)(1.0 - ratio * ratio);
         return amount * (1.0F - reduction);
      }
   }
}
