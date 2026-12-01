package net.saksolm.monsterexpansion.effect;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;

public class FrostveinEffect extends MobEffect {
   private static final ResourceLocation MOVEMENT_SPEED_MODIFIER_UUID = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "effect.frostvein.movement_speed");
   private static final ResourceLocation ATTACK_SPEED_MODIFIER_UUID = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "effect.frostvein.attack_speed");

   public FrostveinEffect(MobEffectCategory pCategory, int pColor) {
      super(pCategory, pColor);
   }

   public void addAttributeModifiers(AttributeMap pAttributeMap, int pAmplifier) {
      int effectiveAmplifier = Math.min(pAmplifier, 3);
      double slowAmount = -0.1 - (double)effectiveAmplifier * 0.2;
      AttributeInstance moveInstance = pAttributeMap.getInstance(Attributes.MOVEMENT_SPEED);
      if (moveInstance != null) {
         moveInstance.addOrReplacePermanentModifier(new AttributeModifier(MOVEMENT_SPEED_MODIFIER_UUID, slowAmount, Operation.ADD_MULTIPLIED_TOTAL));
      }

      AttributeInstance attackInstance = pAttributeMap.getInstance(Attributes.ATTACK_SPEED);
      if (attackInstance != null) {
         attackInstance.addOrReplacePermanentModifier(new AttributeModifier(ATTACK_SPEED_MODIFIER_UUID, slowAmount, Operation.ADD_MULTIPLIED_TOTAL));
      }

      super.addAttributeModifiers(pAttributeMap, pAmplifier);
   }

   public void removeAttributeModifiers(AttributeMap pAttributeMap) {
      AttributeInstance moveInstance = pAttributeMap.getInstance(Attributes.MOVEMENT_SPEED);
      AttributeInstance attackInstance = pAttributeMap.getInstance(Attributes.ATTACK_SPEED);
      if (moveInstance != null) {
         moveInstance.removeModifier(MOVEMENT_SPEED_MODIFIER_UUID);
      }

      if (attackInstance != null) {
         attackInstance.removeModifier(ATTACK_SPEED_MODIFIER_UUID);
      }

      super.removeAttributeModifiers(pAttributeMap);
   }

   public boolean shouldApplyEffectTickThisTick(int pDuration, int pAmplifier) {
      return true;
   }

   public boolean applyEffectTick(LivingEntity pLivingEntity, int pAmplifier) {
      Vec3 velocity = pLivingEntity.getDeltaMovement();
      if (velocity.y > 0.1) {
         int effectiveAmplifier = Math.min(pAmplifier, 3);
         double reduction = 1.0 - (0.1 + (double)effectiveAmplifier * 0.05);
         pLivingEntity.setDeltaMovement(velocity.x, velocity.y * reduction, velocity.z);
      }

      if (pLivingEntity.level().isClientSide()) {
         RandomSource random = pLivingEntity.getRandom();
         ColorParticleOptions options = new ColorParticleOptions((ParticleType<ColorParticleOptions>)ModParticles.FROST_MOTE.get(), 1.0F, 1.0F, 1.0F, 0.1F, -1);

         for (int i = 0; i < 2; i++) {
            double x = pLivingEntity.getX() + (random.nextDouble() - 0.5) * (double)pLivingEntity.getBbWidth();
            double y = pLivingEntity.getY() + random.nextDouble() * (double)pLivingEntity.getBbHeight();
            double z = pLivingEntity.getZ() + (random.nextDouble() - 0.5) * (double)pLivingEntity.getBbWidth();
            pLivingEntity.level().addParticle(options, x, y, z, 0.0, 0.05, 0.0);
         }
      }

      return true;
   }
}
