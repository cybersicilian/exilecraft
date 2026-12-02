package net.saksolm.monsterexpansion.entity.ai.ignathos;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;

public class IgnathosLookAtGoal extends Goal {
   private final IgnathosEntity ignathos;
   private Player target;
   private int lookTime;
   private final float range = 16.0F;
   private final float probability = 0.02F;
   private int cooldownTicks = 0;
   private static final int COOLDOWN_MIN = 20;
   private static final int COOLDOWN_VARIANCE = 40;

   public IgnathosLookAtGoal(IgnathosEntity ignathos) {
      this.ignathos = ignathos;
      this.setFlags(EnumSet.of(Flag.LOOK));
   }

   public boolean canUse() {
      if (this.cooldownTicks > 0) {
         this.cooldownTicks--;
         return false;
      } else if (this.ignathos.getTarget() != null) {
         return false;
      } else if (this.ignathos.getRandom().nextFloat() >= 0.02F) {
         return false;
      } else {
         this.target = this.findClosestPlayer();
         return this.target != null;
      }
   }

   public boolean canContinueToUse() {
      if (this.ignathos.getTarget() != null) {
         return false;
      } else if (!this.target.isAlive()) {
         return false;
      } else {
         return this.ignathos.distanceToSqr(this.target) > 256.0 ? false : this.lookTime > 0;
      }
   }

   public void start() {
      this.lookTime = 40 + this.ignathos.getRandom().nextInt(40);
      this.cooldownTicks = 20 + this.ignathos.getRandom().nextInt(40);
      this.ignathos.setLookAt(this.target);
   }

   public void stop() {
      this.target = null;
      this.ignathos.stopLooking();
   }

   public void tick() {
      if (this.target != null) {
         this.ignathos.setLookAt(this.target);
      }

      this.lookTime--;
   }

   private Player findClosestPlayer() {
      AABB searchBox = this.ignathos.getBoundingBox().inflate(16.0);
      List<Player> players = this.ignathos.level().getEntitiesOfClass(Player.class, searchBox, this::isValidTarget);
      return players.isEmpty() ? null : players.stream().min(Comparator.comparingDouble(this.ignathos::distanceToSqr)).orElse(null);
   }

   private boolean isValidTarget(Player p) {
      return p.isAlive() && this.ignathos.distanceTo(p) <= 16.0F && this.ignathos.getSensing().hasLineOfSight(p);
   }
}
