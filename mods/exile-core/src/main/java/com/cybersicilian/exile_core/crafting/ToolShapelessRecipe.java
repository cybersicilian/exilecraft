package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.neoforged.neoforge.common.CommonHooks;

/**
 * {@code exile_core:tool_shapeless} (#2334, design-calls-processing.md call 4): a shapeless recipe whose craft tools
 * (item tag {@code exile_core:tools}) come back worn by one instead of used up, GregTech's crafting tools. It works in
 * every grid that asks a recipe for its remainders (the hand grid, the stumps and benches, Create's crafter, AE2), with
 * no mixin. The wear goes through the item's own damage ({@link ItemStack#hurtAndBreak}), so a Tinkers tool breaks to
 * a broken tool rather than vanishing; with no crafting player to hand (an automated crafter) the stack's damage simply
 * rises, and a plain tool worn through is gone. The JSON is a shapeless recipe's: group, category, ingredients, result.
 */
public class ToolShapelessRecipe extends ShapelessRecipe {
    /** The craft tools: handed back worn, never consumed. */
    public static final TagKey<Item> TOOLS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tools"));

    public ToolShapelessRecipe(String group, CraftingBookCategory category, ItemStack result, NonNullList<Ingredient> ingredients) {
        super(group, category, result, ingredients);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> out = super.getRemainingItems(input);
        for (int i = 0; i < input.size(); i++) {
            ItemStack in = input.getItem(i);
            if (in.is(TOOLS)) out.set(i, worn(in));
        }
        return out;
    }

    /** A copy of the tool one use more worn; empty when that wears a plain tool through. */
    public static ItemStack worn(ItemStack tool) {
        ItemStack copy = tool.copyWithCount(1);
        if (!copy.isDamageableItem()) return copy;
        if (CommonHooks.getCraftingPlayer() instanceof ServerPlayer p && p.level() instanceof ServerLevel level) {
            copy.hurtAndBreak(1, level, p, item -> {});
            return copy;
        }
        copy.setDamageValue(copy.getDamageValue() + 1);
        return copy.getDamageValue() >= copy.getMaxDamage() ? ItemStack.EMPTY : copy;
    }

    @Override
    public RecipeSerializer<?> getSerializer() { return CraftingRegistry.TOOL_SHAPELESS.get(); }

    public static final class Serializer implements RecipeSerializer<ToolShapelessRecipe> {
        private static final MapCodec<ToolShapelessRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(ShapelessRecipe::getGroup),
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(ShapelessRecipe::category),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.getResultItem(null)),
                Ingredient.CODEC_NONEMPTY.listOf().fieldOf("ingredients").flatXmap(list -> {
                    if (list.isEmpty()) return DataResult.error(() -> "No ingredients for a tool_shapeless recipe");
                    if (list.size() > GridShapedRecipe.MAX * GridShapedRecipe.MAX) return DataResult.error(() -> "Too many ingredients");
                    return DataResult.success(NonNullList.of(Ingredient.EMPTY, list.toArray(Ingredient[]::new)));
                }, DataResult::success).forGetter(ShapelessRecipe::getIngredients)
        ).apply(i, ToolShapelessRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, ToolShapelessRecipe> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, ShapelessRecipe::getGroup,
                CraftingBookCategory.STREAM_CODEC, ShapelessRecipe::category,
                ItemStack.STREAM_CODEC, r -> r.getResultItem(null),
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()).map(
                        list -> NonNullList.of(Ingredient.EMPTY, list.toArray(Ingredient[]::new)), list -> list),
                ShapelessRecipe::getIngredients,
                ToolShapelessRecipe::new);

        @Override
        public MapCodec<ToolShapelessRecipe> codec() { return CODEC; }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ToolShapelessRecipe> streamCodec() { return STREAM_CODEC; }
    }
}
