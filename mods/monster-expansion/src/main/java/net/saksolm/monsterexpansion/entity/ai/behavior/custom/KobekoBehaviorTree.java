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
      this.root = new ParallelNode<KobekoEntity>(
         new SelectorNode<KobekoEntity>(
            new WeightedSelectorNode<KobekoEntity>(
               new ScoredAction<KobekoEntity>(KobekoEntity::tryAttack, KobekoEntity::startAttack),
               new ScoredAction<KobekoEntity>(KobekoEntity::tryHeavyAttack, KobekoEntity::startHeavyAttack),
               new ScoredAction<KobekoEntity>(KobekoEntity::tryHeal, KobekoEntity::startHeal),
               new ScoredAction<KobekoEntity>(KobekoEntity::trySelfHeal, KobekoEntity::startSelfHeal),
               new ScoredAction<KobekoEntity>(KobekoEntity::tryFlash, KobekoEntity::startFlash),
               new ScoredAction<KobekoEntity>(KobekoEntity::tryTaunt, KobekoEntity::startTaunt),
               new ScoredAction<KobekoEntity>(KobekoEntity::tryHorn, KobekoEntity::startHorn),
               new ScoredAction<KobekoEntity>(KobekoEntity::tryGuard, KobekoEntity::startGuard)
            )
         ),
         new ActionNode<KobekoEntity>(KobekoEntity::updateRepositioningMovement)
      );
   }
}
