package com.cybersicilian.exile_core.api;

import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Common-side descriptions of supported actions, independent of the player's current target or perks.
 * Implement Tool for intrinsic uses. For contextual uses register the gameplay predicate during
 * common setup on both sides. Predicates run on hover and must be cheap, pure and client-safe.
 * Packs can label other supported items with #exile_core:offhand_tools. This grants no abilities.
 */
public final class OffhandUse {
    private OffhandUse() {}

    public interface Tool {
        default String offhandNote() { return GENERIC; }
    }

    private static final String GENERIC = "exile_core.ledger.offhand.generic";
    private static final TagKey<Item> TOOLS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("exile_core", "offhand_tools"));
    private record Rule(String key, Predicate<ItemStack> matches) {}
    private static final CopyOnWriteArrayList<Rule> RULES = new CopyOnWriteArrayList<>();

    public static void register(String translationKey, Predicate<ItemStack> matches) {
        RULES.add(new Rule(translationKey, matches));
    }

    public static Set<String> notes(ItemStack stack) {
        if (stack.isEmpty()) return Set.of();
        Set<String> keys = new TreeSet<>();
        if (stack.getItem() instanceof Tool tool) keys.add(tool.offhandNote());
        for (Rule rule : RULES) if (rule.matches.test(stack)) keys.add(rule.key);
        if (keys.size() > 1) keys.remove(GENERIC);
        if (keys.isEmpty() && stack.is(TOOLS)) keys.add(GENERIC);
        return keys;
    }
}
