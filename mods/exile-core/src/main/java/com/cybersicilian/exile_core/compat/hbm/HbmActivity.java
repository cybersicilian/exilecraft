package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.hbm.ntm.rbmk.RbmkReactor;
import java.util.LinkedHashMap;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;

/** Adapts the optional port's readings at console refresh, plus actual movements. */
final class HbmActivity {
    private HbmActivity() {}

    static boolean update(FormedMachine m, RbmkReactor reactor) {
        var activity = reactor.activity();
        long now = m.level().getGameTime();
        var moves = activity.collect(now);
        for (var e : moves) {
            MachineActivity.emitAt(m, "rbmk_" + e.kind().name().toLowerCase(Locale.ROOT),
                    e.tick(), e.period(), e.from(), e.to(), e.via(), e.item(), e.count(), e.slot(), e.amount());
        }
        var previous = MachineActivity.state(m.data());
        String status = reactor.status().name().toLowerCase(Locale.ROOT);
        if (!activity.changed() && now % 20 != 0 && status.equals(previous.getString("status")))
            return !moves.isEmpty();

        var state = new CompoundTag();
        state.putString("status", status);
        state.putInt("size", reactor.width());
        state.putInt("limit", (int) Math.round(reactor.heatLimit()));
        state.putInt("condensate", reactor.condensate());
        state.putInt("capacity", RbmkReactor.CONDENSATE_MAX);
        var probes = activity.readings(reactor);
        long[] cells = new long[probes.size()];
        int[] readings = new int[cells.length];
        for (int i = 0; i < probes.size(); i++) {
            var probe = probes.get(i);
            cells[i] = MachineActivity.local(m, probe.pos()).asLong();
            readings[i] = probe.flags();
        }
        state.putLongArray("cells", cells);
        state.putIntArray("readings", readings);

        var racks = activity.racks(reactor);
        var names = new LinkedHashMap<String, Integer>();
        long[] positions = new long[racks.size()];
        int[] slots = new int[positions.length * 8];
        for (int i = 0; i < racks.size(); i++) {
            var rack = racks.get(i);
            positions[i] = MachineActivity.local(m, rack.pos()).asLong();
            for (int s = 0; s < 8; s++) {
                var item = rack.slots().get(s);
                if (item.isEmpty()) continue;
                String id = BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
                slots[i * 8 + s] = names.computeIfAbsent(id, ignored -> names.size() + 1);
            }
        }
        var palette = new ListTag();
        names.keySet().forEach(id -> palette.add(StringTag.valueOf(id)));
        state.putLongArray("racks", positions);
        state.putIntArray("slots", slots);
        state.put("palette", palette);
        return MachineActivity.sample(m, state) || !moves.isEmpty();
    }
}
