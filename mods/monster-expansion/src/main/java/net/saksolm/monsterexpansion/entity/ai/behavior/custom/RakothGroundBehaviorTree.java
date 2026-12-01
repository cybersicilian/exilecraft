package net.saksolm.monsterexpansion.entity.ai.behavior.custom;

import net.saksolm.monsterexpansion.entity.ai.behavior.ActionNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.ParallelNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.ScoredAction;
import net.saksolm.monsterexpansion.entity.ai.behavior.WeightedSelectorNode;
import net.saksolm.monsterexpansion.entity.custom.RakothEntity;

public class RakothGroundBehaviorTree extends BehaviorTree<RakothEntity> {
   public RakothGroundBehaviorTree() {
      this.root = new ParallelNode(
         new WeightedSelectorNode(
            new ScoredAction(RakothEntity::trySmash, RakothEntity::startSmash),
            new ScoredAction(RakothEntity::trySlam, RakothEntity::startSlam),
            new ScoredAction(RakothEntity::tryTailswipe, RakothEntity::startTailswipe),
            new ScoredAction(RakothEntity::tryTailSweep, RakothEntity::startTailSweep),
            new ScoredAction(RakothEntity::tryTurn, RakothEntity::startTurn),
            new ScoredAction(RakothEntity::tryCharge, RakothEntity::startCharge),
            new ScoredAction(RakothEntity::tryHeadSwipe, RakothEntity::startHeadSwipe),
            new ScoredAction(RakothEntity::tryRoar, RakothEntity::startRoar),
            new ScoredAction(RakothEntity::tryTemper, RakothEntity::startTemper),
            new ScoredAction(RakothEntity::tryTemper, RakothEntity::startTemper),
            new ScoredAction(RakothEntity::trySpin, RakothEntity::startSpin),
            new ScoredAction(RakothEntity::tryRoll, RakothEntity::startRoll),
            new ScoredAction(RakothEntity::tryTailSlam, RakothEntity::startTailSlam),
            new ScoredAction(RakothEntity::trySlide, RakothEntity::startSlide)
         ),
         new ActionNode(RakothEntity::updateGroundMovement)
      );
   }
}
