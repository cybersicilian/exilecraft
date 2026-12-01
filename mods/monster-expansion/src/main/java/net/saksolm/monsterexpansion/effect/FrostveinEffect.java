package net.saksolm.monsterexpansion.effect;

import java.util.UUID;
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
   private static final UUID MOVEMENT_SPEED_MODIFIER_UUID = UUID.fromString("8f2b4e8d-8a5e-4b0f-8b1a-3e8e1d7a3d0f");
   private static final UUID ATTACK_SPEED_MODIFIER_UUID = UUID.fromString("c4a3b2e7-8b0c-4e1a-9f2b-8a1d7c3b2e7d");

   public FrostveinEffect(MobEffectCategory pCategory, int pColor) {
      super(pCategory, pColor);
   }

   public void addAttributeModifiers(LivingEntity pLivingEntity, AttributeMap pAttributeMap, int pAmplifier) {
      int effectiveAmplifier = Math.min(pAmplifier, 3);
      double slowAmount = -0.1 - (double)effectiveAmplifier * 0.2;
      AttributeInstance moveInstance = pAttributeMap.getInstance(Attributes.MOVEMENT_SPEED);
      if (moveInstance != null) {
         moveInstance.addPermanentModifier(new AttributeModifier(MOVEMENT_SPEED_MODIFIER_UUID, "Frostvein movement slow", slowAmount, Operation.ADD_MULTIPLIED_TOTAL));
      }

      AttributeInstance attackInstance = pAttributeMap.getInstance(Attributes.ATTACK_SPEED);
      if (attackInstance != null) {
         attackInstance.addPermanentModifier(new AttributeModifier(ATTACK_SPEED_MODIFIER_UUID, "Frostvein attack slow", slowAmount, Operation.ADD_MULTIPLIED_TOTAL));
      }

      super.addAttributeModifiers(pLivingEntity, pAttributeMap, pAmplifier);
   }

   public void removeAttributeModifiers(LivingEntity pLivingEntity, AttributeMap pAttributeMap, int pAmplifier) {
      AttributeInstance moveInstance = pAttributeMap.getInstance(Attributes.MOVEMENT_SPEED);
      AttributeInstance attackInstance = pAttributeMap.getInstance(Attributes.ATTACK_SPEED);
      if (moveInstance != null) {
         moveInstance.removeModifier(MOVEMENT_SPEED_MODIFIER_UUID);
      }

      if (attackInstance != null) {
         attackInstance.removeModifier(ATTACK_SPEED_MODIFIER_UUID);
      }

      super.removeAttributeModifiers(pLivingEntity, pAttributeMap, pAmplifier);
   }

   public boolean isDurationEffectTick(int pDuration, int pAmplifier) {
      return true;
   }

   public void applyEffectTick(LivingEntity pLivingEntity, int pAmplifier) {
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
   }
}
