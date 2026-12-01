package net.saksolm.monsterexpansion.integration.kubejs;

import dev.latvian.mods.kubejs.item.InputItem;
import dev.latvian.mods.kubejs.item.OutputItem;
import dev.latvian.mods.kubejs.recipe.RecipeKey;
import dev.latvian.mods.kubejs.recipe.component.ItemComponents;
import dev.latvian.mods.kubejs.recipe.component.MapRecipeComponent;
import dev.latvian.mods.kubejs.recipe.component.StringComponent;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchema;
import dev.latvian.mods.kubejs.util.TinyMap;

public interface FoundryRecipeSchema {
   RecipeKey<OutputItem> RESULT = ItemComponents.OUTPUT.key("result");
   RecipeKey<String[]> PATTERN = StringComponent.NON_EMPTY.asArray().key("pattern");
   RecipeKey<TinyMap<Character, InputItem>> KEY = MapRecipeComponent.ITEM_PATTERN_KEY.key("key");
   RecipeSchema SCHEMA = new RecipeSchema(new RecipeKey[]{RESULT, PATTERN, KEY}).uniqueOutputId(RESULT);
}
