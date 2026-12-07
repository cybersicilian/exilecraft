package com.cybersicilian.exile_core.ui.client.creative;

import com.cybersicilian.exile.rules.text.TextIndex;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.searchtree.SearchTree;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * One creative tab's search, in place of vanilla's trees (CreativeIndexMixin). Vanilla indexed every line of every
 * item's tooltip in suffix arrays: in the full pack that ran every tooltip handler of 400 mods over ~60,000 items and
 * held about 0.6 GB at once (a full GC when creative first opened, docs/memory-budget.md), and a search typed before it
 * finished froze the game until it did. This keeps one short plain string per item (its name, its id's path, a book's
 * enchantments) and scans them on each keystroke, which takes a few milliseconds.
 * <p>
 * Same queries as vanilla: words find names (every word, any order, accents ignored, as the Ledger's search does);
 * {@code ns:path} finds ids by namespace and path; on the tag index ({@code #} in the search box) a word finds tag paths
 * and {@code ns:path} tag ids. Results keep the tab's order.
 */
public final class CreativeIndex implements SearchTree<ItemStack> {
    private final List<ItemStack> items;
    /** The names, or null for the tag index. */
    @Nullable private final TextIndex<ItemStack> names;
    /** Each item's id (name index) or its tags (tag index). */
    private final ResourceLocation[][] keys;

    private CreativeIndex(List<ItemStack> items, @Nullable TextIndex<ItemStack> names, Function<ItemStack, ResourceLocation[]> keys) {
        this.items = items;
        this.names = names;
        this.keys = new ResourceLocation[items.size()][];
        for (int i = 0; i < this.keys.length; i++) this.keys[i] = keys.apply(items.get(i));
    }

    public static CreativeIndex names(List<ItemStack> items) {
        List<ItemStack> rows = List.copyOf(items);
        return new CreativeIndex(rows, new TextIndex<>(rows, CreativeIndex::words), s -> new ResourceLocation[] {id(s)});
    }

    public static CreativeIndex tags(List<ItemStack> items) {
        List<ItemStack> rows = List.copyOf(items);
        return new CreativeIndex(rows, null, s -> s.getTags().map(TagKey::location).toArray(ResourceLocation[]::new));
    }

    @Override
    public List<ItemStack> search(String query) {
        int colon = query.indexOf(':');
        if (colon >= 0) return byKey(query.substring(0, colon).trim(), query.substring(colon + 1).trim());
        return names != null ? names.find(query) : byKey("", query.trim());
    }

    private List<ItemStack> byKey(String namespace, String path) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < keys.length; i++) {
            for (ResourceLocation k : keys[i]) {
                if (k.getNamespace().contains(namespace) && k.getPath().contains(path)) {
                    out.add(items.get(i));
                    break;
                }
            }
        }
        return out;
    }

    private static ResourceLocation id(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()); }

    /** What an item is found by: its name, its id's path, and the enchantments a book holds. */
    private static String words(ItemStack s) {
        StringBuilder b = new StringBuilder(48);
        try {
            b.append(s.getHoverName().getString());
            ItemEnchantments book = s.get(DataComponents.STORED_ENCHANTMENTS);
            if (book != null) for (Holder<Enchantment> e : book.keySet()) b.append(' ').append(e.value().description().getString());
        } catch (RuntimeException ignored) {
            // A broken name still leaves the item findable by its id.
        }
        return b.append(' ').append(id(s).getPath()).toString();
    }
}
