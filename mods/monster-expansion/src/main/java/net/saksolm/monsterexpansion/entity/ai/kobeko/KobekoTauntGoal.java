package net.saksolm.monsterexpansion.entity.ai.kobeko;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import net.saksolm.monsterexpansion.item.ModItems;

public class KobekoTauntGoal extends Goal {
   private KobekoEntity kobeko;
   private int tickCount = 0;
   private KobekoTauntGoal.Phase currentPhase;
   private Vec3 retreatVector = Vec3.ZERO;
   private Vec3 pos;
   private boolean isExecuting = false;

   public KobekoTauntGoal(KobekoEntity kobeko) {
      this.kobeko = kobeko;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.kobeko.getTarget() != null && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.TAUNT;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.kobeko.getCurrentAbility() == KobekoEntity.Ability.TAUNT;
   }

   public void start() {
      this.kobeko.tookDamageThisTick = false;
      this.tickCount = 0;
      this.isExecuting = true;
      this.kobeko.getNavigation().stop();
      this.currentPhase = KobekoTauntGoal.Phase.HOLD;
      this.kobeko.setTauntState(KobekoEntity.TauntState.HOLD.ordinal());
      if (this.kobeko.getTarget() != null) {
         this.pos = this.kobeko.getTarget().position();
      } else {
         this.pos = this.kobeko.position();
      }

      this.kobeko.setRotationManual(true);
      ItemStack shield = ((Item)ModItems.TAUNT_SHIELD.get()).getDefaultInstance();
      this.kobeko.setHeldItemStack(shield);
      LivingEntity target = this.kobeko.getTarget();
      if (target != null) {
         if (target instanceof AbstractLargeMonster monster) {
            monster.applyTemporaryThreat(this.kobeko.getUUID(), 200.0F, 200);
         } else if (target instanceof LargeMonsterPartEntity<?> part) {
            part.parent.applyTemporaryThreat(this.kobeko.getUUID(), 200.0F, 200);
         } else if (target instanceof Warden warden) {
            warden.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, this.kobeko);
         } else if (target instanceof Mob mob) {
            mob.hurt(this.kobeko.damageSources().mobAttack(this.kobeko), 0.1F);
            mob.setTarget(this.kobeko);
         }
      }
   }

   public void stop() {
      this.isExecuting = false;
      this.kobeko.getNavigation().stop();
      if (this.kobeko.getCurrentAbility() == KobekoEntity.Ability.TAUNT) {
         this.kobeko.setCurrentAbility(KobekoEntity.Ability.NONE);
      }

      this.kobeko.setTauntState(KobekoEntity.TauntState.NONE.ordinal());
      this.kobeko.setRotationManual(false);
      this.kobeko.setHoldingWeapon(true);
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case HOLD:
            if (this.tickCount == 1) {
               this.kobeko
                  .setTargetRotation(
                     this.kobeko.getYawFromDirection(this.kobeko.position().subtract(this.pos).normalize()) + 180.0F,
                     0.0F,
                     5,
                     KobekoEntity.TurnDirection.SHORTEST,
                     true
                  );
            }

            if (this.tickCount > 55) {
               this.isExecuting = false;
            }

            if (this.kobeko.tookDamageThisTick) {
               this.currentPhase = KobekoTauntGoal.Phase.HIT;
               this.kobeko.setTauntState(KobekoEntity.TauntState.HIT.ordinal());
               this.kobeko.tookDamageThisTick = false;
               this.tickCount = 0;
            }
            break;
         case HIT:
            if (this.tickCount == 1) {
               this.retreatVector = this.kobeko.position().subtract(this.pos).normalize().scale(0.5);
            }

            if (this.tickCount < 7) {
               this.kobeko.setDeltaMovement(this.retreatVector.x, 0.0, this.retreatVector.z);
            }

            if (this.tickCount > 7) {
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      HOLD,
      HIT;
   }
}
