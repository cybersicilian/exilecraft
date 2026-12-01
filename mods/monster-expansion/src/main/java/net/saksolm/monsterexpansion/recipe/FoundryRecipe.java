package net.saksolm.monsterexpansion.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.block.ModBlocks;

/**
 * Upstream's 5x5 shaped foundry recipe. On 1.21.1 the recipe id lives on the RecipeHolder, the input is a
 * {@link FoundryInput} (the whole 5x5 grid, untrimmed), and the JSON format is unchanged: category, key, pattern,
 * result (result now uses 1.21's "id" instead of "item").
 */
public class FoundryRecipe implements Recipe<FoundryInput> {
   private final ItemStack result;
   private final NonNullList<Ingredient> ingredients;
   private final CraftingBookCategory category;
   private final Map<String, Ingredient> key;
   private final List<String> pattern;
   private final int width;
   private final int height;

   public FoundryRecipe(ItemStack result, NonNullList<Ingredient> ingredients, CraftingBookCategory category, Map<String, Ingredient> key, List<String> pattern) {
      this.result = result;
      this.ingredients = ingredients;
      this.category = category;
      this.key = key;
      this.pattern = pattern;
      this.width = 5;
      this.height = 5;
   }

   public boolean matches(FoundryInput pContainer, Level pLevel) {
      if (pContainer.size() != 25) {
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

   private boolean matchesAt(FoundryInput container, int offsetRow, int offsetCol, int minRow, int minCol, int recipeHeight, int recipeWidth) {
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

   public ItemStack assemble(FoundryInput pContainer, HolderLookup.Provider pRegistries) {
      return this.result.copy();
   }

   public NonNullList<ItemStack> getRemainingItems(FoundryInput pContainer) {
      NonNullList<ItemStack> remainingItems = NonNullList.withSize(pContainer.size(), ItemStack.EMPTY);

      for (int i = 0; i < remainingItems.size(); i++) {
         ItemStack stack = pContainer.getItem(i);
         if (stack.hasCraftingRemainingItem()) {
            remainingItems.set(i, stack.getCraftingRemainingItem());
         } else if (!stack.isEmpty() && !stack.has(DataComponents.FOOD)) {
            remainingItems.set(i, stack.copyWithCount(stack.getCount() - 1));
         }
      }

      return remainingItems;
   }

   public boolean canCraftInDimensions(int pWidth, int pHeight) {
      return pWidth == this.width && pHeight == this.height;
   }

   public ItemStack getResultItem(HolderLookup.Provider pRegistries) {
      return this.result.copy();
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

   private static CraftingBookCategory category(String name) {
      return switch (name) {
         case "building" -> CraftingBookCategory.BUILDING;
         case "redstone" -> CraftingBookCategory.REDSTONE;
         default -> CraftingBookCategory.MISC;
      };
   }

   private static DataResult<FoundryRecipe> build(String categoryName, Map<String, Ingredient> key, List<String> pattern, ItemStack result) {
      for (String symbol : key.keySet()) {
         if (symbol.length() != 1) {
            return DataResult.error(() -> "Invalid key entry '" + symbol + "' - key must be a single character.");
         }
      }
      if (pattern.size() != 5) {
         return DataResult.error(() -> "Invalid pattern: expected 5 rows, got " + pattern.size());
      }
      NonNullList<Ingredient> ingredients = NonNullList.withSize(25, Ingredient.EMPTY);
      int index = 0;
      for (String row : pattern) {
         if (row.length() != 5) {
            return DataResult.error(() -> "Invalid pattern: expected 5 characters in row, got " + row.length());
         }
         for (char character : row.toCharArray()) {
            String symbol = String.valueOf(character);
            if (!symbol.equals(" ")) {
               Ingredient ingredient = key.get(symbol);
               if (ingredient == null) {
                  return DataResult.error(() -> "Pattern references symbol '" + character + "' but it's not defined in the key.");
               }
               ingredients.set(index, ingredient);
            }
            index++;
         }
      }
      return DataResult.success(new FoundryRecipe(result, ingredients, category(categoryName), key, pattern));
   }

   public static class Serializer implements RecipeSerializer<FoundryRecipe> {
      public static final FoundryRecipe.Serializer INSTANCE = new FoundryRecipe.Serializer();
      private static final MapCodec<FoundryRecipe> CODEC = RecordCodecBuilder.<RawRecipe>mapCodec(
            instance -> instance.group(
                  Codec.STRING.optionalFieldOf("category", "misc").forGetter(RawRecipe::category),
                  Codec.unboundedMap(Codec.STRING, Ingredient.CODEC_NONEMPTY).fieldOf("key").forGetter(RawRecipe::key),
                  Codec.STRING.listOf().fieldOf("pattern").forGetter(RawRecipe::pattern),
                  ItemStack.STRICT_CODEC.fieldOf("result").forGetter(RawRecipe::result)
               )
               .apply(instance, RawRecipe::new)
         )
         .flatXmap(
            raw -> FoundryRecipe.build(raw.category(), raw.key(), raw.pattern(), raw.result()),
            recipe -> DataResult.success(new RawRecipe(recipe.category.getSerializedName(), recipe.key, recipe.pattern, recipe.result))
         );
      private static final StreamCodec<RegistryFriendlyByteBuf, FoundryRecipe> STREAM_CODEC = StreamCodec.of(
         FoundryRecipe.Serializer::toNetwork, FoundryRecipe.Serializer::fromNetwork
      );

      @Override
      public MapCodec<FoundryRecipe> codec() {
         return CODEC;
      }

      @Override
      public StreamCodec<RegistryFriendlyByteBuf, FoundryRecipe> streamCodec() {
         return STREAM_CODEC;
      }

      private static FoundryRecipe fromNetwork(RegistryFriendlyByteBuf pBuffer) {
         CraftingBookCategory category = pBuffer.readEnum(CraftingBookCategory.class);
         NonNullList<Ingredient> ingredients = NonNullList.withSize(pBuffer.readVarInt(), Ingredient.EMPTY);

         for (int i = 0; i < ingredients.size(); i++) {
            ingredients.set(i, Ingredient.CONTENTS_STREAM_CODEC.decode(pBuffer));
         }

         ItemStack output = ItemStack.STREAM_CODEC.decode(pBuffer);
         return new FoundryRecipe(output, ingredients, category, Map.of(), List.of());
      }

      private static void toNetwork(RegistryFriendlyByteBuf pBuffer, FoundryRecipe pRecipe) {
         pBuffer.writeEnum(pRecipe.category);
         pBuffer.writeVarInt(pRecipe.ingredients.size());

         for (Ingredient ingredient : pRecipe.ingredients) {
            Ingredient.CONTENTS_STREAM_CODEC.encode(pBuffer, ingredient);
         }

         ItemStack.STREAM_CODEC.encode(pBuffer, pRecipe.result);
      }
   }

   private record RawRecipe(String category, Map<String, Ingredient> key, List<String> pattern, ItemStack result) {
   }
}
