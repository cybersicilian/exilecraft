package net.saksolm.monsterexpansion.entity.ai.control;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.control.MoveControl.Operation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;

public class BigMobMoveControl extends MoveControl {
   private final AbstractLargeMonster<?, ?> monster;

   public BigMobMoveControl(Mob pMob) {
      super(pMob);
      this.monster = (AbstractLargeMonster<?, ?>)pMob;
   }

   public void tick() {
      if (this.operation == Operation.MOVE_TO) {
         this.operation = Operation.WAIT;
         double dx = this.wantedX - this.mob.getX();
         double dy = this.wantedY - this.mob.getY();
         double dz = this.wantedZ - this.mob.getZ();
         double distSqr = dx * dx + dy * dy + dz * dz;
         if (distSqr < 2.5000003E-7F) {
            this.mob.setZza(0.0F);
            return;
         }

         float targetYaw = (float)(Mth.atan2(dz, dx) * 180.0F / (float)Math.PI) - 90.0F;
         if (this.mob.getNavigation() instanceof BigMobPathNavigate bigMobNav) {
            Vec3 steeringPoint = bigMobNav.getSteeringPoint();
            if (steeringPoint != null) {
               double nodeDx = steeringPoint.x - this.mob.getX();
               double nodeDz = steeringPoint.z - this.mob.getZ();
               if (nodeDx * nodeDx + nodeDz * nodeDz > 0.01) {
                  targetYaw = (float)(Mth.atan2(nodeDz, nodeDx) * 180.0F / (float)Math.PI) - 90.0F;
               }
            }
         }

         if (this.monster.checkAndStartNavPivot(targetYaw)) {
            this.mob.setZza(0.0F);
            this.mob.setXxa(0.0F);
            this.mob.setSpeed(0.0F);
            return;
         }

         if (!this.monster.isRotationManual()) {
            float maxTurn = this.monster.getMaxTurnRate();
            this.mob.setYRot(this.rotlerp(this.mob.getYRot(), targetYaw, maxTurn));
            this.mob.yBodyRot = this.mob.getYRot();
            this.mob.yHeadRot = this.mob.getYRot();
         }

         float angleDifference = Mth.wrapDegrees(this.mob.getYRot() - targetYaw);
         float absDiff = Math.abs(angleDifference);
         float speedFactor = 1.0F;
         if (absDiff > 75.0F) {
            speedFactor = 0.1F;
         } else if (absDiff > 15.0F) {
            speedFactor = 1.0F - (absDiff - 15.0F) / 60.0F;
         }

         float movementSpeed = (float)(this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED)) * speedFactor;
         this.mob.setSpeed(movementSpeed);
         this.mob.setZza(movementSpeed);
         BlockPos blockpos = this.mob.blockPosition();
         BlockState blockstate = this.mob.level().getBlockState(blockpos);
         VoxelShape voxelshape = blockstate.getCollisionShape(this.mob.level(), blockpos);
         if (dy > (double)this.mob.getStepHeight() && dx * dx + dz * dz < (double)Math.max(1.0F, this.mob.getBbWidth())
            || !voxelshape.isEmpty()
               && this.mob.getY() < voxelshape.max(Axis.Y) + (double)blockpos.getY()
               && !blockstate.is(BlockTags.DOORS)
               && !blockstate.is(BlockTags.FENCES)) {
            this.mob.getJumpControl().jump();
            this.operation = Operation.JUMPING;
         }
      } else if (this.operation == Operation.JUMPING) {
         this.mob.setSpeed((float)(this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
         if (this.mob.onGround()) {
            this.operation = Operation.WAIT;
         }
      } else {
         this.mob.setZza(0.0F);
      }
   }
}
