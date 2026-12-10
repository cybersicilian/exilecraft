package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.MakeupPath;
import com.cybersicilian.exile.rules.chemistry.MakeupTable;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.compat.SeamlessOres;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Brew ingredients read from what items are made of (#976): every item with a makeup ({@link MakeupData}) whose
 * compounds steer gets a path by {@link MakeupPath}, under the item's own id, unless the hand-written roster already
 * counts it (by id or tag): the roster's paths are the overrides for signature ingredients.
 *
 * <p>Built lazily on first use after either table reloads, so the roster's tags are bound by then.
 */
final class DerivedIngredients {
    private static MakeupTable seenTable;
    private static int seenRoster = -1;
    private static Map<String, AlchemyTables.Ingredient> all = Map.of();

    private DerivedIngredients() {}

    /** Every derived ingredient by item id, given the roster as it stands and its reload stamp. */
    static synchronized Map<String, AlchemyTables.Ingredient> all(Collection<AlchemyTables.Ingredient> roster, int stamp) {
        MakeupTable table = MakeupData.table();
        if (table == seenTable && stamp == seenRoster) return all;
        Map<String, AlchemyTables.Ingredient> out = new LinkedHashMap<>();
        for (String id : table.withCompounds()) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) continue;
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(rl));
            if (covered(stack, roster)) continue;
            MakeupPath.of(id, table.of(id)).ifPresent(rules -> out.put(id, new AlchemyTables.Ingredient(rules, java.util.List.of(id))));
        }
        seenTable = table;
        seenRoster = stamp;
        all = java.util.Collections.unmodifiableMap(out);
        return all;
    }

    /** The derived ingredient for {@code stack} (a Seamless Ores variant reads as its base ore), or null. */
    static AlchemyTables.Ingredient of(ItemStack stack, Collection<AlchemyTables.Ingredient> roster, int stamp) {
        if (stack.isEmpty()) return null;
        Item base = SeamlessOres.base(stack.getItem());
        return all(roster, stamp).get(BuiltInRegistries.ITEM.getKey(base).toString());
    }

    private static boolean covered(ItemStack stack, Collection<AlchemyTables.Ingredient> roster) {
        for (AlchemyTables.Ingredient i : roster) if (AlchemyTables.matchesAny(stack, i.items())) return true;
        return false;
    }
}
