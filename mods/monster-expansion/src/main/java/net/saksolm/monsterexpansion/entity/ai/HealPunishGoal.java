package net.saksolm.monsterexpansion.entity.ai;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;

public class HealPunishGoal extends Goal {
   private final AbstractLargeMonster<?, ?> largeMonster;
   private Player healingPlayer;
   private int checkTimer;

   public HealPunishGoal(AbstractLargeMonster<?, ?> largeMonster) {
      this.largeMonster = largeMonster;
      this.setFlags(EnumSet.of(Flag.TARGET));
   }

   public boolean canUse() {
      if (this.checkTimer-- > 0) {
         return false;
      } else {
         this.checkTimer = 10;
         this.healingPlayer = this.findHealingPlayer();
         return this.healingPlayer != null;
      }
   }

   private Player findHealingPlayer() {
      List<Player> nearbyPlayers = this.largeMonster.level().getEntitiesOfClass(Player.class, this.largeMonster.getBoundingBox().inflate(64.0));
      Map<UUID, Float> threatMap = this.largeMonster.getThreatMap();

      for (Player player : nearbyPlayers) {
         if (threatMap.containsKey(player.getUUID()) && !this.largeMonster.isThreatExcluded(player.getUUID()) && player.isUsingItem()) {
            UseAnim useAnim = player.getUseItem().getUseAnimation();
            if ((useAnim == UseAnim.DRINK || useAnim == UseAnim.EAT) && player != this.largeMonster.getTarget()) {
               return player;
            }
         }
      }

      return null;
   }

   public void start() {
      this.largeMonster.setTarget(this.healingPlayer);
      super.start();
   }

   public boolean isInterruptable() {
      return false;
   }
}
