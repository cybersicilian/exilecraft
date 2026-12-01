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
      this.root = new ParallelNode<IgnathosEntity>(
         new SelectorNode<IgnathosEntity>(
            new WeightedSelectorNode<IgnathosEntity>(
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryRightSwipe, IgnathosEntity::startRightSwipe),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryCharge, IgnathosEntity::startCharge),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryRoar, IgnathosEntity::startRoar),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::trySpit, IgnathosEntity::startSpit),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryMegaSpit, IgnathosEntity::startMegaSpit),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryMultiSpit, IgnathosEntity::startMultiSpit),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryStomp, IgnathosEntity::startStomp),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryLeftSwipe, IgnathosEntity::startLeftSwipe),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryBite, IgnathosEntity::startBite),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryTailSwipe, IgnathosEntity::startTailSwipe),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryLegSwipes, IgnathosEntity::startLegSwipes),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryDash, IgnathosEntity::startDash),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryReposition, IgnathosEntity::startReposition),
               new ScoredAction<IgnathosEntity>(IgnathosEntity::tryPeck, IgnathosEntity::startPeck)
            )
         ),
         new ActionNode<IgnathosEntity>(IgnathosEntity::updateGroundMovement)
      );
   }
}
