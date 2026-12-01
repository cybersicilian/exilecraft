package net.saksolm.monsterexpansion.entity.ai.behavior;

import net.minecraft.world.entity.LivingEntity;
import net.saksolm.monsterexpansion.entity.custom.IBehavioralEntity;

public class ParallelNode<E extends LivingEntity & IBehavioralEntity<?>> extends CompositeNode<E> {
   public ParallelNode(BehaviorNode<E>... children) {
      super(children);
   }

   @Override
   public BehaviorStatus tick(E entity) {
      this.children.forEach(child -> child.tick(entity));
      return BehaviorStatus.SUCCESS;
   }
}
