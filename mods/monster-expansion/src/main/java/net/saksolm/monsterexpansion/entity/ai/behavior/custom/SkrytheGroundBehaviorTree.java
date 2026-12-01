package net.saksolm.monsterexpansion.entity.ai.behavior.custom;

import net.saksolm.monsterexpansion.entity.ai.behavior.ActionNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.ParallelNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.ScoredAction;
import net.saksolm.monsterexpansion.entity.ai.behavior.SelectorNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.WeightedSelectorNode;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class SkrytheGroundBehaviorTree extends BehaviorTree<SkrytheEntity> {
   public SkrytheGroundBehaviorTree() {
      this.root = new ParallelNode(
         new SelectorNode(
            new WeightedSelectorNode(
               new ScoredAction(SkrytheEntity::tryStomp, SkrytheEntity::startStomp),
               new ScoredAction(SkrytheEntity::tryLegStomp, SkrytheEntity::startLegStomp),
               new ScoredAction(SkrytheEntity::tryFly, SkrytheEntity::startFly),
               new ScoredAction(SkrytheEntity::tryCharge, SkrytheEntity::startCharge),
               new ScoredAction(SkrytheEntity::tryFrontBite, SkrytheEntity::startFrontBite),
               new ScoredAction(SkrytheEntity::tryWalkBite, SkrytheEntity::startWalkBite),
               new ScoredAction(SkrytheEntity::tryWingSlap, SkrytheEntity::startWingSlap),
               new ScoredAction(SkrytheEntity::tryTailSlam, SkrytheEntity::startTailSlam),
               new ScoredAction(SkrytheEntity::tryTailSwipe, SkrytheEntity::startTailSwipe),
               new ScoredAction(SkrytheEntity::trySeismicRoar, SkrytheEntity::startSeismicRoar),
               new ScoredAction(SkrytheEntity::tryTurn, SkrytheEntity::startTurn),
               new ScoredAction(SkrytheEntity::tryGlance, SkrytheEntity::startGlance),
               new ScoredAction(SkrytheEntity::tryStuckAttack, SkrytheEntity::startStuckAttack),
               new ScoredAction(SkrytheEntity::tryRoar, SkrytheEntity::startRoar),
               new ScoredAction(SkrytheEntity::tryRush, SkrytheEntity::startRush),
               new ScoredAction(SkrytheEntity::tryOrbFly, SkrytheEntity::startOrbFly),
               new ScoredAction(SkrytheEntity::tryHalt, SkrytheEntity::startHalt)
            )
         ),
         new ActionNode(SkrytheEntity::updateGroundMovement)
      );
   }
}
