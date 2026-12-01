package net.saksolm.monsterexpansion.integration.kubejs;

import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.recipe.schema.RegisterRecipeSchemasEvent;

public class MonsterExpansionKubeJSPlugin extends KubeJSPlugin {
   public void registerRecipeSchemas(RegisterRecipeSchemasEvent event) {
      event.namespace("monsterexpansion").register("foundry", FoundryRecipeSchema.SCHEMA);
   }
}
