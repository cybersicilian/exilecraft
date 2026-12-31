package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Curing;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * A curing chamber's chains (#2374), each a {@link CuringRack} of {@link Curing#CHAMBER_HOOKS_PER_CHAIN} hooks, keyed
 * by the chain's offset from the controller (world axes, so the client finds a chain without the server's layout). It
 * lives in the formed machine's data: {@code "racks"} a list of {@code {at, hooks}}, {@code "day"} the last day the
 * chains were brought up to.
 */
public final class ChamberRacks {
    static final String RACKS = "racks", AT = "at", HOOKS = "hooks", DAY = "day";

    private final Map<BlockPos, CuringRack> byOffset = new LinkedHashMap<>();

    /** The chains, by offset from the controller. */
    public Map<BlockPos, CuringRack> all() { return Collections.unmodifiableMap(byOffset); }

    /** The chain at {@code offset} from the controller, or null when no chain hangs there. */
    @Nullable
    public CuringRack at(BlockPos offset) { return byOffset.get(offset); }

    /** An empty chain at {@code offset}. */
    void add(BlockPos offset) { byOffset.put(offset.immutable(), new CuringRack(Curing.CHAMBER_HOOKS_PER_CHAIN)); }

    CuringRack remove(BlockPos offset) { return byOffset.remove(offset); }

    // A detached chain is neither a live hook nor a second inventory.
    // Its exact offset is unique, so removing another storey cannot overwrite it.
    private static final String RESERVE = "loft_reserve";

    static int reserveCount(CompoundTag data) {
        int count = 0;
        for (Tag t : data.getList(RESERVE, Tag.TAG_COMPOUND))
            count += ((CompoundTag)t).getList(HOOKS, Tag.TAG_COMPOUND).size();
        return count;
    }

    static ChamberRacks reserve(CompoundTag data, HolderLookup.Provider registries) {
        var held = new CompoundTag();
        held.put(RACKS, data.getList(RESERVE, Tag.TAG_COMPOUND));
        return read(held, registries);
    }

    void storeReserve(CompoundTag data, HolderLookup.Provider registries) {
        var held = new CompoundTag();
        write(held, registries);
        var rows = held.getList(RACKS, Tag.TAG_COMPOUND);
        rows.removeIf(t -> ((CompoundTag)t).getList(HOOKS, Tag.TAG_COMPOUND).isEmpty());
        if (rows.isEmpty()) data.remove(RESERVE);
        else data.put(RESERVE, rows);
    }

    void park(BlockPos at, CuringRack original) {
        if (!original.marks(false).isEmpty() && byOffset.putIfAbsent(at.immutable(),original) != null)
            throw new IllegalStateException("Duplicate stored chain at " + at);
    }

    void restore(BlockPos at, ChamberRacks held, HolderLookup.Provider registries, long today) {
        var stored = held.remove(at);
        add(at);
        if (stored == null) return;
        // Keep earned cure, salt, components and stocker, without counting time off the hook.
        var hooks = stored.save(registries);
        for (Tag t : hooks) {
            var hook = (CompoundTag)t;
            hook.putLong("last", Math.max(today, hook.getLong("last")));
        }
        byOffset.get(at).load(hooks, registries);
    }

    public static ChamberRacks read(CompoundTag data, HolderLookup.Provider registries) {
        ChamberRacks out = new ChamberRacks();
        for (Tag t : data.getList(RACKS, Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            BlockPos at = BlockPos.of(e.getLong(AT));
            out.add(at);
            out.byOffset.get(at).load(e.getList(HOOKS, Tag.TAG_COMPOUND), registries);
        }
        return out;
    }

    /** Writes the chains into {@code data}, replacing what was there. */
    public void write(CompoundTag data, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        byOffset.forEach((at, rack) -> {
            CompoundTag e = new CompoundTag();
            e.putLong(AT, at.asLong());
            e.put(HOOKS, rack.save(registries));
            list.add(e);
        });
        data.put(RACKS, list);
    }
}
