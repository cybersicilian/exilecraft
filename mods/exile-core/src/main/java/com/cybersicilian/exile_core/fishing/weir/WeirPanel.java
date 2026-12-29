package com.cybersicilian.exile_core.fishing.weir;

import com.cybersicilian.exile.rules.FishingRules;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The fish weir's panel and plate (#2354): on the plate, the basket's fill, the river's trap stock and the time to the
 * next lift. Flow is the basket, a buffer per stack: a click lifts that stack out. Settings are the shared Run/Hold and
 * redstone rule; held, the basket stands out of the water and traps nothing. Server side.
 */
final class WeirPanel {
    static final String KEY = "exile_core.fish_weir.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);

    private WeirPanel() {}

    private static WeirBasket basket(FormedMachine m) { return WeirBasket.read(m.data(), m.level().registryAccess()); }

    /** Share of the wait to the next lift that has passed, 0 to 1. */
    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(FishWeir.PERIOD));
        long left = m.data().getLong(FishWeir.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        WeirBasket b = basket(m);
        int stock = m.level() instanceof ServerLevel sl ? FishWeir.stock(m, sl) : 0;
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.COD, b.stacks().size() / (float) WeirBasket.SLOTS,
                        Integer.toString(b.items()), "", KEY + "gauge.basket"),
                new MachinePanel.Gauge(Cue.Gauge.LIFE, Items.SALMON, stock / (float) FishingRules.TRAP_STOCK,
                        stock + "/" + FishingRules.TRAP_STOCK, "", KEY + "gauge.stock"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, progress(m), Math.round(progress(m) * 100) + "%", "",
                        KEY + "gauge.next"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (!(m.level() instanceof ServerLevel level)) return MachinePanel.State.of(MachinePanel.Kind.IDLE, why("still"));
        if (FishWeir.water(m, level).isEmpty() || !FishWeir.running(m, level))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("still")).pointing(m.controllerPos(), new ItemStack(Items.WATER_BUCKET));
        var gate = FishWeir.release(m);
        if (gate.isPresent()) return MachinePanel.State.of(MachinePanel.Kind.IDLE, why("release"))
                .pointing(gate.get(), new ItemStack(Items.OAK_FENCE_GATE));
        if (basket(m).full()) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("full")).pointing(m.controllerPos(), ItemStack.EMPTY);
        if (FishWeir.stock(m, level) <= 0) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("fished_out"));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("trapping"));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        List<MachinePanel.Buffer> out = new ArrayList<>();
        for (ItemStack s : basket(m).stacks())
            out.add(new MachinePanel.Buffer(s.copy(), s.getCount() / (float) s.getMaxStackSize(), Cue.Gauge.FILL.tint, false,
                    Component.translatable(KEY + "flow.catch", s.getCount(), s.getHoverName())));
        return new MachinePanel.Flow(List.of(), progress(m), out)
                .controls(0, MachinePanel.Buffer.TAKE);
    }

    /** A click on a basket stack in Flow lifts it out. */
    static boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        if (!MachinePanels.TAKE.equals(action) || !MachinePanels.OUT.equals(arg) || !(m.level() instanceof ServerLevel level)) return false;
        WeirBasket b = basket(m);
        List<ItemStack> lifted = b.lift(value);
        if (lifted.isEmpty()) return false;
        lifted.forEach(s -> MachinePanels.give(player, s));
        FishWeir.save(m, level, b);
        return true;
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
