package net.saksolm.monsterexpansion.entity.ai.behavior;

import java.util.Arrays;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.saksolm.monsterexpansion.entity.custom.IBehavioralEntity;

public class WeightedSelectorNode<E extends LivingEntity & IBehavioralEntity<?>> implements BehaviorNode<E> {
   private final List<ScoredAction<E>> scoredActions;

   @SafeVarargs
   public WeightedSelectorNode(ScoredAction<E>... actions) {
      this.scoredActions = Arrays.asList(actions);
   }

   @Override
   public BehaviorStatus tick(E entity) {
      List<WeightedSelectorNode.ActionScore<E>> candidates = this.scoredActions
         .stream()
         .map(action -> new WeightedSelectorNode.ActionScore<>((ScoredAction<E>)action, action.scorer.apply(entity)))
         .filter(as -> as.score > 0.0)
         .toList();
      if (candidates.isEmpty()) {
         return BehaviorStatus.FAILURE;
      } else {
         double totalWeight = 0.0;

         for (WeightedSelectorNode.ActionScore<E> candidate : candidates) {
            totalWeight += candidate.score;
         }

         double randomValue = entity.getRandom().nextDouble() * totalWeight;

         for (WeightedSelectorNode.ActionScore<E> candidate : candidates) {
            randomValue -= candidate.score;
            if (randomValue <= 0.0) {
               return candidate.scoredAction.action.apply(entity);
            }
         }

         return candidates.get(candidates.size() - 1).scoredAction.action.apply(entity);
      }
   }

   private static class ActionScore<E extends LivingEntity & IBehavioralEntity<?>> {
      final ScoredAction<E> scoredAction;
      final double score;

      ActionScore(ScoredAction<E> scoredAction, double score) {
         this.scoredAction = scoredAction;
         this.score = score;
      }
   }
}
