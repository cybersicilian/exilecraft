package net.saksolm.monsterexpansion.integration.crafttweaker;

import com.blamejared.crafttweaker.api.ingredient.IIngredient;
import com.blamejared.crafttweaker.api.item.IItemStack;
import com.blamejared.crafttweaker.api.recipe.component.IDecomposedRecipe;
import com.blamejared.crafttweaker.api.recipe.component.BuiltinRecipeComponents.Input;
import com.blamejared.crafttweaker.api.recipe.component.BuiltinRecipeComponents.Output;
import com.blamejared.crafttweaker.api.recipe.handler.IRecipeHandler;
import com.blamejared.crafttweaker.api.recipe.handler.IRecipeHandler.For;
import com.blamejared.crafttweaker.api.recipe.manager.base.IRecipeManager;
import com.blamejared.crafttweaker.api.util.StringUtil;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.saksolm.monsterexpansion.recipe.FoundryRecipe;

@For(FoundryRecipe.class)
public final class FoundryRecipeHandler implements IRecipeHandler<FoundryRecipe> {
   public String dumpToCommandString(IRecipeManager<? super FoundryRecipe> manager, FoundryRecipe recipe) {
      List<Ingredient> ingredients = recipe.getIngredients();
      Map<Ingredient, Character> assigned = new LinkedHashMap<>();
      StringBuilder[] rows = new StringBuilder[5];

      for (int row = 0; row < 5; row++) {
         rows[row] = new StringBuilder();

         for (int col = 0; col < 5; col++) {
            Ingredient ingredient = ingredients.get(row * 5 + col);
            if (ingredient.isEmpty()) {
               rows[row].append(' ');
            } else {
               char symbol = assigned.computeIfAbsent(ingredient, i -> (char)(65 + assigned.size()));
               rows[row].append(symbol);
            }
         }
      }

      String pattern = Arrays.stream(rows).map(row -> StringUtil.quoteAndEscape(row.toString())).collect(Collectors.joining(", ", "[", "]"));
      String key = assigned.entrySet()
         .stream()
         .map(entry -> entry.getValue() + ": " + IIngredient.fromIngredient(entry.getKey()).getCommandString())
         .collect(Collectors.joining(", ", "{", "}"));
      return String.format(
         "foundry.addRecipe(%s, %s, %s, %s);",
         StringUtil.quoteAndEscape(recipe.getId().getPath()),
         IItemStack.of(recipe.getResultItem(null)).getCommandString(),
         pattern,
         key
      );
   }

   public <U extends Recipe<?>> boolean doesConflict(IRecipeManager<? super FoundryRecipe> manager, FoundryRecipe firstRecipe, U secondRecipe) {
      return false;
   }

   public Optional<IDecomposedRecipe> decompose(IRecipeManager<? super FoundryRecipe> manager, FoundryRecipe recipe) {
      List<IIngredient> ingredients = recipe.getIngredients().stream().<IIngredient>map(IIngredient::fromIngredient).toList();
      IDecomposedRecipe decomposed = IDecomposedRecipe.builder()
         .with(Input.INGREDIENTS, ingredients)
         .with(Output.ITEMS, IItemStack.of(recipe.getResultItem(null)))
         .build();
      return Optional.of(decomposed);
   }

   public Optional<FoundryRecipe> recompose(IRecipeManager<? super FoundryRecipe> manager, ResourceLocation name, IDecomposedRecipe recipe) {
      List<IIngredient> ingredients = recipe.getOrThrow(Input.INGREDIENTS);
      IItemStack output = (IItemStack)recipe.getOrThrowSingle(Output.ITEMS);
      if (ingredients.size() != 25) {
         throw new IllegalArgumentException("Invalid inputs: expected 25 ingredients for a foundry recipe, but got " + ingredients.size());
      } else if (output.isEmpty()) {
         throw new IllegalArgumentException("Invalid output: empty item");
      } else {
         NonNullList<Ingredient> converted = NonNullList.withSize(25, Ingredient.EMPTY);

         for (int i = 0; i < 25; i++) {
            converted.set(i, ingredients.get(i).asVanillaIngredient());
         }

         return Optional.of(new FoundryRecipe(name, output.getInternal(), converted, CraftingBookCategory.MISC));
      }
   }
}
