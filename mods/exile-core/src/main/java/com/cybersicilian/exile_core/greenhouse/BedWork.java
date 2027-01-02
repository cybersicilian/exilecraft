package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import com.cybersicilian.exile_core.multiblock.form.ActivityNames;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Two independent clocks. An irrigation pass never erases or retimes a tray
 * feed in the same beat. Retained credits have no new inlet motion. */
public final class BedWork {
    private final FormedMachine machine;
    private final List<Long> cells = new ArrayList<>();
    private final List<Long> origins = new ArrayList<>();
    private final List<Integer> amounts = new ArrayList<>();
    private final ActivityNames kinds = new ActivityNames(), fluids = new ActivityNames();

    public static String nutrient(CompoundTag state, int i) { return ActivityNames.get(state, "nutrients", i); }
    public static String fluid(CompoundTag state, int i) { return ActivityNames.get(state, "fluids", i); }

    BedWork(FormedMachine m) { machine = m; }

    static long cell(FormedMachine m, BlockPos p) {
        return MachineActivity.local(m, p).asLong();
    }

    private static CompoundTag reading(FormedMachine m) {
        var data = MachineActivity.state(m.data()).copy();
        data.putString("kind", "greenhouse");
        return data;
    }

    private static void publish(FormedMachine m, CompoundTag q) {
        if (q.sizeInBytes() > 16384) {
            // A pack with unusually long identifiers may exceed the public view.
            // Keep the confirmed actions but omit the unrepresentable names.
            for (var key : List.of("nutrients", "nutrients_index", "fluids", "fluids_index")) q.remove(key);
        }
        if (MachineActivity.sample(m, q)) m.changed();
    }

    static void climate(FormedMachine m, ServerLevel level) {
        var q = reading(m);
        var h = GreenhouseIndex.get(level).of(m.controllerPos());
        if (h != null) q.putBoolean("vent", GreenhouseBehaviour.ventOpen(level, h));
        else q.remove("vent");
        q.putBoolean("running", MachineSettings.running(m));
        q.putLong("burns_until", m.data().getLong(GreenhouseBehaviour.BURNS_UNTIL));
        q.putLong("banked", m.data().getLong(GreenhousePanel.BANKED));
        q.putBoolean("thirsty", m.data().getBoolean(GreenhouseParts.THIRSTY));
        q.putInt("reserved", TrayDose.held(level, m));
        publish(m, q);
    }

    void wet(BlockPos at, long origin, boolean known) {
        cells.add(cell(machine, at));
        origins.add(origin);
        amounts.add(known ? 1 : 0);
    }

    void watered() {
        if (cells.isEmpty()) return;
        var q = reading(machine);
        q.putLong("spray", machine.level().getGameTime());
        q.putInt("spray_period", GreenhouseParts.WATER_EVERY * GreenhouseParts.TICKS);
        q.putLongArray("wet", cells.stream().mapToLong(Long::longValue).toArray());
        q.putLongArray("wet_from", origins.stream().mapToLong(Long::longValue).toArray());
        q.putIntArray("wet_known", amounts.stream().mapToInt(Integer::intValue).toArray());
        publish(machine, q);
    }

    void feed(BlockPos at, ItemStack item, String fluid, int pumped) {
        cells.add(cell(machine, at));
        kinds.add(BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
        fluids.add(fluid);
        amounts.add(pumped);
    }

    void fed(BlockPos food, BlockPos tank, int dose) {
        if (cells.isEmpty()) return;
        var q = reading(machine);
        q.putLong("feed", machine.level().getGameTime());
        q.putInt("feed_period", HydroponicLoop.FEED_TICKS);
        q.putLongArray("trays", cells.stream().mapToLong(Long::longValue).toArray());
        q.putIntArray("pumped", amounts.stream().mapToInt(Integer::intValue).toArray());
        q.putLong("food", cell(machine, food));
        if (tank != null && amounts.stream().anyMatch(n -> n > 0)) q.putLong("tank", cell(machine, tank));
        else q.remove("tank");
        q.putInt("dose", dose);
        q.putInt("doses", HydroponicLoop.DOSES);
        kinds.write(q, "nutrients");
        fluids.write(q, "fluids");
        publish(machine, q);
    }
}
