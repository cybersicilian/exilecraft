package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Refilling the worn ammo slots ({@link Ammo}) from an ammo store (Ian, 2026-11-29): opening an arrow rack or an ammo
 * crate tops up your slots of its kind before its screen opens, so the refill costs no click of its own.
 *
 * <p>A slot already holding ammo takes more of the same, up to a full stack. An empty slot takes the ammo the store
 * still holds most of after those top-ups (ties go to the store's first). Pickups never fill an empty slot
 * ({@link Ammo#room}); a refill does, because opening the store is the player's own pick.
 *
 * @param <I> the item's identity (an item id, or an item with its components)
 */
public final class AmmoRefill {
    private AmmoRefill() {}

    /** One worn ammo slot: what it holds ({@code null} when empty), how many, and the most it may hold of that item. */
    public record Slot<I>(I item, int count, int max) {
        public boolean empty() { return item == null || count <= 0; }
    }

    /** One move: put {@code count} of {@code item} into slot {@code slot}. */
    public record Move<I>(int slot, I item, int count) {}

    /**
     * What moves from a store holding {@code stock} (item to count, in the store's order) into {@code slots}, in slot
     * order. {@code maxOf} gives an item's stack size, for an empty slot. Nothing is moved that the store lacks.
     */
    public static <I> List<Move<I>> plan(List<Slot<I>> slots, Map<I, Integer> stock, java.util.function.ToIntFunction<I> maxOf) {
        Map<I, Integer> left = new LinkedHashMap<>(stock);
        List<Move<I>> moves = new ArrayList<>();
        // Top-ups first, so a slot never loses its own ammo to an empty slot's pick.
        for (int i = 0; i < slots.size(); i++) {
            Slot<I> s = slots.get(i);
            if (s.empty()) continue;
            int n = Math.min(Math.max(0, s.max() - s.count()), left.getOrDefault(s.item(), 0));
            if (n <= 0) continue;
            moves.add(new Move<>(i, s.item(), n));
            left.merge(s.item(), -n, Integer::sum);
        }
        for (int i = 0; i < slots.size(); i++) {
            if (!slots.get(i).empty()) continue;
            I most = mostStocked(left);
            if (most == null) break;
            int n = Math.min(maxOf.applyAsInt(most), left.get(most));
            moves.add(new Move<>(i, most, n));
            left.merge(most, -n, Integer::sum);
        }
        return moves;
    }

    /** The item {@code stock} holds most of (the first on a tie), or {@code null} when it holds nothing. */
    static <I> I mostStocked(Map<I, Integer> stock) {
        I best = null;
        int most = 0;
        for (Map.Entry<I, Integer> e : stock.entrySet()) {
            if (e.getValue() > most) {
                best = e.getKey();
                most = e.getValue();
            }
        }
        return best;
    }

    /** Rounds a plan moves in all. */
    public static <I> int total(List<Move<I>> moves) {
        int n = 0;
        for (Move<I> m : moves) n += m.count();
        return n;
    }
}
