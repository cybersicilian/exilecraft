package net.saksolm.monsterexpansion.entity.ai.control;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.control.MoveControl.Operation;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;

public class BigMobFlyController extends MoveControl {
   private final AbstractLargeMonster<?, ?> monster;

   public BigMobFlyController(Mob pMob) {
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
         if (distSqr < 2.5E-7) {
            this.mob.setYya(0.0F);
            this.mob.setZza(0.0F);
            return;
         }

         float targetYaw = (float)(Mth.atan2(dz, dx) * 180.0F / (float)Math.PI) - 90.0F;
         if (!this.monster.isRotationManual()) {
            float maxTurn = this.monster.getMaxTurnRate();
            this.mob.setYRot(this.rotlerp(this.mob.getYRot(), targetYaw, maxTurn));
            this.mob.yBodyRot = this.mob.getYRot();
         }

         float angleDifference = Mth.wrapDegrees(this.mob.getYRot() - targetYaw);
         float absDiff = Math.abs(angleDifference);
         float speedFactor = 1.0F;
         if (absDiff > 75.0F) {
            speedFactor = 0.1F;
         } else if (absDiff > 15.0F) {
            speedFactor = 1.0F - (absDiff - 15.0F) / 60.0F;
         }

         double distance = Math.sqrt(distSqr);
         double verticalSpeed = dy / distance;
         double baseSpeed = this.speedModifier * this.mob.getAttributeValue(Attributes.FLYING_SPEED);
         double finalSpeed = baseSpeed * (double)speedFactor;
         Vec3 currentVelocity = this.mob.getDeltaMovement();
         Vec3 targetVelocity = new Vec3(dx / distance * finalSpeed, dy / distance * finalSpeed, dz / distance * finalSpeed);
         this.mob.setDeltaMovement(currentVelocity.add(targetVelocity.subtract(currentVelocity).scale(0.2)));
      } else {
         this.mob.setYya(0.0F);
         this.mob.setZza(0.0F);
         this.mob.setDeltaMovement(this.mob.getDeltaMovement().scale(0.8));
      }
   }
}
