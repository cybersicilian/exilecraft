package net.saksolm.monsterexpansion.entity.ai.behavior.custom;

import net.saksolm.monsterexpansion.entity.ai.behavior.ActionNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.ParallelNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.ScoredAction;
import net.saksolm.monsterexpansion.entity.ai.behavior.SelectorNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.WeightedSelectorNode;
import net.saksolm.monsterexpansion.entity.custom.IgnathosEntity;

public class IgnathosTemperedGroundBehaviorTree extends BehaviorTree<IgnathosEntity> {
   public IgnathosTemperedGroundBehaviorTree() {
      this.root = new ParallelNode(
         new SelectorNode(
            new WeightedSelectorNode(
               new ScoredAction(IgnathosEntity::tryRightSwipe, IgnathosEntity::startRightSwipe),
               new ScoredAction(IgnathosEntity::tryCharge, IgnathosEntity::startCharge),
               new ScoredAction(IgnathosEntity::tryRoar, IgnathosEntity::startRoar),
               new ScoredAction(IgnathosEntity::trySpit, IgnathosEntity::startSpit),
               new ScoredAction(IgnathosEntity::tryMegaSpit, IgnathosEntity::startMegaSpit),
               new ScoredAction(IgnathosEntity::tryMultiSpit, IgnathosEntity::startMultiSpit),
               new ScoredAction(IgnathosEntity::tryStomp, IgnathosEntity::startStomp),
               new ScoredAction(IgnathosEntity::tryLeftSwipe, IgnathosEntity::startLeftSwipe),
               new ScoredAction(IgnathosEntity::tryBite, IgnathosEntity::startBite),
               new ScoredAction(IgnathosEntity::tryTailSwipe, IgnathosEntity::startTailSwipe),
               new ScoredAction(IgnathosEntity::tryLegSwipes, IgnathosEntity::startLegSwipes),
               new ScoredAction(IgnathosEntity::tryDash, IgnathosEntity::startDash),
               new ScoredAction(IgnathosEntity::tryReposition, IgnathosEntity::startReposition),
               new ScoredAction(IgnathosEntity::tryPeck, IgnathosEntity::startPeck)
            )
         ),
         new ActionNode(IgnathosEntity::updateGroundMovement)
      );
   }
}
