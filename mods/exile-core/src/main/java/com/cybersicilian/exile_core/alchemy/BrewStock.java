package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.station.Bill;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Resolve alternatives jointly using the station bill. A slot can back many
 * ingredients, but each of its items can only fund one. Identical alternatives
 * share one column, irrespective of how many shelves face the room. */
final class BrewStock {
    private record Source(List<ItemStack> pack, IItemHandler shelf, int slot, ItemStack sample, int limit) {
        ItemStack live() { return pack == null ? shelf.getStackInSlot(slot) : pack.get(slot); }
        boolean has(int amount) {
            var left = live();
            return amount <= limit && left.getCount() >= amount && ItemStack.isSameItemSameComponents(sample, left);
        }
    }
    private record Draw(Source source, int count) {}
    private record Taken(Source source, ItemStack actual) {}
    private record Group(BitSet fits, List<Source> sources) {
        int limit(int maximum, boolean packOnly) {
            int total = 0;
            for (var source : sources) {
                if (total == maximum || packOnly && source.pack() == null) break;
                total += Math.min(maximum - total, source.limit());
            }
            return total;
        }
    }

    private final List<Group> groups;
    private final AlchemyPlayers.Needs needs;
    private final boolean creative;

    BrewStock(ServerPlayer player, AlchemyPlayers.Needs needs, List<IItemHandler> shelves) {
        this.needs = needs;
        creative = player.getAbilities().instabuild;
        var choices = new LinkedHashMap<BitSet, Group>();
        var seen = Collections.newSetFromMap(new IdentityHashMap<ItemStack, Boolean>());
        if (!creative && needs.unknown() == null && !needs.items().isEmpty()) {
            for (List<ItemStack> bag : List.of(player.getInventory().items, player.getInventory().offhand)) {
                for (int i = 0; i < bag.size(); i++) {
                    var stack = bag.get(i);
                    if (stack.isEmpty() || !seen.add(stack)) continue;
                    var mask = fits(stack);
                    if (!mask.isEmpty())
                        offer(choices, mask, new Source(bag, null, i, stack.copy(), stack.getCount()));
                }
            }
            for (var shelf : shelves) for (int i = 0; i < shelf.getSlots(); i++) {
                var stack = shelf.getStackInSlot(i);
                if (stack.isEmpty() || seen.contains(stack)) continue;
                var mask = fits(stack);
                if (mask.isEmpty()) continue;
                var quote = shelf.extractItem(i, stack.getCount(), true);
                if (quote.isEmpty() || !ItemStack.isSameItemSameComponents(stack, quote)) continue;
                seen.add(stack);
                offer(choices, mask, new Source(null, shelf, i, stack.copy(), Math.min(quote.getCount(), stack.getCount())));
            }
        }
        groups = List.copyOf(choices.values());
    }

    private BitSet fits(ItemStack stack) {
        var matches = new BitSet();
        for (int i = 0; i < needs.items().size(); i++)
            if (AlchemyTables.matchesAny(stack, needs.items().get(i).getKey())) matches.set(i);
        return matches;
    }

    private static void offer(LinkedHashMap<BitSet, Group> choices, BitSet fits, Source source) {
        choices.computeIfAbsent(fits, key -> new Group(key, new ArrayList<>())).sources().add(source);
    }

