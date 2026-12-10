package io.github.stainlessstasis.manifold.research;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The world's research, as plain state (no Minecraft world, so it is unit-tested): one queue for the whole world,
 * a bank of kits the labs have eaten and not yet spent, units done on technologies still open, and the technologies
 * done. Only the first queued technology whose prerequisites are done draws kits, as a Factorio lab does; a unit is
 * spent the moment the bank holds a whole set, so kits fed for a later technology wait in the bank, never lost.
 */
public final class ResearchQueue {
    private final List<ResourceLocation> queue = new ArrayList<>();
    private final Map<ResourceLocation, Integer> bank = new HashMap<>();
    private final Map<ResourceLocation, Integer> units = new HashMap<>();
    private final Set<ResourceLocation> done = new LinkedHashSet<>();

    /**
     * Queues {@code id} behind what is queued, with its prerequisites not yet done or queued ahead of it, deepest
     * first. Returns what was added, in order; empty when it is unknown, done or already queued.
     */
    public List<ResourceLocation> enqueue(ResourceLocation id, Function<ResourceLocation, Technology> tree) {
        List<ResourceLocation> added = new ArrayList<>();
        enqueue(id, tree, added, new HashSet<>());
        return added;
    }

    private void enqueue(ResourceLocation id, Function<ResourceLocation, Technology> tree,
                         List<ResourceLocation> added, Set<ResourceLocation> seen) {
        Technology tech = tree.apply(id);
        if (tech == null || done.contains(id) || queue.contains(id) || !seen.add(id)) return;
        for (ResourceLocation pre : tech.prerequisites()) enqueue(pre, tree, added, seen);
        queue.add(id);
        added.add(id);
    }

    /** Takes {@code id} off the queue; units done on it are kept for when it is queued again. */
    public boolean dequeue(ResourceLocation id) {
        return queue.remove(id);
    }

    /** Whether any queued technology costs {@code kit}: a lab takes only those. */
    public boolean wants(ResourceLocation kit, Function<ResourceLocation, Technology> tree) {
        for (ResourceLocation id : queue) {
            Technology tech = tree.apply(id);
            if (tech != null && tech.perUnit(kit) > 0) return true;
        }
        return false;
    }

    /** A lab ate {@code n} of {@code kit}: banks them and spends what it can. Returns the technologies finished. */
    public List<ResourceLocation> feed(ResourceLocation kit, int n, Function<ResourceLocation, Technology> tree) {
        if (n > 0) bank.merge(kit, n, Integer::sum);
        return advance(tree);
    }

    /** Spends banked kits on the head technology, unit by unit, finishing what reaches its count. */
    public List<ResourceLocation> advance(Function<ResourceLocation, Technology> tree) {
        queue.removeIf(id -> tree.apply(id) == null);
        List<ResourceLocation> finished = new ArrayList<>();
        while (true) {
            ResourceLocation head = head(tree);
            if (head == null) return finished;
            Technology tech = tree.apply(head);
            int got = units.getOrDefault(head, 0);
            while (got < tech.count() && canSpend(tech)) {
                for (Technology.Kit k : tech.ingredients()) bank.merge(k.item(), -k.count(), Integer::sum);
                got++;
            }
            bank.values().removeIf(v -> v <= 0);
            if (got < tech.count()) {
                units.put(head, got);
                return finished;
            }
            units.remove(head);
            queue.remove(head);
            done.add(head);
            finished.add(head);
        }
    }

    /** The technology drawing kits now: the first queued whose prerequisites are all done. */
    public @Nullable ResourceLocation head(Function<ResourceLocation, Technology> tree) {
        for (ResourceLocation id : queue) {
            Technology tech = tree.apply(id);
            if (tech != null && done.containsAll(tech.prerequisites())) return id;
        }
        return null;
    }

    private boolean canSpend(Technology tech) {
        for (Technology.Kit k : tech.ingredients()) if (bank.getOrDefault(k.item(), 0) < k.count()) return false;
        return true;
    }

    /** Marks {@code id} done without kits (commands, tests); returns whether it was not done before. */
    public boolean grant(ResourceLocation id) {
        queue.remove(id);
        units.remove(id);
        return done.add(id);
    }

    public List<ResourceLocation> queue() { return List.copyOf(queue); }
    public Map<ResourceLocation, Integer> bank() { return Map.copyOf(bank); }
    public int units(ResourceLocation id) { return units.getOrDefault(id, 0); }
    public Map<ResourceLocation, Integer> units() { return Map.copyOf(units); }
    public Set<ResourceLocation> done() { return Set.copyOf(done); }
    public boolean isDone(ResourceLocation id) { return done.contains(id); }

    /** Rebuilds state saved by {@link ManifoldResearch}. */
    public void restore(List<ResourceLocation> queued, Map<ResourceLocation, Integer> banked,
                        Map<ResourceLocation, Integer> unitsDone, Iterable<ResourceLocation> finished) {
        queue.clear();
        queue.addAll(queued);
        bank.clear();
        bank.putAll(banked);
        units.clear();
        units.putAll(unitsDone);
        done.clear();
        finished.forEach(done::add);
    }
}
