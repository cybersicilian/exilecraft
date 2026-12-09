package com.cybersicilian.exile_core.power.beam;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * {@code exile_core:beam}: one item a laser beam crosses becomes {@code result} (design-calls-power-tiers call 3, #1345).
 * The beam's precision verbs, which no other grid has: it cuts or engraves. Blasting needs no recipe of this type (it
 * falls back to blasting and smelting, {@link BeamRecipes#result}). Every item costs the same beam energy
 * ({@code LaserPower.BEAM_WORK_FE}), so a recipe carries no time.
 *
 * <pre>{"type": "exile_core:beam", "verb": "cut", "ingredient": {"tag": "c:silicon"},
 *  "result": {"id": "oritech:silicon_wafer", "count": 2}}</pre>
 */
public record BeamRecipe(Verb verb, Ingredient ingredient, ItemStack result) implements Recipe<SingleRecipeInput> {
    /** What the beam does to the item: the Ledger names it, nothing else reads it. */
    public enum Verb implements StringRepresentable {
        CUT, ENGRAVE;

        public static final Codec<Verb> CODEC = StringRepresentable.fromEnum(Verb::values);
        public static final StreamCodec<ByteBuf, Verb> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Verb::ordinal);

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final MapCodec<BeamRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Verb.CODEC.fieldOf("verb").forGetter(BeamRecipe::verb),
            Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(BeamRecipe::ingredient),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(BeamRecipe::result)).apply(i, BeamRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, BeamRecipe> STREAM_CODEC = StreamCodec.composite(
            Verb.STREAM_CODEC, BeamRecipe::verb,
            Ingredient.CONTENTS_STREAM_CODEC, BeamRecipe::ingredient,
            ItemStack.STREAM_CODEC, BeamRecipe::result,
            BeamRecipe::new);

    @Override
    public boolean matches(SingleRecipeInput input, Level level) { return ingredient.test(input.item()); }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) { return result.copy(); }

    @Override
    public boolean canCraftInDimensions(int width, int height) { return true; }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) { return result; }

    @Override
    public NonNullList<Ingredient> getIngredients() { return NonNullList.of(Ingredient.EMPTY, ingredient); }

    @Override
    public boolean isSpecial() { return true; }   // no recipe book: the Ledger shows it

    @Override
    public RecipeSerializer<?> getSerializer() { return BeamRecipes.SERIALIZER.get(); }

    @Override
    public RecipeType<?> getType() { return BeamRecipes.TYPE.get(); }
}
