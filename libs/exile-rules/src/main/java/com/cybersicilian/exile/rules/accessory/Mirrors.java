package com.cybersicilian.exile.rules.accessory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

/**
 * Keeping a combined accessory's parts worn (design: Accessories, Combining). A combined accessory fills one slot and
 * holds its parts; each part is worn as a mirror in a hidden slot, so every mod that looks for its accessory among the
 * worn ones finds it and runs it. The combined accessory is the truth: mirrors are rebuilt from it, and whatever
 * happens to a mirror while worn (durability, a charge used up, the part consumed) is written back to it first.
 *
 * <p>A mirror remembers which host slot and part it came from and a stamp (the part's hash when it was made). A
 * mirror is written back only while its host still holds that part unchanged since then, so taking a combined
 * accessory off, or swapping it, never copies one item's state onto another.
 *
 * @param <T> the item stack type
 */
public final class Mirrors<T> {
    /** Where a mirror came from: the host's slot, the part's index in it, and the part's hash when the mirror was made. */
    public record Link(int slot, int part, long stamp) {}

    /** A mirror as worn: the stack and where it came from (null for a stray stack that has no link). */
    public record Mirror<T>(T stack, Link link) {}

    /**
     * What one pass does: the hosts whose parts changed while worn, with their new parts (a part used up is gone),
     * the mirrors to wear, and whether the worn mirrors differ from those (so the hidden slots need rewriting).
     */
    public record Plan<T>(Map<Integer, List<T>> hostUpdates, List<Mirror<T>> wear, boolean rebuild) {}

    private final ToLongFunction<T> hash;
    private final Predicate<T> empty;

    /**
     * @param hash  a stack's hash over its item, count and components
     * @param empty whether a stack is empty (a part used up)
     */
    public Mirrors(ToLongFunction<T> hash, Predicate<T> empty) {
        this.hash = hash;
        this.empty = empty;
    }

    /**
     * One pass.
     *
     * @param hosts   the parts each worn combined accessory holds, by host slot (slots without one are absent)
     * @param current the mirrors worn now, in hidden-slot order
     */
    public Plan<T> plan(Map<Integer, List<T>> hosts, List<Mirror<T>> current) {
        Map<Integer, List<T>> after = new TreeMap<>();
        hosts.forEach((slot, parts) -> after.put(slot, new ArrayList<>(parts)));
        Map<Integer, List<T>> updates = new TreeMap<>();
        List<Link> expected = links(hosts);
        for (int j = 0; j < current.size(); j++) {
            Mirror<T> m = current.get(j);
            Link l = m.link();
            // A part used up leaves its slot empty, and an empty stack has no link: it had the link of its position.
            boolean emptied = m.stack() == null || empty.test(m.stack());
            if (l == null && emptied && expected.size() == current.size()) l = expected.get(j);
            if (l == null) continue;
            List<T> parts = after.get(l.slot());
            if (parts == null || l.part() >= parts.size()) continue;
            T part = parts.get(l.part());
            if (part == null || hash.applyAsLong(part) != l.stamp()) continue;
            boolean gone = emptied;
            if (!gone && hash.applyAsLong(m.stack()) == l.stamp()) continue;
            parts.set(l.part(), gone ? null : m.stack());
            updates.put(l.slot(), parts);
        }
        updates.replaceAll((slot, parts) -> parts.stream().filter(p -> p != null).toList());
        updates.forEach(after::put);
        List<Mirror<T>> wear = new ArrayList<>();
        after.forEach((slot, parts) -> {
            for (int k = 0; k < parts.size(); k++) {
                T part = parts.get(k);
                wear.add(new Mirror<>(part, new Link(slot, k, hash.applyAsLong(part))));
            }
        });
        return new Plan<>(updates, wear, !sameAs(wear, current));
    }

    /** The links mirrors built from these hosts carry, in hidden-slot order. */
    private List<Link> links(Map<Integer, List<T>> hosts) {
        List<Link> out = new ArrayList<>();
        new TreeMap<>(hosts).forEach((slot, parts) -> {
            for (int k = 0; k < parts.size(); k++) out.add(new Link(slot, k, hash.applyAsLong(parts.get(k))));
        });
        return out;
    }

    private boolean sameAs(List<Mirror<T>> wear, List<Mirror<T>> current) {
        if (wear.size() != current.size()) return false;
        for (int i = 0; i < wear.size(); i++) {
            Mirror<T> a = wear.get(i), b = current.get(i);
            if (b.link() == null || !a.link().equals(b.link())) return false;
            if (b.stack() == null || hash.applyAsLong(b.stack()) != a.link().stamp()) return false;
        }
        return true;
    }
}
