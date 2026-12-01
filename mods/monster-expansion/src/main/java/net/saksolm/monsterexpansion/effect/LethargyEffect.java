package net.saksolm.monsterexpansion.effect;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;

public class LethargyEffect extends MobEffect {
   public LethargyEffect(MobEffectCategory effectCategoryIn, int colorCode) {
      super(MobEffectCategory.HARMFUL, 16766720);
      this.addAttributeModifier(Attributes.MOVEMENT_SPEED, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "effect.lethargy.movement_speed"), -0.25, Operation.ADD_MULTIPLIED_TOTAL);
      this.addAttributeModifier(Attributes.ATTACK_SPEED, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "effect.lethargy.attack_speed"), -0.1, Operation.ADD_MULTIPLIED_TOTAL);
   }
}
