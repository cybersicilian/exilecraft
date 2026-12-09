package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.RackPayloads;
import com.cybersicilian.exile_core.crafting.RecipeRack;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * The hovered recipe card, ghosted on its stump's grid (#170): where {@link RecipeRack#layout} would lay each
 * ingredient, the card's kind (or the ingredient's first item) shows small and faded until the card is picked.
 */
final class StumpGhost {
    private StumpGhost() {}

    @Nullable private static BlockPos at;
    @Nullable private static Shown shown;
    private static int size;   // the ghosted stump's grid side (stumps vary in size)
    private static ItemStack[] cells = new ItemStack[0];

    private record Shown(ResourceLocation recipe, Item kind) {}

    /** Shows this card on the stump at {@code pos}, or clears the ghost when {@code card} is null. */
    static void show(BlockPos pos, @Nullable RackPayloads.Card card) {
        if (card == null) { clear(); return; }
        Shown key = new Shown(card.recipe(), card.kind());
        if (key.equals(shown) && pos.equals(at)) return;
        clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity stump)) return;
        var holder = mc.level.getRecipeManager().byKey(card.recipe()).orElse(null);
        if (holder == null || !(holder.value() instanceof CraftingRecipe recipe)) return;
        List<int[]> layout = RecipeRack.layout(recipe, stump);
        List<Ingredient> ings = RecipeRack.ingredients(recipe);
        if (layout == null || layout.size() < ings.size()) return;
        int side = stump.size();
        ItemStack[] out = new ItemStack[side * side];
        Arrays.fill(out, ItemStack.EMPTY);
        for (int k = 0; k < ings.size(); k++) {
            if (layout.get(k)[0] < 0) continue;   // a tray station standing in for itself
            Ingredient ing = ings.get(k);
            ItemStack[] options = ing.getItems();
            ItemStack shownItem = card.kind() != Items.AIR && ing.test(new ItemStack(card.kind())) ? new ItemStack(card.kind())
                    : options.length > 0 ? options[0].copyWithCount(1) : ItemStack.EMPTY;
            out[layout.get(k)[0] * side + layout.get(k)[1]] = shownItem;
        }
        at = pos.immutable();
        shown = key;
        size = side;
        cells = out;
    }

    static void clear() {
        at = null;
        shown = null;
        cells = new ItemStack[0];
        size = 0;
    }

    /** The ghosted item on this stump's cell, or empty. */
    static ItemStack at(BlockPos pos, int row, int col) {
        return pos.equals(at) && row < size && col < size && cells.length == size * size ? cells[row * size + col]
                : ItemStack.EMPTY;
    }
}
