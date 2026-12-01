package net.saksolm.monsterexpansion.entity.ai.behavior;

import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.saksolm.monsterexpansion.entity.custom.IBehavioralEntity;

public class ConditionNode<E extends LivingEntity & IBehavioralEntity<?>> implements BehaviorNode<E> {
   private final Predicate<E> predicate;

   public ConditionNode(Predicate<E> predicate) {
      this.predicate = predicate;
   }

   @Override
   public BehaviorStatus tick(E entity) {
      return this.predicate.test(entity) ? BehaviorStatus.SUCCESS : BehaviorStatus.FAILURE;
   }
}
