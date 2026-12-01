package net.saksolm.monsterexpansion.entity.ai;

import javax.annotation.Nullable;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;

public class LargeMonsterWanderGoal extends RandomStrollGoal {
   public static final float LONG_WANDER_PROBABILITY = 0.1F;
   private static final int SHORT_WANDER_HORIZONTAL_RADIUS = 15;
   private static final int SHORT_WANDER_VERTICAL_RADIUS = 10;
   private static final int LONG_WANDER_HORIZONTAL_RADIUS = 30;
   private static final int LONG_WANDER_VERTICAL_RADIUS = 15;
   private static final int IN_WATER_HORIZONTAL_RADIUS = 20;
   private static final int IN_WATER_VERTICAL_RADIUS = 10;
   protected final float wanderProbability;

   public LargeMonsterWanderGoal(PathfinderMob mob, double speedModifier) {
      this(mob, speedModifier, 0.1F);
   }

   public boolean canUse() {
      return super.canUse()
         && this.mob.getTarget() == null
         && this.mob instanceof AbstractLargeMonster<?, ?> largeMonster
         && !largeMonster.isAttacking()
         && !largeMonster.isInWater();
   }

   public boolean canContinueToUse() {
      return super.canContinueToUse()
         && this.mob.getTarget() == null
         && this.mob instanceof AbstractLargeMonster<?, ?> largeMonster
         && !largeMonster.isAttacking();
   }

   public LargeMonsterWanderGoal(PathfinderMob mob, double speedModifier, float longWanderProbability) {
      super(mob, speedModifier);
      this.wanderProbability = longWanderProbability;
   }

   @Nullable
   protected Vec3 getPosition() {
      if (this.mob.isInWaterOrBubble()) {
         Vec3 landPosition = LandRandomPos.getPos(this.mob, 20, 10);
         return landPosition != null ? landPosition : super.getPosition();
      } else {
         return this.mob.getRandom().nextFloat() < this.wanderProbability
            ? LandRandomPos.getPos(this.mob, 30, 15)
            : LandRandomPos.getPos(this.mob, 15, 10);
      }
   }
}
