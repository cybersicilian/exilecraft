package net.saksolm.monsterexpansion.entity.ai.kobeko;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.item.ModItems;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;

public class KobekoStaggerGoal extends Goal {
   private KobekoEntity kobeko;
   private int tickCount = 0;
   private Vec3 direction;
   private boolean isExecuting = false;

   public KobekoStaggerGoal(KobekoEntity kobeko) {
      this.kobeko = kobeko;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.kobeko.getCurrentAbility() == KobekoEntity.Ability.STAGGER;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.canUse();
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.kobeko.getNavigation().stop();
      this.kobeko.setRotationManual(true);
      if (this.kobeko.getLastAttacker() != null) {
         this.direction = this.kobeko.position().subtract(this.kobeko.getLastAttacker().position()).normalize();
      } else {
         this.direction = Vec3.ZERO;
      }

      if (this.kobeko.getHelmetStack().getItem() == ModItems.LEIVEKILTH_KOBEKO_HELMET.get()
         && this.kobeko.getChestplateStack().getItem() == ModItems.LEIVEKILTH_KOBEKO_CHESTPLATE.get()) {
         int particleCount = 30;

         for (int i = 0; i < 30; i++) {
            double motionX = (this.kobeko.getRandom().nextDouble() - 0.5) * 0.3;
            double motionY = this.kobeko.getRandom().nextDouble() * 0.5;
            double motionZ = (this.kobeko.getRandom().nextDouble() - 0.5) * 0.3;
            ColorParticleOptions options = new ColorParticleOptions(
               (ParticleType<ColorParticleOptions>)ModParticles.ICE_SHARD.get(), 1.0F, 1.0F, 1.0F, 0.3F, -1
            );
            Vec3 velocity = new Vec3(motionX, motionY, motionZ);
            ModNetwork.sendToClientsTracking(
               new GenericParticlePacket(options, this.kobeko.position().add(new Vec3(0.0, 0.5, 0.0)), velocity, true), this.kobeko
            );
         }

         this.kobeko
            .level()
            .playSound(null, this.kobeko.getX(), this.kobeko.getY(), this.kobeko.getZ(), SoundEvents.GLASS_BREAK, this.kobeko.getSoundSource(), 1.0F, 1.0F);
         Vec3 center = this.kobeko.position();
         AABB damageArea = new AABB(center.subtract(2.0, 0.0, 2.0), center.add(2.0, 2.5, 2.0));
         List<LivingEntity> targets = this.kobeko.level().getEntitiesOfClass(LivingEntity.class, damageArea);
         DamageSource damageSource = this.kobeko.damageSources().mobAttack(this.kobeko);

         for (LivingEntity target : targets) {
            if (target != this.kobeko && target != this.kobeko.getOwner()) {
               target.hurt(damageSource, 30.0F);
            }
         }
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.kobeko.getNavigation().stop();
      this.kobeko.setRotationManual(false);
      if (this.kobeko.getCurrentAbility() == KobekoEntity.Ability.STAGGER) {
         this.kobeko.setCurrentAbility(KobekoEntity.Ability.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 1) {
         this.kobeko.setTargetRotation(this.kobeko.getYawFromDirection(this.direction) + 180.0F, 0.0F, 5, KobekoEntity.TurnDirection.SHORTEST, true);
      }

      if (this.tickCount < 7) {
         this.kobeko.setDeltaMovement(this.direction.scale(1.0));
      }

      if (this.tickCount > 15) {
         this.isExecuting = false;
      }
   }
}
