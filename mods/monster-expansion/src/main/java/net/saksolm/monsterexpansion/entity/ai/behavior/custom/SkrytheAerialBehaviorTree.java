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
      this.root = new ParallelNode<SkrytheEntity>(
         new SelectorNode<SkrytheEntity>(
            new WeightedSelectorNode<SkrytheEntity>(
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryAerialAssault, SkrytheEntity::startAerialAssault),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryAirBite, SkrytheEntity::startAirBite),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryAirKick, SkrytheEntity::startAirKick),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryAirOrb, SkrytheEntity::startAirOrb),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryAirRoar, SkrytheEntity::startAirRoar),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryAirTailSwipe, SkrytheEntity::startAirTailSwipe),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryLand, SkrytheEntity::startLand),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryAirDash, SkrytheEntity::startAirDash),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryAirClaw, SkrytheEntity::startAirClaw),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryAirTailSlam, SkrytheEntity::startAirTailSlam),
               new ScoredAction<SkrytheEntity>(SkrytheEntity::tryHalt, SkrytheEntity::startHalt)
            )
         ),
         new ActionNode<SkrytheEntity>(SkrytheEntity::updateAerialMovement)
      );
   }
}
