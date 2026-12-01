package net.saksolm.monsterexpansion.entity.ai.behavior;

import net.minecraft.world.entity.LivingEntity;
import net.saksolm.monsterexpansion.entity.custom.IBehavioralEntity;

public class BehaviorTree<E extends LivingEntity & IBehavioralEntity<?>> {
   protected BehaviorNode<E> root;

   public BehaviorStatus tick(E entity) {
      return this.root.tick(entity);
   }
}
