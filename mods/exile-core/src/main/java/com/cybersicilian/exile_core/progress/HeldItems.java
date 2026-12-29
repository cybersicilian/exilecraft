package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile.rules.hints.HintBook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.ToIntFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** One lazy inventory read per holding poll. Match.item only considers an item's id and tags.
 * Only parsed selectors survive the poll. Counts and tag membership always come from this player. */
final class HeldItems implements ToIntFunction<MatchTrigger.Instance> {
    private static final Map<String, Rule> RULES = new HashMap<>();
    private final ServerPlayer player;
    private Map<String, Integer> counts;
    private final Map<String, Item> items = new HashMap<>();

    HeldItems(ServerPlayer player) { this.player = player; }
    static void clear() { RULES.clear(); }

    @Override public int applyAsInt(MatchTrigger.Instance inst) {
        if (counts == null) {
            counts = new HashMap<>();
            var inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                var stack = inv.getItem(i);
                if (stack.isEmpty()) continue;
                String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                counts.merge(id, stack.getCount(), Integer::sum);
                items.put(id, stack.getItem());
            }
        }
        return RULES.computeIfAbsent(inst.match(), Rule::new).count(counts,
                (id, tag) -> items.get(id).builtInRegistryHolder().is(tag));
    }

    static final class Rule {
        private final Set<String> ids = new HashSet<>();
        private final List<String> globs = new ArrayList<>();
        private final List<TagKey<Item>> tags = new ArrayList<>();

        Rule(String pattern) {
            if (pattern.isEmpty()) globs.add("*");
            for (String part : pattern.split("\\|")) {
                String alt = part.trim();
                if (alt.isEmpty()) continue;
                if (alt.startsWith("#")) {
                    var id = ResourceLocation.tryParse(alt.substring(1));
                    if (id != null) tags.add(TagKey.create(Registries.ITEM, id));
                } else if (alt.indexOf('*') >= 0) globs.add(alt);
                else ids.add(alt);
            }
        }

        int count(Map<String, Integer> counts, BiPredicate<String, TagKey<Item>> tagged) {
            int total = 0;
            if (tags.isEmpty() && globs.isEmpty()) {
                for (String id : ids) total += counts.getOrDefault(id, 0);
                return total;
            }
            // Match alternatives as a union. One stack can satisfy both an id and several tags.
            for (var entry : counts.entrySet()) {
                String id = entry.getKey();
                if (matches(id, tagged)) total += entry.getValue();
            }
            return total;
        }

        private boolean matches(String id, BiPredicate<String, TagKey<Item>> tagged) {
            if (ids.contains(id)) return true;
            for (String glob : globs) if (HintBook.glob(glob, id)) return true;
            for (var tag : tags) if (tagged.test(id, tag)) return true;
            return false;
        }
    }
}
