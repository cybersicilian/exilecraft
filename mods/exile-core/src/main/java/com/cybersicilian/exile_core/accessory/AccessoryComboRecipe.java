package com.cybersicilian.exile_core.accessory;

import com.cybersicilian.exile.rules.accessory.ComboMatch;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * A combination (design: Accessories, Combining; like Terraria's): two or more finished accessories and a cost become
 * one accessory that fills one slot and does everything its parts did. A crafting recipe, so it is worked wherever
 * crafting is (the crafting stump's grid) and shows in recipe viewers; shapeless.
 *
 * <p>{@code parts} name what is joined: an item id for a plain accessory, or a combination id for an accessory already
 * combined, so combinations chain. The first part is the host: the result is that accessory, with its own affixes,
 * gems and look, holding the others ({@link Fused}) and named for the combination. {@code cost} is ordinary
 * ingredients, used up: a silver coin, the one combining fee at every act (coins are not tied to the act, Ian
 * 2026-12-01), and a part of the tier the accessories came from.
 *
 * <pre>{@code
 * {"type": "exile_core:accessory_combo", "combo": "exile_core:combo/skyhopper",
 *  "parts": ["artifacts:bunny_hoppers", "artifacts:cloud_in_a_bottle"],
 *  "cost": [{"item": "exile_commons:silver_coin"}, {"tag": "c:plates/brass"}]}
 * }</pre>
 */
public record AccessoryComboRecipe(ResourceLocation combo, List<ResourceLocation> parts, List<Ingredient> cost)
        implements CraftingRecipe {

    public static final MapCodec<AccessoryComboRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("combo").forGetter(AccessoryComboRecipe::combo),
            ResourceLocation.CODEC.listOf(2, 9).fieldOf("parts").forGetter(AccessoryComboRecipe::parts),
            Ingredient.CODEC_NONEMPTY.listOf().optionalFieldOf("cost", List.of()).forGetter(AccessoryComboRecipe::cost)
    ).apply(i, AccessoryComboRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, AccessoryComboRecipe> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, AccessoryComboRecipe::combo,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), AccessoryComboRecipe::parts,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), AccessoryComboRecipe::cost,
            AccessoryComboRecipe::new);

    /** One thing the combination asks for: a part (by what a stack counts as) or a cost. */
    private sealed interface Need permits Part, Cost {
        boolean meets(ItemStack stack);
    }

    private record Part(ResourceLocation id) implements Need {
        public boolean meets(ItemStack stack) { return id.equals(Fused.identity(stack)); }
    }

    private record Cost(Ingredient ingredient) implements Need {
        public boolean meets(ItemStack stack) {
            return !stack.has(AccessoryRegistry.FUSED.get()) && ingredient.test(stack);
        }
    }

    private List<Need> needs() {
        List<Need> out = new ArrayList<>(parts.size() + cost.size());
        parts.forEach(p -> out.add(new Part(p)));
        cost.forEach(c -> out.add(new Cost(c)));
        return out;
    }

    private static List<ItemStack> laidOut(CraftingInput input) {
        return input.items().stream().filter(s -> !s.isEmpty()).toList();
    }

    private int[] assign(List<ItemStack> stacks) {
        return ComboMatch.assign(needs(), stacks, Need::meets);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return assign(laidOut(input)) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        List<ItemStack> stacks = laidOut(input);
        int[] chosen = assign(stacks);
        if (chosen == null) return ItemStack.EMPTY;
        ItemStack hostIn = stacks.get(chosen[0]);
        List<List<ItemStack>> joined = new ArrayList<>();
        for (int p = 1; p < parts.size(); p++) {
            ItemStack s = stacks.get(chosen[p]);
            List<ItemStack> each = new ArrayList<>();
            each.add(Fused.plain(s));
            each.addAll(Fused.partsOf(s));
            joined.add(each);
        }
        return combined(Fused.plain(hostIn), ComboMatch.flatten(Fused.partsOf(hostIn), joined));
    }

    private ItemStack combined(ItemStack host, List<ItemStack> held) {
        host.set(AccessoryRegistry.FUSED.get(), new Fused(combo, held));
        host.set(DataComponents.ITEM_NAME, Fused.name(combo));
        return host;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= parts.size() + cost.size();
    }

    /** For recipe viewers: the host's item holding fresh copies of the other plain parts. */
    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        List<ItemStack> preview = parts.stream()
                .map(id -> BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY)).toList();
        if (preview.get(0).isEmpty()) return ItemStack.EMPTY;
        return combined(preview.get(0).copy(), preview.subList(1, preview.size()));
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> out = NonNullList.create();
        for (ResourceLocation p : parts) {
            out.add(BuiltInRegistries.ITEM.getOptional(p).map(Ingredient::of).orElse(Ingredient.EMPTY));
        }
        out.addAll(cost);
        return out;
    }

    @Override
    public CraftingBookCategory category() { return CraftingBookCategory.MISC; }

    @Override
    public RecipeSerializer<?> getSerializer() { return AccessoryRegistry.COMBO.get(); }

    /** The serializer: {@link #CODEC} on disk, {@link #STREAM_CODEC} on the wire. */
    public static final class Serializer implements RecipeSerializer<AccessoryComboRecipe> {
        @Override
        public MapCodec<AccessoryComboRecipe> codec() { return CODEC; }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, AccessoryComboRecipe> streamCodec() { return STREAM_CODEC; }
    }
}
