package net.saksolm.monsterexpansion.entity.ai;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.player.Player;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class HighestThreatTargetGoal extends Goal {
   private final AbstractLargeMonster<?, ?> largeMonster;
   private int checkTimer = 0;

   public HighestThreatTargetGoal(AbstractLargeMonster<?, ?> largeMonster) {
      this.largeMonster = largeMonster;
      this.setFlags(EnumSet.of(Flag.TARGET));
   }

   public boolean canUse() {
      if (this.checkTimer-- > 0) {
         return false;
      } else {
         this.checkTimer = 10;
         LivingEntity bestTarget = this.findHighestThreat();
         return bestTarget != null && bestTarget != this.largeMonster.getTarget();
      }
   }

   public void start() {
      this.largeMonster.setTarget(this.findHighestThreat());
   }

   private LivingEntity findHighestThreat() {
      if (!(this.largeMonster.level() instanceof ServerLevel serverLevel)) {
         return null;
      } else {
         Map var13 = this.largeMonster.getThreatMap();
         Map temporaryThreats = this.largeMonster.getTemporaryThreats();
         Set<UUID> allThreatSources = new HashSet<>(var13.keySet());
         allThreatSources.addAll(temporaryThreats.keySet());
         UUID highestThreatUUID = null;
         float maxThreat = -999.0F;

         for (UUID uuid : allThreatSources) {
            if (!this.largeMonster.isThreatExcluded(uuid)) {
               float totalThreat = this.largeMonster.getTotalThreat(uuid);
               if (totalThreat > maxThreat) {
                  Entity entity = serverLevel.getEntity(uuid);
                  if (entity instanceof LivingEntity) {
                     LivingEntity living = (LivingEntity)entity;
                     if (living.isAlive() && !living.isSpectator()) {
                        if (living instanceof Player) {
                           Player p = (Player)living;
                           if (p.isCreative()) {
                              continue;
                           }
                        }

                        if (living instanceof KobekoEntity) {
                           KobekoEntity kobeko = (KobekoEntity)living;
                           if (kobeko.isFainted() && kobeko.isTame()) {
                              continue;
                           }
                        }

                        if (!this.largeMonster.isTame() || this.largeMonster.getOwner() != living) {
                           maxThreat = totalThreat;
                           highestThreatUUID = uuid;
                        }
                     }
                  }
               }
            }
         }

         return highestThreatUUID != null ? (LivingEntity)serverLevel.getEntity(highestThreatUUID) : null;
      }
   }
}
