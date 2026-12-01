package net.saksolm.monsterexpansion.effect;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.StunFlagPacket;
import net.saksolm.monsterexpansion.particles.ModParticles;

public class StunnedEffect extends MobEffect {
   private static final String SPEED_MODIFIER_UUID = "7107DE5E-7CE8-4030-940E-514C1F160890";

   public StunnedEffect(MobEffectCategory category, int color) {
      super(category, color);
      this.addAttributeModifier(Attributes.MOVEMENT_SPEED, ResourceLocation.fromNamespaceAndPath("monsterexpansion", "effect.stunned.movement_speed"), -1.0, Operation.ADD_MULTIPLIED_TOTAL);
   }

   public boolean applyEffectTick(LivingEntity entity, int amplifier) {
      if (!entity.level().isClientSide()) {
         if (entity.isUsingItem()) {
            entity.stopUsingItem();
         }

         entity.setSprinting(false);
         boolean hasSpawnedParticles = entity.getPersistentData().getBoolean("StunParticlesActive");
         MobEffectInstance instance = entity.getEffect(ModEffects.STUNNED);
         int duration = instance != null ? instance.getDuration() : 0;
         if (!hasSpawnedParticles && duration > 0) {
            this.spawnDizzyParticles(entity, duration);
            ModNetwork.sendToClientsTracking(new StunFlagPacket(entity.getId(), true), entity);
            if (entity instanceof ServerPlayer player) {
               ModNetwork.sendToPlayer(new StunFlagPacket(entity.getId(), true), player);
            }

            entity.getPersistentData().putBoolean("StunParticlesActive", true);
         }

         if (duration <= 1) {
            entity.getPersistentData().putBoolean("StunParticlesActive", false);
         }
      }

      return true;
   }

   private void spawnDizzyParticles(LivingEntity entity, int duration) {
      for (int i = 0; i < 3; i++) {
         double angleOffset = (double)i * (Math.PI * 2.0 / 3.0);
         Vec3 encodedData = new Vec3((double)entity.getId(), angleOffset, (double)duration);
         GenericParticlePacket packet = new GenericParticlePacket((ParticleOptions)ModParticles.STUN_STAR.get(), entity.position(), encodedData, false);
         ModNetwork.sendToClientsTracking(packet, entity);
         if (entity instanceof ServerPlayer player) {
            ModNetwork.sendToPlayer(packet, player);
         }
      }
   }

   public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
      return true;
   }
}
