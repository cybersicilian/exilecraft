package net.saksolm.monsterexpansion.entity.ai.arborix;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixLookAtGoal extends Goal {
   private final ArborixEntity arborix;
   private Entity target;
   private int lookTime;
   private final float range = 10.0F;
   private final float probability;
   private int cooldownTicks = 0;
   private static final int COOLDOWN_MIN = 20;
   private static final int COOLDOWN_VARIANCE = 40;

   public ArborixLookAtGoal(ArborixEntity arborix) {
      this.arborix = arborix;
      this.probability = 0.02F;
      this.setFlags(EnumSet.of(Flag.LOOK));
   }

   public boolean canUse() {
      if (this.cooldownTicks > 0) {
         this.cooldownTicks--;
         return false;
      } else if (this.arborix.getRandom().nextFloat() >= this.probability) {
         return false;
      } else if (this.arborix.getMountState() != 0 || this.arborix.getAerialState() != 0) {
         return false;
      } else if (this.arborix.isEmotePlaying()) {
         return false;
      } else if (this.arborix.isAutoPilotActive() && this.arborix.getAutoPilotMode() == 3) {
         return false;
      } else {
         this.target = this.findBestTarget();
         return this.target != null;
      }
   }

   public boolean canContinueToUse() {
      if (!this.target.isAlive()) {
         return false;
      } else if (this.arborix.distanceToSqr(this.target) > 100.0) {
         return false;
      } else {
         return this.arborix.isAutoPilotActive() && this.arborix.getAutoPilotMode() == 3 ? false : this.lookTime > 0;
      }
   }

   public void start() {
      this.lookTime = 40 + this.arborix.getRandom().nextInt(40);
      this.cooldownTicks = 20 + this.arborix.getRandom().nextInt(40);
      this.arborix.setLookAt(this.target);
   }

   public void stop() {
      this.target = null;
      this.arborix.stopLooking();
   }

   public void tick() {
      if (this.target != null && this.target.getVehicle() != this.arborix) {
         this.arborix.setLookAt(this.target);
      }

      this.lookTime--;
   }

   private Entity findBestTarget() {
      AABB searchBox = this.arborix.getBoundingBox().inflate(10.0);
      ServerPlayer owner = (ServerPlayer)this.arborix.getOwner();
      if (owner != null && owner.getVehicle() != this.arborix && this.isValidTarget(owner)) {
         return owner;
      } else {
         List<Player> players = this.arborix.level().getEntitiesOfClass(Player.class, searchBox, this::isValidTarget);
         if (!players.isEmpty() && ((Player)this.getClosest(players)).getVehicle() != this.arborix) {
            return this.getClosest(players);
         } else {
            List<Mob> mobs = this.arborix.level().getEntitiesOfClass(Mob.class, searchBox, e -> e != this.arborix && this.isValidTarget(e));
            if (!mobs.isEmpty()) {
               return this.getClosest(mobs);
            } else {
               List<ItemEntity> items = this.arborix.level().getEntitiesOfClass(ItemEntity.class, searchBox, this::isValidTarget);
               return !items.isEmpty() ? this.getClosest(items) : null;
            }
         }
      }
   }

   private boolean isValidTarget(Entity e) {
      return e.isAlive() && this.arborix.distanceTo(e) <= 10.0F && this.arborix.getSensing().hasLineOfSight(e);
   }

   private <T extends Entity> T getClosest(List<T> entities) {
      return entities.stream().min(Comparator.comparingDouble(this.arborix::distanceToSqr)).orElse(null);
   }
}
