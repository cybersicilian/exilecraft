package net.saksolm.monsterexpansion.entity.ai.behavior.custom;

import net.saksolm.monsterexpansion.entity.ai.behavior.ActionNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.ParallelNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.ScoredAction;
import net.saksolm.monsterexpansion.entity.ai.behavior.SelectorNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.WeightedSelectorNode;
import net.saksolm.monsterexpansion.entity.custom.RhyzaEntity;

public class RhyzaGroundBehaviorTree extends BehaviorTree<RhyzaEntity> {
   public RhyzaGroundBehaviorTree() {
      this.root = new ParallelNode<RhyzaEntity>(
         new SelectorNode<RhyzaEntity>(
            new WeightedSelectorNode<RhyzaEntity>(
               new ScoredAction<RhyzaEntity>(RhyzaEntity::trySlash, RhyzaEntity::startSlash),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryBackslash, RhyzaEntity::startBackslash),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryRush, RhyzaEntity::startRush),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::trySlam, RhyzaEntity::startSlam),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryDash, RhyzaEntity::startDash),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryInvisibility, RhyzaEntity::startInvisibility),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryLeap, RhyzaEntity::startLeap),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryFlash, RhyzaEntity::startFlash),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryHug, RhyzaEntity::startHug),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryRightUppercut, RhyzaEntity::startRightUppercut),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryLeftUppercut, RhyzaEntity::startLeftUppercut),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryKick, RhyzaEntity::startKick),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryLeftPuncture, RhyzaEntity::startLeftPuncture),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryRightPuncture, RhyzaEntity::startRightPuncture),
               new ScoredAction<RhyzaEntity>(RhyzaEntity::tryFrenzy, RhyzaEntity::startFrenzy)
            )
         ),
         new ActionNode<RhyzaEntity>(RhyzaEntity::updateGroundMovement)
      );
   }
}
