package net.saksolm.monsterexpansion.integration.crafttweaker;

import com.blamejared.crafttweaker.api.CraftTweakerAPI;
import com.blamejared.crafttweaker.api.CraftTweakerConstants;
import com.blamejared.crafttweaker.api.action.recipe.ActionAddRecipe;
import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.blamejared.crafttweaker.api.ingredient.IIngredient;
import com.blamejared.crafttweaker.api.item.IItemStack;
import com.blamejared.crafttweaker.api.recipe.manager.base.IRecipeManager;
import com.blamejared.crafttweaker_annotations.annotations.Document;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.saksolm.monsterexpansion.block.ModBlocks;
import net.saksolm.monsterexpansion.recipe.FoundryRecipe;
import org.openzen.zencode.java.ZenCodeGlobals.Global;
import org.openzen.zencode.java.ZenCodeType.Method;
import org.openzen.zencode.java.ZenCodeType.Name;

@ZenRegister
@Name("mods.monsterexpansion.FoundryRecipeManager")
@Document("mods/MonsterExpansion/FoundryRecipeManager")
public enum FoundryRecipeManager implements IRecipeManager<FoundryRecipe> {
   @Global("foundry")
   INSTANCE;

   @Method
   public void addRecipe(String recipeName, IItemStack output, String[] pattern, Map<String, IIngredient> keys) {
      recipeName = this.fixRecipeName(recipeName);
      if (pattern.length != 5) {
         throw new IllegalArgumentException("Foundry recipe pattern must have exactly 5 rows, got " + pattern.length);
      } else {
         NonNullList<Ingredient> ingredients = NonNullList.withSize(25, Ingredient.EMPTY);
         Set<String> unusedKeys = new HashSet<>(keys.keySet());

         for (int row = 0; row < 5; row++) {
            String line = pattern[row];
            if (line.length() != 5) {
               throw new IllegalArgumentException("Foundry recipe pattern rows must be exactly 5 characters, got '" + line + "'");
            }

            for (int col = 0; col < 5; col++) {
               String symbol = line.substring(col, col + 1);
               if (!symbol.equals(" ")) {
                  IIngredient ingredient = keys.get(symbol);
                  if (ingredient == null) {
                     throw new IllegalArgumentException("Pattern references symbol '" + symbol + "' but it is not defined in the key");
                  }

                  unusedKeys.remove(symbol);
                  ingredients.set(row * 5 + col, ingredient.asVanillaIngredient());
               }
            }
         }

         if (!unusedKeys.isEmpty()) {
            throw new IllegalArgumentException("Key defines symbols that aren't used in pattern: " + unusedKeys);
         } else {
            FoundryRecipe recipe = new FoundryRecipe(CraftTweakerConstants.rl(recipeName), output.getInternal(), ingredients, CraftingBookCategory.MISC);
            CraftTweakerAPI.apply(new ActionAddRecipe(this, recipe, "foundry"));
         }
      }
   }

   public RecipeType<FoundryRecipe> getRecipeType() {
      return (RecipeType<FoundryRecipe>)ModBlocks.FOUNDRY_RECIPE_TYPE.get();
   }
}