    // With disjoint substitutions the counts alone are sufficient. Only
    // overlapping groups need a graph, and only for their connected rows.
    private int[] allocate(BitSet rows, boolean packOnly) {
        int[] counts = groups.stream().mapToInt(g -> g.limit(Integer.MAX_VALUE, packOnly)).toArray();
        int[] due = new int[groups.size()];
        var remaining = new BitSet();
        for (int i = rows.nextSetBit(0); i >= 0; i = rows.nextSetBit(i + 1)) {
            int ask = needs.items().get(i).getValue();
            if (ask < 0) return null;
            // Consume exclusively matching stock before assigning shared units.
            for (int g = 0; g < counts.length && ask > 0; g++) {
                var mask = groups.get(g).fits();
                if (!mask.get(i) || mask.cardinality() != 1) continue;
                due[g] = Math.min(counts[g], ask);
                ask -= due[g];
            }
            if (ask > 0) remaining.set(i);
        }
        if (remaining.isEmpty()) return due;
        var shared = new ArrayList<Integer>();
        long available = 0;
        for (int g = 0; g < counts.length; g++) {
            var mask = groups.get(g).fits();
            if (counts[g] == 0 || mask.cardinality() == 1 || !mask.intersects(remaining)) continue;
            shared.add(g);
            available += counts[g];
        }
        if (available == 0) return null;
        var units = new ArrayList<Integer>();
        for (int i = remaining.nextSetBit(0); i >= 0; i = remaining.nextSetBit(i + 1)) {
            int ask = needs.items().get(i).getValue();
            for (int g = 0; g < due.length; g++) if (groups.get(g).fits().get(i)) ask -= due[g];
            if ((long) units.size() + ask > available) return null;
            for (int n = 0; n < ask; n++) units.add(i);
        }
        int[] offers = shared.stream().mapToInt(g -> Math.min(counts[g], units.size())).toArray();
        int[] assignment = Bill.pick(units.size(), offers, (u, g) -> groups.get(shared.get(g)).fits().get(units.get(u)));
        if (assignment == null) return null;
        for (int g : assignment) due[shared.get(g)]++;
        return due;
    }

    private Optional<List<Draw>> plan(BitSet rows) {
        if (needs.unknown() != null) return Optional.empty();
        if (creative) return Optional.of(List.of());
        int[] due = allocate(rows, true);
        if (due == null) due = allocate(rows, false);
        if (due == null) return Optional.empty();
        var draws = new ArrayList<Draw>();
        for (int g = 0; g < due.length; g++) {
            for (var source : groups.get(g).sources()) {
                if (due[g] == 0) break;
                int n = Math.min(source.limit(), due[g]);
                draws.add(new Draw(source, n));
                due[g] -= n;
            }
        }
        return Optional.of(draws);
    }

    private BitSet all() {
        var rows = new BitSet();
        rows.set(0, needs.items().size());
        return rows;
    }

    boolean ready() { return plan(all()).isPresent(); }

    /** Rack indicators share a single feasible selection, even on a short bill. */
    BitSet covered() {
        if (ready()) return all();
        var rows = new BitSet();
        for (int i = 0; i < needs.items().size(); i++) {
            rows.set(i);
            if (plan(rows).isEmpty()) rows.clear(i);
        }
        return rows;
    }

    Optional<List<ItemStack>> pay(ServerPlayer player) {
        var plan = plan(all());
        if (plan.isEmpty()) return Optional.empty();
        var draws = plan.get();
        var taken = new ArrayList<Taken>();
        // Arbitrary external handlers may change their answer. Finish those
        // first. Do not touch a single player slot until every one agrees.
        for (var draw : draws) {
            var source = draw.source();
            if (source.pack() != null) continue;
            if (!source.has(draw.count())) return restore(player, taken);
            var got = source.shelf().extractItem(source.slot(), draw.count(), false);
            if (!got.isEmpty()) taken.add(new Taken(source, got));
            if (got.getCount() != draw.count() || !ItemStack.isSameItemSameComponents(got, source.sample()))
                return restore(player, taken);
        }
        for (var draw : draws)
            if (draw.source().pack() != null && !draw.source().has(draw.count())) return restore(player, taken);
        for (var draw : draws) {
            var source = draw.source();
            if (source.pack() != null) taken.add(new Taken(source, source.live().split(draw.count())));
        }
        if (!taken.isEmpty()) player.getInventory().setChanged();
        return Optional.of(taken.stream().map(Taken::actual).toList());
    }

    private static Optional<List<ItemStack>> restore(ServerPlayer player, List<Taken> taken) {
        for (var debit : taken.reversed()) {
            var source = debit.source();
            var left = source.shelf().insertItem(source.slot(), debit.actual(), false);
            if (!left.isEmpty()) left = ItemHandlerHelper.insertItemStacked(source.shelf(), left, false);
            if (!left.isEmpty()) player.getInventory().placeItemBackInInventory(left);
        }
        return Optional.empty();
    }
}
