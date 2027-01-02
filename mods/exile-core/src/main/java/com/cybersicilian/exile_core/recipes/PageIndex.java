package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile_core.recipes.page.Page;
import com.google.common.collect.Iterators;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;

/** Resumable final pass for one recipe edition. Index ingredients before stations so a shared
 * ingredient and station key retains its original page order. Reload discards the whole cursor. */
final class PageIndex {
    final Map<PageKind, List<Page>> pages = new LinkedHashMap<>();
    final Map<String, Map<PageKind, Collection<Leaf>>> making = new LinkedHashMap<>(), using = new LinkedHashMap<>();

    private enum Phase { PAGES, INPUTS, STATIONS, FREEZE, DONE }
    private Phase phase = Phase.PAGES;
    private final Map<ResourceLocation, List<Things>> makers;
    private final Set<ResourceLocation> without;
    private Iterator<Map.Entry<PageKind, List<Page>>> groups;
    private Iterator<Page> rows = Collections.emptyIterator();
    private List<Page> kept;
    private Page page;
    private Iterator<Things> outputs = Collections.emptyIterator(), inputs = Collections.emptyIterator();
    private Iterator<Thing> options = Collections.emptyIterator();
    private Map<String, Map<PageKind, Collection<Leaf>>> target;
    private Iterator<Map.Entry<String, Map<PageKind, Collection<Leaf>>>> freezing;

    PageIndex(Map<PageKind, List<Page>> source, Map<ResourceLocation, List<Things>> makers,
              Set<ResourceLocation> without) {
        groups = source.entrySet().iterator();
        this.makers = makers;
        this.without = without;
    }

    /** Only expose complete output groups, after removals and before large ingredient tags. */
    List<Leaf> methods(String key) {
        if (phase == Phase.PAGES) return List.of();
        var matches = making.get(key);
        if (matches == null) return List.of();
        return matches.values().stream().map(group -> group.iterator().next()).toList();
    }

    boolean finish(BooleanSupplier expired) {
        while (phase != Phase.DONE) {
            if (expired.getAsBoolean()) return false;
            // Bound work even for one page with a large ingredient tag.
            for (int i = 0; i < 32 && phase != Phase.DONE; i++) step();
        }
        return true;
    }

    private void step() {
        if (phase == Phase.FREEZE) {
            if (freezing.hasNext()) freeze(freezing.next());
            else phase = Phase.DONE;
        } else if (options.hasNext()) {
            target.computeIfAbsent(options.next().key(), k -> new LinkedHashMap<>())
                    .computeIfAbsent(page.kind(), k -> new LinkedHashSet<>()).add(page);
        } else if (outputs.hasNext()) {
            target = making;
            options = outputs.next().options().iterator();
        } else if (inputs.hasNext()) {
            target = using;
            options = inputs.next().options().iterator();
        } else if (rows.hasNext()) {
            page = rows.next();
            if (phase == Phase.PAGES) {
                if (!without.isEmpty()) {
                    if (page.id() != null && without.contains(page.id())) return;
                    kept.add(page);
                }
                outputs = page.outputs().iterator();
            } else if (phase == Phase.INPUTS) {
                inputs = Iterators.concat(page.inputs().iterator(), page.catalysts().iterator());
            } else {
                inputs = makers.get(page.kind().id()).iterator();
            }
        } else if (groups.hasNext()) {
            var group = groups.next();
            if (phase == Phase.PAGES) {
                kept = without.isEmpty() ? group.getValue() : new ArrayList<>();
                pages.put(group.getKey(), kept);
            } else if (phase == Phase.STATIONS && !makers.containsKey(group.getKey().id())) return;
            rows = group.getValue().iterator();
        } else if (phase == Phase.PAGES || phase == Phase.INPUTS) {
            phase = phase == Phase.PAGES ? Phase.INPUTS : Phase.STATIONS;
            groups = pages.entrySet().iterator();
        } else {
            phase = Phase.FREEZE;
            freezing = Iterators.concat(making.entrySet().iterator(), using.entrySet().iterator());
        }
    }

    // Sets deduplicate repeated options during construction only.
    private static void freeze(Map.Entry<String, Map<PageKind, Collection<Leaf>>> group) {
        var kinds = group.getValue();
        if (kinds.size() == 1) {
            var only = kinds.entrySet().iterator().next();
            group.setValue(Map.of(only.getKey(), List.copyOf(only.getValue())));
        } else {
            for (var kind : kinds.entrySet()) kind.setValue(List.copyOf(kind.getValue()));
        }
    }
}
