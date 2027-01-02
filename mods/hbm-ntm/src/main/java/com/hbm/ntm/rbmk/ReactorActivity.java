package com.hbm.ntm.rbmk;

import com.hbm.ntm.rbmk.sim.RbmkSim;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/**
 * A view of the port's own committed actions. No listener is required, nothing
 * in the view is inventory, and taking a sample cannot step a reactor.
 */
public final class ReactorActivity {
    public enum Kind { SPENT, LOAD, UNLOAD, HAND_IN, HAND_OUT, SEALED, COOL }
    public record Movement(Kind kind, long tick, int period, @Nullable BlockPos from,
                           @Nullable BlockPos to, @Nullable BlockPos via, int slot,
                           ItemStack item, int count, long amount) {}
    public record Reading(BlockPos pos, int flags) {}
    public record Rack(BlockPos pos, List<ItemStack> slots) {}

    private static final int LIMIT = 16;
    private final ArrayDeque<Movement> moves = new ArrayDeque<>();
    private final Map<BlockPos, Long> seen = new LinkedHashMap<>();
    private record Draw(long tick, long total) {}
    private final Map<BlockPos, Draw> cooling = new LinkedHashMap<>();
    private boolean changed;

    void rack(BlockPos position, long now, boolean edited) {
        if (!seen.containsKey(position) && seen.size() >= LIMIT) return;
        if (seen.put(position, now) == null || edited) changed = true;
    }

    void moved(Kind kind, long now, int period, @Nullable BlockPos from, @Nullable BlockPos to,
               @Nullable BlockPos crane, int slot, ItemStack stack, int count) {
        if (count <= 0 || stack.isEmpty()) return;
        if (moves.size() == LIMIT) moves.removeFirst();
        moves.addLast(new Movement(kind, now, period, from, to, crane, slot,
                new ItemStack(stack.getItem()), count, 0));
        changed = true;
    }

    /** Drain-only towers can be polled every tick. Merge actual draws, never probes. */
    void cooled(BlockPos tower, int amount, long now) {
        if (amount > 0 && (cooling.size() < LIMIT || cooling.containsKey(tower)))
            cooling.compute(tower, (key, old) -> new Draw(now,
                    old == null || old.tick() < now - 10 ? amount : old.total() + amount));
    }

    public boolean changed() { return changed; }

    public List<Movement> collect(long now) {
        if (now % 10 == 0 && !cooling.isEmpty()) {
            for (var entry : cooling.entrySet()) {
                if (moves.size() == LIMIT) break;
                var draw = entry.getValue();
                if (draw.tick() >= now - 10 && draw.tick() <= now)
                    moves.addLast(new Movement(Kind.COOL, draw.tick(), 12, null, entry.getKey(), null,
                            -1, ItemStack.EMPTY, 0, draw.total()));
            }
            cooling.clear();
        }
        if (moves.isEmpty()) return List.of();
        var result = List.copyOf(moves);
        moves.clear();
        return result;
    }

    public List<Rack> racks(RbmkReactor reactor) {
        long now = reactor.level.getGameTime();
        seen.values().removeIf(t -> t < now - 10 || t > now);
        var racks = new ArrayList<Rack>();
        for (var p : seen.keySet()) {
            if (!reactor.level.isLoaded(p)
                    || !(reactor.level.getBlockEntity(p) instanceof Crane.CraneEntity crane)
                    || RbmkReactors.near(reactor.level, p, PanelBlock.REACH).orElse(null) != reactor) continue;
            var slots = new ArrayList<ItemStack>(Crane.IN + Crane.OUT);
            for (int i = 0; i < Crane.IN + Crane.OUT; i++) {
                var held = crane.rack().getStackInSlot(i);
                slots.add(held.isEmpty() ? ItemStack.EMPTY : new ItemStack(held.getItem(), held.getCount()));
            }
            racks.add(new Rack(p, List.copyOf(slots)));
        }
        changed = false;
        return List.copyOf(racks);
    }

    /** Resolve the actual world position here. A grid index is not a drawing offset. */
    public List<Reading> readings(RbmkReactor reactor) {
        var readings = new ArrayList<Reading>();
        var columns = reactor.columns();
        for (int index = 0; index < columns.length; index++) {
            var c = columns[index];
            if (c == null || c.isRemoved()) continue;
            BlockPos p = reactor.posOf(index);
            if (!p.equals(c.getBlockPos()) || !reactor.level.isLoaded(p)) continue;
            var s = c.state;
            int kind = switch (s.type) {
                case FUEL -> 1;
                case CONTROL -> 2;
                case CONTROL_AUTO -> 3;
                case MODERATOR -> 4;
                case REFLECTOR -> 5;
                case ABSORBER -> 6;
                case BOILER -> 7;
                case OUTGASSER -> 8;
                case STORAGE -> 9;
                case BLANK -> 10;
            };
            int gauge = switch (s.type) {
                case CONTROL, CONTROL_AUTO -> (int) Math.round(s.level * 100);
                case BOILER -> reactor.tooBig() ? 0 : s.boilerLevel;
                case OUTGASSER -> (int) Math.floor(s.outgasProgress * 100 / RbmkSim.OUTGAS_DURATION);
                default -> 0;
            };
            int rods = s.rod != null ? 1 : Math.min(3, s.stored.size());
            int heat = (int) Math.min(16383, Math.max(0, Math.round(s.heat)));
            boolean lid = reactor.level.getBlockState(p.above()).is(RbmkRegistry.LID.get());
            int bits = kind | (lid ? 16 : 0) | (s.boilerWet ? 32 : 0)
                    | (!reactor.tooBig() && s.boiled > 0 ? 64 : 0)
                    | (c.outgasIn().isEmpty() ? 0 : 128) | (c.outgasOut().isEmpty() ? 0 : 256)
                    | (rods << 9) | (Math.min(127, Math.max(0, gauge)) << 11) | (heat << 18);
            if (kind == 10 && lid && heat == 20) continue;
            readings.add(new Reading(p, bits));
        }
        return List.copyOf(readings);
    }
}
