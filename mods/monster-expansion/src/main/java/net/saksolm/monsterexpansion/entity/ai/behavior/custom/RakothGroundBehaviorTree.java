package net.saksolm.monsterexpansion.entity.ai.behavior.custom;

import net.saksolm.monsterexpansion.entity.ai.behavior.ActionNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.ParallelNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.ScoredAction;
import net.saksolm.monsterexpansion.entity.ai.behavior.WeightedSelectorNode;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;

public class RakothGroundBehaviorTree extends BehaviorTree<RakothEntity> {
   public RakothGroundBehaviorTree() {
      this.root = new ParallelNode<RakothEntity>(
         new WeightedSelectorNode<RakothEntity>(
            new ScoredAction<RakothEntity>(RakothEntity::trySmash, RakothEntity::startSmash),
            new ScoredAction<RakothEntity>(RakothEntity::trySlam, RakothEntity::startSlam),
            new ScoredAction<RakothEntity>(RakothEntity::tryTailswipe, RakothEntity::startTailswipe),
            new ScoredAction<RakothEntity>(RakothEntity::tryTailSweep, RakothEntity::startTailSweep),
            new ScoredAction<RakothEntity>(RakothEntity::tryTurn, RakothEntity::startTurn),
            new ScoredAction<RakothEntity>(RakothEntity::tryCharge, RakothEntity::startCharge),
            new ScoredAction<RakothEntity>(RakothEntity::tryHeadSwipe, RakothEntity::startHeadSwipe),
            new ScoredAction<RakothEntity>(RakothEntity::tryRoar, RakothEntity::startRoar),
            new ScoredAction<RakothEntity>(RakothEntity::tryTemper, RakothEntity::startTemper),
            new ScoredAction<RakothEntity>(RakothEntity::tryTemper, RakothEntity::startTemper),
            new ScoredAction<RakothEntity>(RakothEntity::trySpin, RakothEntity::startSpin),
            new ScoredAction<RakothEntity>(RakothEntity::tryRoll, RakothEntity::startRoll),
            new ScoredAction<RakothEntity>(RakothEntity::tryTailSlam, RakothEntity::startTailSlam),
            new ScoredAction<RakothEntity>(RakothEntity::trySlide, RakothEntity::startSlide)
         ),
         new ActionNode<RakothEntity>(RakothEntity::updateGroundMovement)
      );
   }
}
