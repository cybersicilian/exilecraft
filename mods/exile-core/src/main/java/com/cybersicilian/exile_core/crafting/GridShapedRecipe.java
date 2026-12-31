package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.CraftGrid;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

/**
 * {@code exile_core:shaped}: a shaped crafting recipe up to 6x6 (design: Crafting, The grid, "recipes grow with the
 * rings"). Its JSON is vanilla's {@code minecraft:crafting_shaped} with this type; NeoForge's pattern size limit is
 * raised to {@link #MAX} at load ({@link CraftingRegistry}). It is a {@link ShapedRecipe} of the crafting type, so
 * every grid station matches, lays out and batches it like any other; a recipe's ring (its longer side) sends it to a
 * station big enough ({@link StationAssignments}, {@link StationKind#forRing}). A vanilla 3x3 menu never matches one
 * bigger than 3x3. Create's mechanical crafters make the same shapes from their own recipe files.
 */
public class GridShapedRecipe extends ShapedRecipe {
    public static final int MAX = CraftGrid.MAX;

    /** Only fixed-output hand assemblies. Custom serializers can transform ingredients or compute a result. */
    public static boolean expanded(Recipe<?> recipe) {
        return recipe.getClass() == GridShapedRecipe.class
                && !recipe.canCraftInDimensions(CraftGrid.HAND_MAX, CraftGrid.HAND_MAX)
                && recipe.canCraftInDimensions(MAX, MAX);
    }

    public GridShapedRecipe(String group, CraftingBookCategory category, ShapedRecipePattern pattern, ItemStack result,
                            boolean showNotification) {
        super(group, category, pattern, result, showNotification);
    }

    @Override
    public RecipeSerializer<?> getSerializer() { return CraftingRegistry.GRID_SHAPED.get(); }

    /** How a serializer makes its recipe from the shaped fields: {@code GridShapedRecipe::new} or a subclass's constructor. */
    @FunctionalInterface
    public interface Factory<R extends GridShapedRecipe> {
        R make(String group, CraftingBookCategory category, ShapedRecipePattern pattern, ItemStack result, boolean showNotification);
    }

    /** The shaped JSON (vanilla's {@code minecraft:crafting_shaped} fields) for {@code R}, made by {@code factory}. */
    public static final class Serializer<R extends GridShapedRecipe> implements RecipeSerializer<R> {
        private final MapCodec<R> codec;
        private final StreamCodec<RegistryFriendlyByteBuf, R> streamCodec;

        public Serializer(Factory<R> factory) {
            codec = RecordCodecBuilder.mapCodec(i -> i.group(
                    Codec.STRING.optionalFieldOf("group", "").forGetter(ShapedRecipe::getGroup),
                    CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(ShapedRecipe::category),
                    ShapedRecipePattern.MAP_CODEC.forGetter(r -> r.pattern),
                    ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.getResultItem(null)),
                    Codec.BOOL.optionalFieldOf("show_notification", true).forGetter(ShapedRecipe::showNotification)
            ).apply(i, factory::make));
            streamCodec = StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, ShapedRecipe::getGroup,
                    CraftingBookCategory.STREAM_CODEC, ShapedRecipe::category,
                    ShapedRecipePattern.STREAM_CODEC, r -> r.pattern,
                    ItemStack.STREAM_CODEC, r -> r.getResultItem(null),
                    ByteBufCodecs.BOOL, ShapedRecipe::showNotification,
                    factory::make);
        }

        @Override
        public MapCodec<R> codec() { return codec; }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, R> streamCodec() { return streamCodec; }
    }
}
