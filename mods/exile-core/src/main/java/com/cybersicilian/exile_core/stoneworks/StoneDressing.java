package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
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
import org.jetbrains.annotations.Nullable;

/**
 * What the stoneworks yard makes of a block (#2358): the crusher bed first dresses rubble back to the stone it broke
 * from (the definition's {@code properties.stoneworks.rubble} map, data: cobblestone to stone), then the saw cuts it by
 * the pack's own stonecutting recipes (the mason table's, docs/progression/ledger vanilla.csv), picking the one full
 * block of the yard's {@link Form}: bricks, polished or tiles. No recipe of the yard's own: a stone the mason table
 * can't dress, the yard can't either, and a new palette joins both at once.
 *
 * <p>The stone ladder's lower rungs cut by the same rules (#2335): the chisel on the mason table dresses a block by
 * {@link #cut} into a {@link Face}, rubble first dressed by the yard's map ({@link #rough}); the crank stone saw cuts
 * slabs and tiles by {@link #slabs} and {@link #cut}.
 */
public final class StoneDressing {
    /** What the yard is set to make; its words are matched in the result's id. */
    enum Form {
        BRICKS("brick"), POLISHED("polished"), TILES("tile");

        final String word;

        Form(String word) { this.word = word; }

        static Form of(int option) { return values()[Math.floorMod(option, values().length)]; }
    }

    /** What the chisel dresses a block's face into on the mason table; its word is matched in the result's id. */
    public enum Face {
        ASHLAR("polished"), BRICK("brick"), CARVED("chiseled");

        public final String word;

        Face(String word) { this.word = word; }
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
        return cut(level, dressed(definition, in), form.word);
    }

    /** The stone a block is dressed from by hand: rubble by the yard's own map (one map for every rung), else itself. */
    public static ItemStack rough(ItemStack in) {
        return dressed(StoneYard.ID, in);
    }

    /**
     * The one full block of {@code stone} whose id holds {@code word} (the plainest: polished_blackstone before
     * polished_blackstone_bricks), by the stonecutting recipes; empty when none is, or {@code stone} is that already.
     * Chiseled blocks count only when {@code word} asks for them.
     */
    public static ItemStack cut(Level level, ItemStack stone, String word) {
        if (stone.isEmpty() || path(stone).contains(word)) return ItemStack.EMPTY;   // already dressed this way
        ItemStack best = ItemStack.EMPTY;
        for (ItemStack out : cuts(level, stone)) {
            if (out.getCount() != 1 || !isBlock(out, word) || !path(out).contains(word)) continue;
            if (best.isEmpty() || path(out).length() < path(best).length()) best = out.copy();
        }
        return best;
    }

    /** Whether any stonecutting recipe takes {@code stone} (a cheap guess the client can make, #2681). */
    public static boolean hasCuts(Level level, ItemStack stone) {
        return !cuts(level, stone).isEmpty();
    }

    /** The slabs one block of {@code stone} cuts into (two, by the stonecutting recipe), or empty when it has none. */
    public static ItemStack slabs(Level level, ItemStack stone) {
        ItemStack best = ItemStack.EMPTY;
        for (ItemStack out : cuts(level, stone)) {
            String p = path(out);
            if (!p.endsWith("_slab")) continue;
            if (best.isEmpty() || p.length() < path(best).length()) best = out.copy();
        }
        return best;
    }

    /** The first face {@code in} dresses to on the mason table, from {@code after} on, or null when it dresses to none. */
    public static @Nullable Face face(Level level, ItemStack in, @Nullable Face after) {
        Face[] all = Face.values();
        int from = after == null ? 0 : after.ordinal() + 1;
        for (int i = 0; i < all.length; i++) {
            Face f = all[(from + i) % all.length];
            if (!cut(level, rough(in), f.word).isEmpty()) return f;
        }
        return null;
    }

    private static List<ItemStack> cuts(Level level, ItemStack stone) {
        List<ItemStack> out = new ArrayList<>();
        if (stone.isEmpty()) return out;
        SingleRecipeInput in = new SingleRecipeInput(stone.copyWithCount(1));
        for (RecipeHolder<StonecutterRecipe> r : level.getRecipeManager().getRecipesFor(RecipeType.STONECUTTING, in, level)) {
            out.add(r.value().getResultItem(level.registryAccess()));
        }
        return out;
    }

    /** The first form other than {@code form} that this block can be cut to, if any (the hatch's why: set the yard). */
    static Optional<Form> otherForm(Level level, ResourceLocation definition, ItemStack in, Form form) {
        for (Form f : Form.values()) if (f != form && !product(level, definition, in, f).isEmpty()) return Optional.of(f);
        return Optional.empty();
    }

    private static boolean isBlock(ItemStack s, String word) {
        if (!(s.getItem() instanceof BlockItem)) return false;
        String p = path(s);
        for (String n : NOT_BLOCKS) if (p.contains(n) && !n.equals(word)) return false;
        return true;
    }

    private static String path(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath(); }
}
