package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.Level;

/**
 * What the stoneworks yard makes of a block (#2358): the crusher bed first dresses rubble back to the stone it broke
 * from (the definition's {@code properties.stoneworks.rubble} map, data: cobblestone to stone), then the saw cuts it by
 * the pack's own stonecutting recipes (the mason table's, docs/progression/ledger vanilla.csv), picking the one full
 * block of the yard's {@link Form}: bricks, polished or tiles. No recipe of the yard's own: a stone the mason table
 * can't dress, the yard can't either, and a new palette joins both at once.
 */
final class StoneDressing {
    /** What the yard is set to make; its words are matched in the result's id. */
    enum Form {
        BRICKS("brick"), POLISHED("polished"), TILES("tile");

        final String word;

        Form(String word) { this.word = word; }

        static Form of(int option) { return values()[Math.floorMod(option, values().length)]; }
    }

    /** Shapes that are not plain building stone (a slab is half a block, a wall a fence, chiseled a feature). */
    private static final String[] NOT_BLOCKS = {"slab", "stairs", "wall", "button", "pressure_plate", "chiseled", "cracked"};

    private StoneDressing() {}

    /** The stone a block is cut from: rubble dressed by the definition's map, anything else as it is. */
    static ItemStack dressed(ResourceLocation definition, ItemStack in) {
        Optional<JsonObject> rubble = MultiblockTable.INSTANCE.get(definition)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "stoneworks", new JsonObject()))
                .map(o -> GsonHelper.getAsJsonObject(o, "rubble", new JsonObject()));
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(in.getItem());
        if (rubble.isPresent()) for (Map.Entry<String, JsonElement> e : rubble.get().entrySet()) {
            if (!e.getKey().equals(id.toString())) continue;
            Item to = BuiltInRegistries.ITEM.get(ResourceLocation.parse(e.getValue().getAsString()));
            return to == Items.AIR ? in.copyWithCount(1) : new ItemStack(to);
        }
        return in.copyWithCount(1);
    }

    /** The building stone one block of {@code in} becomes as {@code form}, or empty when none is cut from it. */
    static ItemStack product(Level level, ResourceLocation definition, ItemStack in, Form form) {
        if (in.isEmpty()) return ItemStack.EMPTY;
        ItemStack stone = dressed(definition, in);
        if (path(stone).contains(form.word)) return ItemStack.EMPTY;   // already dressed this way: nothing to do
        ItemStack best = ItemStack.EMPTY;   // the plainest match: polished_blackstone before polished_blackstone_bricks
        for (RecipeHolder<StonecutterRecipe> r : level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING, new SingleRecipeInput(stone), level)) {
            ItemStack out = r.value().getResultItem(level.registryAccess());
            if (out.getCount() != 1 || !isBlock(out) || !path(out).contains(form.word)) continue;
            if (best.isEmpty() || path(out).length() < path(best).length()) best = out.copy();
        }
        return best;
    }

    /** The first form other than {@code form} that this block can be cut to, if any (the hatch's why: set the yard). */
    static Optional<Form> otherForm(Level level, ResourceLocation definition, ItemStack in, Form form) {
        for (Form f : Form.values()) if (f != form && !product(level, definition, in, f).isEmpty()) return Optional.of(f);
        return Optional.empty();
    }

    private static boolean isBlock(ItemStack s) {
        if (!(s.getItem() instanceof BlockItem)) return false;
        String p = path(s);
        for (String n : NOT_BLOCKS) if (p.contains(n)) return false;
        return true;
    }

    private static String path(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath(); }
}
