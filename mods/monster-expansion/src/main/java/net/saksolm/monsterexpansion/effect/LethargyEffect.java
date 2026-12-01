package net.saksolm.monsterexpansion.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;

public class LethargyEffect extends MobEffect {
   public LethargyEffect(MobEffectCategory effectCategoryIn, int colorCode) {
      super(MobEffectCategory.HARMFUL, 16766720);
      this.addAttributeModifier(Attributes.MOVEMENT_SPEED, "7107DE5E-7CE8-4030-940E-514C1F160890", -0.25, Operation.ADD_MULTIPLIED_TOTAL);
      this.addAttributeModifier(Attributes.ATTACK_SPEED, "FA233E1C-4180-4865-B01B-BCCE9785ACA3", -0.1, Operation.ADD_MULTIPLIED_TOTAL);
   }
}
