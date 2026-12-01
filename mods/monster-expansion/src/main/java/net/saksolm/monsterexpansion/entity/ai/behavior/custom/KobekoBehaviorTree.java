package net.saksolm.monsterexpansion.entity.ai.behavior.custom;

import net.saksolm.monsterexpansion.entity.ai.behavior.ActionNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.BehaviorTree;
import net.saksolm.monsterexpansion.entity.ai.behavior.ParallelNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.ScoredAction;
import net.saksolm.monsterexpansion.entity.ai.behavior.SelectorNode;
import net.saksolm.monsterexpansion.entity.ai.behavior.WeightedSelectorNode;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class KobekoBehaviorTree extends BehaviorTree<KobekoEntity> {
   public KobekoBehaviorTree() {
      this.root = new ParallelNode(
         new SelectorNode(
            new WeightedSelectorNode(
               new ScoredAction(KobekoEntity::tryAttack, KobekoEntity::startAttack),
               new ScoredAction(KobekoEntity::tryHeavyAttack, KobekoEntity::startHeavyAttack),
               new ScoredAction(KobekoEntity::tryHeal, KobekoEntity::startHeal),
               new ScoredAction(KobekoEntity::trySelfHeal, KobekoEntity::startSelfHeal),
               new ScoredAction(KobekoEntity::tryFlash, KobekoEntity::startFlash),
               new ScoredAction(KobekoEntity::tryTaunt, KobekoEntity::startTaunt),
               new ScoredAction(KobekoEntity::tryHorn, KobekoEntity::startHorn),
               new ScoredAction(KobekoEntity::tryGuard, KobekoEntity::startGuard)
            )
         ),
         new ActionNode(KobekoEntity::updateRepositioningMovement)
      );
   }
}
