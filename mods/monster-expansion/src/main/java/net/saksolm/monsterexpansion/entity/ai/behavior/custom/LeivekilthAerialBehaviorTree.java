package net.saksolm.monsterexpansion.entity.ai.behavior.custom;

import net.saksolm.monsterexpansion.entity.ai.behavior.ActionNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.ParallelNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.ScoredAction;
import net.saksolm.monsterexpansion.entity.ai.behavior.SelectorNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.WeightedSelectorNode;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;

public class LeivekilthAerialBehaviorTree extends BehaviorTree<LeivekilthEntity> {
   public LeivekilthAerialBehaviorTree() {
      this.root = new ParallelNode<LeivekilthEntity>(
         new SelectorNode<LeivekilthEntity>(
            new WeightedSelectorNode<LeivekilthEntity>(
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryAirTailswipe, LeivekilthEntity::startAirTailswipe),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryAirBreath, LeivekilthEntity::startAirBreath),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::trySupercoolDetonation, LeivekilthEntity::startSupercoolDetonation),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryAirBombard, LeivekilthEntity::startAirBombard)
            )
         ),
         new ActionNode<LeivekilthEntity>(LeivekilthEntity::updateAerialMovement)
      );
   }
}
