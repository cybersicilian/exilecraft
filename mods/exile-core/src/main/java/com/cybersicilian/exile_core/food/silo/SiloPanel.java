package com.cybersicilian.exile_core.food.silo;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The grain silo's panel and plate (#2355): on the plate, how full it is and how old its grain went in (it ages no
 * further inside). Flow is the one bin: a click draws a stack, a right-click pours the main-hand grain in, a
 * shift-click locks the bin to its grain so it never takes another (Industrial Foregoing's black hole lock). No
 * settings: the silo does nothing on its own to set. Server side.
 */
final class SiloPanel {
    static final String KEY = "exile_core.grain_silo.panel.";

    private SiloPanel() {}

    private static SiloStore store(FormedMachine m) { return SiloStore.read(m.data(), m.level().registryAccess()); }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        SiloStore s = store(m);
        int cap = GrainSilo.capacity(m);
        long age = s.ageDays(FoodStacks.today(m.level()));
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, s.kind().isEmpty() ? Items.WHEAT : s.kind().getItem(),
                        s.count() / (float) Math.max(1, cap), s.count() + "/" + cap, "", KEY + "gauge.fill"),
                new MachinePanel.Gauge(Cue.Gauge.TIME, Items.CLOCK, s.count() == 0 ? 0f : Math.min(1f, age / 30f),
                        Long.toString(age), KEY + "unit.days", KEY + "gauge.age"));
    }

    static MachinePanel.State state(FormedMachine m) {
        SiloStore s = store(m);
        int cap = GrainSilo.capacity(m);
        if (s.count() == 0) {
            ItemStack want = s.kind().isEmpty() ? new ItemStack(Items.WHEAT) : s.kind().copyWithCount(1);
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("empty")).pointing(cell(m, GrainSilo.HATCH), want);
        }
        if (s.count() >= cap)
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("full")).pointing(m.controllerPos(), ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.holding", s.count(), s.kind().getHoverName()));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        SiloStore s = store(m);
        int cap = GrainSilo.capacity(m);
        float fill = s.count() / (float) Math.max(1, cap);
        ItemStack shown = s.kind().isEmpty() ? ItemStack.EMPTY : s.kind().copyWithCount(Math.max(1, Math.min(s.count(), 99)));
        MachinePanel.Buffer bin = new MachinePanel.Buffer(shown, fill, Cue.Gauge.FILL.tint, s.locked(),
                Component.translatable(KEY + "flow.bin", s.count(), cap));
        return new MachinePanel.Flow(List.of(bin), fill, List.of())
                .controls(MachinePanel.Buffer.TAKE | MachinePanel.Buffer.PUT | MachinePanel.Buffer.LOCK, 0);
    }

    /** Take a stack, pour the main hand in, or lock the bin to its grain. */
    static boolean act(FormedMachine m, ServerPlayer player, String action) {
        if (!(m.level() instanceof ServerLevel level)) return false;
        SiloStore s = store(m);
        return switch (action) {
            case MachinePanels.TAKE -> {
                ItemStack out = GrainSilo.draw(m, level, s, Integer.MAX_VALUE);
                MachinePanels.give(player, out);
                yield !out.isEmpty();
            }
            case MachinePanels.PUT -> GrainSilo.pour(m, level, s, player.getMainHandItem()) > 0;
            case MachinePanels.LOCK -> {
                if (!s.toggleLock()) yield false;
                GrainSilo.save(m, level, s);
                yield true;
            }
            default -> false;
        };
    }

    private static BlockPos cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos).orElse(m.controllerPos());
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
