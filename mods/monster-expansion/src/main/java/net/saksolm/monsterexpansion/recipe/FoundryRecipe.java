package net.saksolm.monsterexpansion.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.block.ModBlocks;

public class FoundryRecipe implements Recipe<Container> {
   private final ResourceLocation id;
   private final ItemStack result;
   private final NonNullList<Ingredient> ingredients;
   private final CraftingBookCategory category;
   private final int width;
   private final int height;

   public FoundryRecipe(ResourceLocation id, ItemStack result, NonNullList<Ingredient> ingredients, CraftingBookCategory category) {
      this.id = id;
      this.result = result;
      this.ingredients = ingredients;
      this.category = category;
      this.width = 5;
      this.height = 5;
   }

   public boolean matches(Container pContainer, Level pLevel) {
      if (!(pContainer instanceof CraftingContainer)) {
         return false;
      } else {
         int minRow = 5;
         int maxRow = -1;
         int minCol = 5;
         int maxCol = -1;

         for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 5; col++) {
               if (!((Ingredient)this.ingredients.get(row * 5 + col)).isEmpty()) {
                  minRow = Math.min(minRow, row);
                  maxRow = Math.max(maxRow, row);
                  minCol = Math.min(minCol, col);
                  maxCol = Math.max(maxCol, col);
               }
            }
         }

         if (maxRow == -1) {
            return false;
         } else {
            int recipeHeight = maxRow - minRow + 1;
            int recipeWidth = maxCol - minCol + 1;

            for (int offsetRow = 0; offsetRow <= 5 - recipeHeight; offsetRow++) {
               for (int offsetCol = 0; offsetCol <= 5 - recipeWidth; offsetCol++) {
                  if (this.matchesAt(pContainer, offsetRow, offsetCol, minRow, minCol, recipeHeight, recipeWidth)) {
                     return true;
                  }
               }
            }

            return false;
         }
      }
   }

   private boolean matchesAt(Container container, int offsetRow, int offsetCol, int minRow, int minCol, int recipeHeight, int recipeWidth) {
      for (int row = 0; row < 5; row++) {
         for (int col = 0; col < 5; col++) {
            ItemStack stack = container.getItem(row * 5 + col);
            boolean inBounds = row >= offsetRow && row < offsetRow + recipeHeight && col >= offsetCol && col < offsetCol + recipeWidth;
            if (inBounds) {
               int recipeRow = row - offsetRow + minRow;
               int recipeCol = col - offsetCol + minCol;
               Ingredient ing = (Ingredient)this.ingredients.get(recipeRow * 5 + recipeCol);
               if (!ing.test(stack)) {
                  return false;
               }
            } else if (!stack.isEmpty()) {
               return false;
            }
         }
      }

      return true;
   }

   public ItemStack assemble(Container pContainer, RegistryAccess pRegistryAccess) {
      return this.result.copy();
   }

   public NonNullList<ItemStack> getRemainingItems(Container pContainer) {
      NonNullList<ItemStack> remainingItems = NonNullList.withSize(pContainer.getContainerSize(), ItemStack.EMPTY);

      for (int i = 0; i < remainingItems.size(); i++) {
         ItemStack stack = pContainer.getItem(i);
         if (stack.hasCraftingRemainingItem()) {
            remainingItems.set(i, stack.getCraftingRemainingItem());
         } else if (!stack.isEmpty() && !stack.isEdible()) {
            remainingItems.set(i, stack.copyWithCount(stack.getCount() - 1));
         }
      }

      return remainingItems;
   }

   public boolean canCraftInDimensions(int pWidth, int pHeight) {
      return pWidth == this.width && pHeight == this.height;
   }

   public ItemStack getResultItem(RegistryAccess pRegistryAccess) {
      return this.result.copy();
   }

   public ResourceLocation getId() {
      return this.id;
   }

   public RecipeSerializer<?> getSerializer() {
      return FoundryRecipe.Serializer.INSTANCE;
   }

   public RecipeType<?> getType() {
      return (RecipeType<?>)ModBlocks.FOUNDRY_RECIPE_TYPE.get();
   }

   public NonNullList<Ingredient> getIngredients() {
      return this.ingredients;
   }

   public static class Serializer implements RecipeSerializer<FoundryRecipe> {
      public static final FoundryRecipe.Serializer INSTANCE = new FoundryRecipe.Serializer();

      public FoundryRecipe fromJson(ResourceLocation pRecipeId, JsonObject pJson) {
         String categoryString = GsonHelper.getAsString(pJson, "category", "misc");

         CraftingBookCategory category = switch (categoryString) {
            case "building" -> CraftingBookCategory.BUILDING;
            case "redstone" -> CraftingBookCategory.REDSTONE;
            case "misc" -> CraftingBookCategory.MISC;
            default -> CraftingBookCategory.MISC;
         };
         Map<String, Ingredient> keyMap = new HashMap<>();
         JsonObject keyJson = GsonHelper.getAsJsonObject(pJson, "key");

         for (Entry<String, JsonElement> entry : keyJson.entrySet()) {
            String keyString = entry.getKey();
            if (keyString.length() != 1) {
               throw new JsonParseException("Invalid key entry '" + keyString + "' - key must be a single character.");
            }

            keyMap.put(keyString, Ingredient.fromJson(entry.getValue()));
         }

         NonNullList<Ingredient> ingredients = NonNullList.withSize(25, Ingredient.EMPTY);
         JsonArray patternJson = GsonHelper.getAsJsonArray(pJson, "pattern");
         if (patternJson.size() != 5) {
            throw new JsonParseException("Invalid pattern: expected 5 rows, got " + patternJson.size());
         } else {
            int index = 0;

            for (JsonElement element : patternJson) {
               String rowString = element.getAsString();
               if (rowString.length() != 5) {
                  throw new JsonParseException("Invalid pattern: expected 5 characters in row, got " + rowString.length());
               }

               for (char character : rowString.toCharArray()) {
                  String charString = String.valueOf(character);
                  if (charString.equals(" ")) {
                     ingredients.set(index, Ingredient.EMPTY);
                  } else {
                     Ingredient ingredient = keyMap.get(charString);
                     if (ingredient == null) {
                        throw new JsonParseException("Pattern references symbol '" + character + "' but it's not defined in the key.");
                     }

                     ingredients.set(index, ingredient);
                  }

                  index++;
               }
            }

            ItemStack output = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(pJson, "result"));
            return new FoundryRecipe(pRecipeId, output, ingredients, category);
         }
      }

      public FoundryRecipe fromNetwork(ResourceLocation pRecipeId, FriendlyByteBuf pBuffer) {
         CraftingBookCategory category = (CraftingBookCategory)pBuffer.readEnum(CraftingBookCategory.class);
         NonNullList<Ingredient> ingredients = NonNullList.withSize(pBuffer.readVarInt(), Ingredient.EMPTY);

         for (int i = 0; i < ingredients.size(); i++) {
            ingredients.set(i, Ingredient.fromNetwork(pBuffer));
         }

         ItemStack output = pBuffer.readItem();
         return new FoundryRecipe(pRecipeId, output, ingredients, category);
      }

      public void toNetwork(FriendlyByteBuf pBuffer, FoundryRecipe pRecipe) {
         pBuffer.writeEnum(pRecipe.category);
         pBuffer.writeVarInt(pRecipe.ingredients.size());

         for (Ingredient ingredient : pRecipe.ingredients) {
            ingredient.toNetwork(pBuffer);
         }

         pBuffer.writeItem(pRecipe.result);
      }
   }
}
