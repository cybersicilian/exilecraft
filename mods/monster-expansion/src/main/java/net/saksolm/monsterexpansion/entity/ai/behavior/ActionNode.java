package net.saksolm.monsterexpansion.entity.ai.behavior;

import java.util.function.Function;
import net.minecraft.world.entity.LivingEntity;
import net.saksolm.monsterexpansion.entity.custom.IBehavioralEntity;

public class ActionNode<E extends LivingEntity & IBehavioralEntity<?>> implements BehaviorNode<E> {
   private final Function<E, BehaviorStatus> action;

   public ActionNode(Function<E, BehaviorStatus> action) {
      this.action = action;
   }

   @Override
   public BehaviorStatus tick(E entity) {
      return this.action.apply(entity);
   }
}
