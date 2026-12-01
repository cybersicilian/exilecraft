package net.saksolm.monsterexpansion.entity.ai.behavior.custom;

import net.saksolm.monsterexpansion.entity.ai.behavior.ActionNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.ParallelNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.ScoredAction;
import net.saksolm.monsterexpansion.entity.ai.behavior.SelectorNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.WeightedSelectorNode;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class SkrytheAerialBehaviorTree extends BehaviorTree<SkrytheEntity> {
   public SkrytheAerialBehaviorTree() {
      this.root = new ParallelNode(
         new SelectorNode(
            new WeightedSelectorNode(
               new ScoredAction(SkrytheEntity::tryAerialAssault, SkrytheEntity::startAerialAssault),
               new ScoredAction(SkrytheEntity::tryAirBite, SkrytheEntity::startAirBite),
               new ScoredAction(SkrytheEntity::tryAirKick, SkrytheEntity::startAirKick),
               new ScoredAction(SkrytheEntity::tryAirOrb, SkrytheEntity::startAirOrb),
               new ScoredAction(SkrytheEntity::tryAirRoar, SkrytheEntity::startAirRoar),
               new ScoredAction(SkrytheEntity::tryAirTailSwipe, SkrytheEntity::startAirTailSwipe),
               new ScoredAction(SkrytheEntity::tryLand, SkrytheEntity::startLand),
               new ScoredAction(SkrytheEntity::tryAirDash, SkrytheEntity::startAirDash),
               new ScoredAction(SkrytheEntity::tryAirClaw, SkrytheEntity::startAirClaw),
               new ScoredAction(SkrytheEntity::tryAirTailSlam, SkrytheEntity::startAirTailSlam),
               new ScoredAction(SkrytheEntity::tryHalt, SkrytheEntity::startHalt)
            )
         ),
         new ActionNode(SkrytheEntity::updateAerialMovement)
      );
   }
}
