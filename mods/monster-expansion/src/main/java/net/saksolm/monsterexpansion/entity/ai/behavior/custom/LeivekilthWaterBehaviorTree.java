package net.saksolm.monsterexpansion.entity.ai.behavior.custom;

import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.ParallelNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.SelectorNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.WeightedSelectorNode;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;

public class LeivekilthWaterBehaviorTree extends BehaviorTree<LeivekilthEntity> {
   public LeivekilthWaterBehaviorTree() {
      this.root = new ParallelNode<LeivekilthEntity>(new SelectorNode<LeivekilthEntity>(new WeightedSelectorNode<LeivekilthEntity>()));
   }
}
