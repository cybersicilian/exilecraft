package net.saksolm.monsterexpansion.entity.ai;

import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import org.jetbrains.annotations.Nullable;

public class LargeMonsterNearestAttackableTargetGoal<T extends LivingEntity> extends NearestAttackableTargetGoal<T> {
   public LargeMonsterNearestAttackableTargetGoal(Mob pMob, Class<T> pTargetType, boolean pMustSee, @Nullable Predicate<LivingEntity> pExternalPredicate) {
      super(pMob, pTargetType, 10, pMustSee, false, potentialTarget -> {
         if (pExternalPredicate != null && !pExternalPredicate.test(potentialTarget)) {
            return false;
         } else {
            if (pMob instanceof AbstractLargeMonster<?, ?> largeMonster) {
               if (largeMonster.isThreatExcluded(potentialTarget.getUUID())) {
                  return false;
               }

               for (LargeMonsterPartEntity<?> part : largeMonster.getBodyParts()) {
                  if (potentialTarget.is(part)) {
                     return false;
                  }
               }

               if (largeMonster.isTame() && potentialTarget instanceof OwnableEntity ownableEntity && largeMonster.getOwner() == ownableEntity.getOwner()) {
                  return false;
               }

               if (potentialTarget instanceof LargeMonsterPartEntity<?> partx && partx.parent.getOwner() == largeMonster.getOwner()) {
                  return false;
               }
            }

            if (potentialTarget instanceof Player player && (player.isCreative() || player.isSpectator())) {
               return false;
            }

            return true;
         }
      });
   }

   public LargeMonsterNearestAttackableTargetGoal(Mob pMob, Class<T> pTargetType, boolean pMustSee) {
      this(pMob, pTargetType, pMustSee, null);
   }
}
