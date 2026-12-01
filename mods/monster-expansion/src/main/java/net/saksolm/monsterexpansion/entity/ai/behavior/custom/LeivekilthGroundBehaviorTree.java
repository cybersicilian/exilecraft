package net.saksolm.monsterexpansion.entity.ai.behavior.custom;

import net.saksolm.monsterexpansion.entity.ai.behavior.ActionNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.ParallelNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.ScoredAction;
import net.saksolm.monsterexpansion.entity.ai.behavior.SelectorNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.WeightedSelectorNode;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthEntity;

public class LeivekilthGroundBehaviorTree extends BehaviorTree<LeivekilthEntity> {
   public LeivekilthGroundBehaviorTree() {
      this.root = new ParallelNode<LeivekilthEntity>(
         new SelectorNode<LeivekilthEntity>(
            new WeightedSelectorNode<LeivekilthEntity>(
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryRightSlam, LeivekilthEntity::startRightSlam),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryHeadStab, LeivekilthEntity::startHeadStab),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryTurn, LeivekilthEntity::startTurn),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryRightBreath, LeivekilthEntity::startRightBreath),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryLeftBreath, LeivekilthEntity::startLeftBreath),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryRoar, LeivekilthEntity::startRoar),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::trySwipe, LeivekilthEntity::startSwipe),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryTailswipe, LeivekilthEntity::startTailswipe),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryBite, LeivekilthEntity::startBite),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryPressureBreath, LeivekilthEntity::startPressureBreath),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryBellyFlop, LeivekilthEntity::startBellyFlop),
               new ScoredAction<LeivekilthEntity>(LeivekilthEntity::tryBellySlam, LeivekilthEntity::startBellySlam)
            )
         ),
         new ActionNode<LeivekilthEntity>(LeivekilthEntity::updateGroundMovement)
      );
   }
}
