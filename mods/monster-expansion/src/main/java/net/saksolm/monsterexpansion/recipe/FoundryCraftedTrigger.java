package net.saksolm.monsterexpansion.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Advancement trigger monsterexpansion:foundry_crafted, conditions {"recipe_id": "<recipe id>"}. */
public class FoundryCraftedTrigger extends SimpleCriterionTrigger<FoundryCraftedTrigger.TriggerInstance> {
   @Override
   public Codec<FoundryCraftedTrigger.TriggerInstance> codec() {
      return FoundryCraftedTrigger.TriggerInstance.CODEC;
   }

   public void trigger(ServerPlayer pPlayer, ResourceLocation pRecipeId) {
      this.trigger(pPlayer, instance -> instance.matches(pRecipeId));
   }

   public record TriggerInstance(Optional<ContextAwarePredicate> player, ResourceLocation recipeId) implements SimpleCriterionTrigger.SimpleInstance {
      public static final Codec<FoundryCraftedTrigger.TriggerInstance> CODEC = RecordCodecBuilder.create(
         instance -> instance.group(
                  EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(FoundryCraftedTrigger.TriggerInstance::player),
                  ResourceLocation.CODEC.fieldOf("recipe_id").forGetter(FoundryCraftedTrigger.TriggerInstance::recipeId)
               )
               .apply(instance, FoundryCraftedTrigger.TriggerInstance::new)
      );

      public boolean matches(ResourceLocation pRecipeId) {
         return this.recipeId.equals(pRecipeId);
      }
   }
}
