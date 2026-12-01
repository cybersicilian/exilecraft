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
      this.root = new ParallelNode(
         new SelectorNode(
            new WeightedSelectorNode(
               new ScoredAction(RhyzaEntity::trySlash, RhyzaEntity::startSlash),
               new ScoredAction(RhyzaEntity::tryBackslash, RhyzaEntity::startBackslash),
               new ScoredAction(RhyzaEntity::tryRush, RhyzaEntity::startRush),
               new ScoredAction(RhyzaEntity::trySlam, RhyzaEntity::startSlam),
               new ScoredAction(RhyzaEntity::tryDash, RhyzaEntity::startDash),
               new ScoredAction(RhyzaEntity::tryInvisibility, RhyzaEntity::startInvisibility),
               new ScoredAction(RhyzaEntity::tryLeap, RhyzaEntity::startLeap),
               new ScoredAction(RhyzaEntity::tryFlash, RhyzaEntity::startFlash),
               new ScoredAction(RhyzaEntity::tryHug, RhyzaEntity::startHug),
               new ScoredAction(RhyzaEntity::tryRightUppercut, RhyzaEntity::startRightUppercut),
               new ScoredAction(RhyzaEntity::tryLeftUppercut, RhyzaEntity::startLeftUppercut),
               new ScoredAction(RhyzaEntity::tryKick, RhyzaEntity::startKick),
               new ScoredAction(RhyzaEntity::tryLeftPuncture, RhyzaEntity::startLeftPuncture),
               new ScoredAction(RhyzaEntity::tryRightPuncture, RhyzaEntity::startRightPuncture),
               new ScoredAction(RhyzaEntity::tryFrenzy, RhyzaEntity::startFrenzy)
            )
         ),
         new ActionNode(RhyzaEntity::updateGroundMovement)
      );
   }
}
