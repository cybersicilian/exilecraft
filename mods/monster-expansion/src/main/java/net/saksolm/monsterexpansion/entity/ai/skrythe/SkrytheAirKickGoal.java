package net.saksolm.monsterexpansion.entity.ai.skrythe;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.AttackDefinition;

public class SkrytheAirKickGoal extends Goal {
   private SkrytheEntity skrythe;
   private int tickCount = 0;
   private boolean isExecuting = false;

   public SkrytheAirKickGoal(SkrytheEntity skrythe) {
      this.skrythe = skrythe;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      return this.skrythe.getTarget() != null && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_KICK;
   }

   public boolean canContinueToUse() {
      return this.isExecuting && this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_KICK;
   }

   public void start() {
      this.tickCount = 0;
      this.isExecuting = true;
      this.skrythe.getNavigation().stop();
      this.skrythe
         .level()
         .playSound(
            null,
            this.skrythe.getX(),
            this.skrythe.getY(),
            this.skrythe.getZ(),
            (SoundEvent)ModSounds.SKRYTHE_AIR_KICK.get(),
            this.skrythe.getSoundSource(),
            1.0F,
            1.0F
         );
   }

   public void stop() {
      this.isExecuting = false;
      if (this.skrythe.getCurrentAbility() == SkrytheEntity.Ability.AIR_KICK) {
         this.skrythe.setCurrentAbility(SkrytheEntity.Ability.NONE);
      }
   }

   public void tick() {
      this.tickCount++;
      if (this.tickCount == 13) {
         AttackDefinition attackDefinition = new AttackDefinition.Builder()
            .damage(2.0F)
            .knockback(AbstractLargeMonster.KnockbackType.NONE, 1.0)
            .stun(25)
            .build();
         this.skrythe.dealDamageInOrientedBox(this.skrythe.position(), new Vec3(0.0, -4.0, 0.0), 10.0, 8.0, 10.0, attackDefinition);
      }

      if (this.tickCount >= 18) {
         this.isExecuting = false;
      }
   }
}
