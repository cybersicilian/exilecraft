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
      this.root = new ParallelNode<SkrytheEntity>(
         new SelectorNode<SkrytheEntity>(
            new WeightedSelectorNode<SkrytheEntity>(
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryStomp, SkrytheEntity::startStomp),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryLegStomp, SkrytheEntity::startLegStomp),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryFly, SkrytheEntity::startFly),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryCharge, SkrytheEntity::startCharge),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryFrontBite, SkrytheEntity::startFrontBite),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryWalkBite, SkrytheEntity::startWalkBite),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryWingSlap, SkrytheEntity::startWingSlap),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryTailSlam, SkrytheEntity::startTailSlam),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryTailSwipe, SkrytheEntity::startTailSwipe),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::trySeismicRoar, SkrytheEntity::startSeismicRoar),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryTurn, SkrytheEntity::startTurn),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryGlance, SkrytheEntity::startGlance),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryStuckAttack, SkrytheEntity::startStuckAttack),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryRoar, SkrytheEntity::startRoar),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryRush, SkrytheEntity::startRush),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryOrbFly, SkrytheEntity::startOrbFly),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryHalt, SkrytheEntity::startHalt)
            )
         ),
         new ActionNode<SkrytheEntity>(SkrytheEntity::updateGroundMovement)
      );
   }
}
