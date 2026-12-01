package net.saksolm.monsterexpansion.entity.ai.behavior;

import net.minecraft.world.entity.LivingEntity;
import net.saksolm.monsterexpansion.entity.custom.IBehavioralEntity;

public interface BehaviorNode<E extends LivingEntity & IBehavioralEntity<?>> {
   BehaviorStatus tick(E var1);
}
