package com.cybersicilian.exile.compat.emi;

import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.ListEmiIngredient;
import dev.emi.emi.api.stack.TagEmiIngredient;
import dev.emi.emi.runtime.EmiTagKey;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One list of EMI stacks per tag, shared by every recipe that shows the tag (#1358, #1263).
 *
 * <p>EMI builds a fresh list of fresh {@code ItemEmiStack}s for the whole tag each time a recipe ingredient resolves to a
 * tag ({@code EmiTags.getValues}, called from every {@code TagEmiIngredient}). With Every Compat's woods in
 * {@code #minecraft:planks}, {@code #minecraft:logs} and the like, that was 6.26 million stacks (300 MB, the largest
 * single class in the 30 Nov in-world histogram after {@code byte[]}). The values of a tag are the same for every recipe,
 * so the first list is kept per tag and handed to the rest; EMI's reload clears it.
 *
 * <p>The stacks are mutable, so a caller that marks a tag's stacks for one recipe would mark them in every recipe. Two
 * places do that to tags in this pack, both in EMI itself: the damaged-tool remainders of the world-interaction recipes
 * ({@code VanillaPlugin.damagedTool}) and the "not consumed" mark on world-interaction catalysts. Those get their own
 * copies ({@link #unshare}). AE2's inscriber, Botania's runic altar and Ars Nouveau's imbuement also mark stacks, but
 * only of single items, which EMI already copies rather than sharing a tag's list.
 */
public final class SharedTagStacks {
    private static final Map<EmiTagKey<?>, List<EmiStack>> VALUES = new ConcurrentHashMap<>();

    private SharedTagStacks() {
    }

    /** The shared stacks of a tag, or null when none are kept yet. */
    public static List<EmiStack> get(EmiTagKey<?> key) {
        return VALUES.get(key);
    }

    /** Keeps the stacks EMI built for a tag; the first list kept for a tag wins. */
    public static List<EmiStack> keep(EmiTagKey<?> key, List<EmiStack> stacks) {
        if (stacks.isEmpty()) {
            return stacks;
        }
        List<EmiStack> kept = VALUES.putIfAbsent(key, stacks);
        return kept == null ? stacks : kept;
    }

    /** Drops every kept list; EMI's tag reload calls this before it recomputes the tags. */
    public static void clear() {
        VALUES.clear();
    }

    /** The ingredient with stacks of its own, safe to mark for one recipe; plain stacks are returned as they are. */
    public static EmiIngredient unshare(EmiIngredient ingredient) {
        if (ingredient instanceof TagEmiIngredient tag) {
            List<EmiStack> copies = tag.getEmiStacks().stream().map(EmiStack::copy).toList();
            return new TagEmiIngredient(tag.key, copies, tag.getAmount()).setChance(tag.getChance());
        }
        if (ingredient instanceof ListEmiIngredient list) {
            List<EmiIngredient> parts = list.getIngredients().stream().map(SharedTagStacks::unshare).toList();
            return new ListEmiIngredient(parts, list.getAmount()).setChance(list.getChance());
        }
        return ingredient;
    }
}
