package net.saksolm.monsterexpansion.recipe;

import com.google.gson.JsonObject;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;

public class FoundryCraftedTrigger extends SimpleCriterionTrigger<FoundryCraftedTrigger.TriggerInstance> {
   private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "foundry_crafted");

   protected FoundryCraftedTrigger.TriggerInstance createInstance(JsonObject pJson, ContextAwarePredicate pPlayerPredicate, DeserializationContext pContext) {
      ResourceLocation recipeId = ResourceLocation.parse(GsonHelper.getAsString(pJson, "recipe_id"));
      return new FoundryCraftedTrigger.TriggerInstance(ID, pPlayerPredicate, recipeId);
   }

   public void trigger(ServerPlayer pPlayer, ResourceLocation pRecipeId) {
      this.trigger(pPlayer, instance -> instance.matches(pRecipeId));
   }

   public ResourceLocation getId() {
      return ID;
   }

   public static class TriggerInstance extends AbstractCriterionTriggerInstance {
      private final ResourceLocation recipeId;

      public TriggerInstance(ResourceLocation pCriterion, ContextAwarePredicate pPlayer, ResourceLocation pRecipeId) {
         super(pCriterion, pPlayer);
         this.recipeId = pRecipeId;
      }

      public boolean matches(ResourceLocation pRecipeId) {
         return this.recipeId.equals(pRecipeId);
      }

      public JsonObject serializeToJson(SerializationContext pContext) {
         JsonObject jsonobject = super.serializeToJson(pContext);
         jsonobject.addProperty("recipe_id", this.recipeId.toString());
         return jsonobject;
      }
   }
}
