package net.saksolm.monsterexpansion.entity.ai.rakoth;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class RakothRollGoal extends Goal {
   private RakothEntity rakoth;
   private int tickCount = 0;
   private boolean isExecuting = false;
   private RakothRollGoal.Phase currentPhase;

   public RakothRollGoal(RakothEntity rakoth) {
      this.rakoth = rakoth;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.rakoth.getTarget() != null && this.rakoth.getCurrentAbility() == RakothEntity.Ability.ROLL;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.rakoth.getCurrentAbility() == RakothEntity.Ability.ROLL;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.rakoth.getNavigation().stop();
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      this.rakoth.setRotationManual(true);
      this.rakoth.setRollState(RakothEntity.RollState.START.ordinal());
      this.currentPhase = RakothRollGoal.Phase.START;
   }

   public void stop() {
      this.isExecuting = false;
      this.rakoth.setDeltaMovement(Vec3.ZERO);
      if (this.rakoth.getCurrentAbility() == RakothEntity.Ability.ROLL) {
         this.rakoth.setCurrentAbility(RakothEntity.Ability.NONE);
      }

      this.rakoth.setRotationManual(false);
      this.rakoth.setRollState(RakothEntity.RollState.NONE.ordinal());
      this.currentPhase = null;
   }

   public void tick() {
      this.tickCount++;
      switch (this.currentPhase) {
         case START:
            if (this.tickCount >= 10 && (this.tickCount + 5) % 10 == 0 && this.tickCount < 32) {
               this.rakoth
                  .level()
                  .playSound(
                     null,
                     this.rakoth.getX(),
                     this.rakoth.getY(),
                     this.rakoth.getZ(),
                     (SoundEvent)ModSounds.RAKOTH_GALLOP.get(),
                     this.rakoth.getSoundSource(),
                     1.0F,
                     1.0F
                  );
            }

            if (this.tickCount > 9) {
               Vec3 direction = this.rakoth.getLookAngle().normalize().scale(1.0);
               this.rakoth.setScaledHorizontalDeltaMovement(direction);
            }

            if (this.tickCount == 32) {
               this.rakoth.startTrackingEntity(this.rakoth.getTarget(), 170, 2.5F);
            }

            if (this.tickCount >= 30 && this.tickCount % 10 == 0 && this.tickCount < 45) {
               this.rakoth
                  .level()
                  .playSound(
                     null,
                     this.rakoth.getX(),
                     this.rakoth.getY(),
                     this.rakoth.getZ(),
                     (SoundEvent)ModSounds.RAKOTH_ROLL.get(),
                     this.rakoth.getSoundSource(),
                     2.0F,
                     1.0F
                  );
            }

            if (this.tickCount > 32) {
               this.rakoth.spawnGroundEffects(Vec3.ZERO, 5.0F, 5, 2, 1);
               AttackDefinition attackDefinitionx = new AttackDefinition.Builder()
                  .damage(3.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 1.0)
                  .breakShield(200)
                  .build();
               this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 0.0), 6.0, 20.0, 10.0, attackDefinitionx);
            }

            if (this.tickCount > 39) {
               this.rakoth.setRollState(RakothEntity.RollState.ROLL.ordinal());
               this.currentPhase = RakothRollGoal.Phase.ROLL;
               this.tickCount = 0;
            }
            break;
         case ROLL:
            AttackDefinition attackDefinition = new AttackDefinition.Builder()
               .damage(3.0F)
               .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 1.0)
               .breakShield(200)
               .stun(55)
               .build();
            this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 0.0), 6.0, 20.0, 10.0, attackDefinition);
            if (this.tickCount % 8 == 0) {
               this.rakoth
                  .level()
                  .playSound(
                     null,
                     this.rakoth.getX(),
                     this.rakoth.getY(),
                     this.rakoth.getZ(),
                     (SoundEvent)ModSounds.RAKOTH_ROLL.get(),
                     this.rakoth.getSoundSource(),
                     2.0F,
                     1.0F
                  );
            }

            if (this.tickCount == 1) {
               this.rakoth.startTrackingEntity(this.rakoth.getTarget(), 170, 4.0F);
            }

            this.rakoth.spawnGroundEffects(Vec3.ZERO, 5.0F, 5, 2, 1);
            Vec3 look = this.rakoth.getLookAngle().normalize();
            AABB currentBox = this.rakoth.getBoundingBox();
            AABB detectionBox = currentBox.move(look.scale(1.0));
            detectionBox = detectionBox.deflate(0.1, 0.0, 0.1);
            detectionBox = detectionBox.setMinY(this.rakoth.getY() + 1.2);
            boolean isWallAhead = !this.rakoth.level().noCollision(this.rakoth, detectionBox);
            if (this.rakoth.horizontalCollision) {
               isWallAhead = true;
            }

            if (isWallAhead) {
               this.rakoth.setDeltaMovement(look.x * 0.2, 0.8, look.z * 0.2);
               AABB headBox = this.rakoth.getBoundingBox();
               AABB boxAbove = new AABB(headBox.minX, headBox.maxY, headBox.minZ, headBox.maxX, headBox.maxY + 2.0, headBox.maxZ);
               boxAbove = boxAbove.deflate(0.1, 0.0, 0.1);
               BlockPos.betweenClosedStream(boxAbove)
                  .forEach(
                     pos -> {
                        BlockState state = this.rakoth.level().getBlockState(pos);
                        if (!state.isAir()
                           && state.getDestroySpeed(this.rakoth.level(), pos) >= 0.0F
                           && ForgeEventFactory.getMobGriefingEvent(this.rakoth.level(), this.rakoth)) {
                           this.rakoth.level().destroyBlock(pos, true, this.rakoth);
                        }
                     }
                  );
            } else {
               double speed = 1.5;
               this.rakoth.setScaledHorizontalDeltaMovement(look.x * speed, look.z * speed);
            }

            if (this.tickCount > 89) {
               this.rakoth.setRollState(RakothEntity.RollState.END.ordinal());
               this.currentPhase = RakothRollGoal.Phase.END;
               this.tickCount = 0;
            }
            break;
         case END:
            if (this.tickCount == 7) {
               this.rakoth
                  .level()
                  .playSound(
                     null,
                     this.rakoth.getX(),
                     this.rakoth.getY(),
                     this.rakoth.getZ(),
                     (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
                     this.rakoth.getSoundSource(),
                     2.0F,
                     1.0F
                  );
               AttackDefinition attackDefinition = new AttackDefinition.Builder()
                  .damage(3.0F)
                  .knockback(AbstractLargeMonster.KnockbackType.UPWARD, 1.0)
                  .ignoreShield()
                  .stun(55)
                  .build();
               this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 2.0), 2.0F, 240);
               this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 6.0), 2.0F, 240);
               this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 10.0), 2.0F, 240);
               this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 2.0), 2.0F, 5, 2, 2);
               this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 6.0), 2.0F, 5, 2, 2);
               this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 10.0), 2.0F, 5, 2, 2);
               this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 2.0), 6.0, 10.0, 6.0, attackDefinition);
               this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 6.0), 6.0, 10.0, 6.0, attackDefinition);
               this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 10.0), 6.0, 10.0, 6.0, attackDefinition);
               if (!this.rakoth.isTailCut()) {
                  this.rakoth.spawnSmashedGroundEffect(new Vec3(0.0, 0.0, 14.0), 2.0F, 240);
                  this.rakoth.spawnGroundEffects(new Vec3(0.0, 0.0, 14.0), 2.0F, 5, 2, 2);
                  this.rakoth.dealDamageInOrientedBox(this.rakoth.position(), new Vec3(0.0, 0.0, 14.0), 6.0, 10.0, 6.0, attackDefinition);
               }
            }

            if (this.tickCount <= 6) {
               this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
            }

            if (this.tickCount >= 20 && this.tickCount <= 26) {
               this.rakoth.setScaledHorizontalDeltaMovement(this.rakoth.getLookAngle().normalize().scale(0.5));
            }

            if (this.tickCount > 34) {
               this.isExecuting = false;
            }
      }
   }

   private static enum Phase {
      START,
      ROLL,
      END;
   }
}
