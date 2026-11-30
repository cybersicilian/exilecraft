package com.cybersicilian.exile_core.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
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
public final class GridShapedRecipe extends ShapedRecipe {
    public static final int MAX = com.cybersicilian.exile.rules.CraftGrid.MAX;

    public GridShapedRecipe(String group, CraftingBookCategory category, ShapedRecipePattern pattern, ItemStack result,
                            boolean showNotification) {
        super(group, category, pattern, result, showNotification);
    }

    @Override
    public RecipeSerializer<?> getSerializer() { return CraftingRegistry.GRID_SHAPED.get(); }

    public static final class Serializer implements RecipeSerializer<GridShapedRecipe> {
        private static final MapCodec<GridShapedRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(ShapedRecipe::getGroup),
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(ShapedRecipe::category),
                ShapedRecipePattern.MAP_CODEC.forGetter(r -> r.pattern),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.getResultItem(null)),
                Codec.BOOL.optionalFieldOf("show_notification", true).forGetter(ShapedRecipe::showNotification)
        ).apply(i, GridShapedRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, GridShapedRecipe> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, ShapedRecipe::getGroup,
                CraftingBookCategory.STREAM_CODEC, ShapedRecipe::category,
                ShapedRecipePattern.STREAM_CODEC, r -> r.pattern,
                ItemStack.STREAM_CODEC, r -> r.getResultItem(null),
                ByteBufCodecs.BOOL, ShapedRecipe::showNotification,
                GridShapedRecipe::new);

        @Override
        public MapCodec<GridShapedRecipe> codec() { return CODEC; }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, GridShapedRecipe> streamCodec() { return STREAM_CODEC; }
    }
}
