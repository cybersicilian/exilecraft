package com.cybersicilian.exile_core.lumber;

import com.cybersicilian.exile.rules.work.CutPlan;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The lumber mill's panel and plate (#2332): on the plate, the deck, the tables and the charge. Flow is the deck in (a
 * click takes a stack back, a right-click loads the main hand) and the tables out; Recipe shows what one log of the
 * deck's species is cut into on the plan set. Settings: Plan (boards, slabs, sticks, mixed, beams), then the shared
 * Run/Hold and redstone rule. Server side.
 */
final class MillPanel {
    static final String KEY = "exile_core.lumber_factory.panel.";
    /** The cutting plan: boards (0), slabs (1), sticks (2), mixed (3) or beams (4). */
    static final MachineSettings.Def PLAN = new MachineSettings.Def("plan", Items.OAK_SLAB, KEY + "plan", CutPlan.values().length);
    static final List<MachineSettings.Def> SETTINGS = List.of(PLAN, MachineSettings.RUN, MachineSettings.REDSTONE);

    private MillPanel() {}

    static CutPlan plan(FormedMachine m) { return CutPlan.of(MachineSettings.get(m, PLAN)); }

    private static List<ItemStack> product(FormedMachine m, FormedStock s) {
        if (s.kind().isEmpty() || !(m.level() instanceof ServerLevel level)) return List.of();
        return Milling.cut(level, s.kind(), plan(m));
    }

    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(LumberMill.PERIOD));
        long left = m.data().getLong(LumberMill.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        FormedStock s = LumberMill.stock(m);
        int cap = LumberMill.deckCap(m);
        int fe = LumberMill.charge(m);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, s.kind().isEmpty() ? Items.OAK_LOG : s.kind().getItem(),
                        s.count() / (float) Math.max(1, cap), s.count() + "/" + cap, "", KEY + "gauge.deck"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.OAK_PLANKS, s.table().size() / (float) s.slots(),
                        Integer.toString(s.made()), "", KEY + "gauge.tables"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.REDSTONE, fe / (float) LumberMill.CAPACITY, fe + "/" + LumberMill.CAPACITY,
                        KEY + "unit.fe", KEY + "gauge.charge"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        FormedStock s = LumberMill.stock(m);
        if (s.count() == 0) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("empty")).pointing(cell(m, LumberMill.DECK), new ItemStack(Items.OAK_LOG));
        if (LumberMill.charge(m) < LumberMill.feFor(m))
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("power")).pointing(cell(m, LumberMill.POWER), new ItemStack(Items.REDSTONE));
        List<ItemStack> made = product(m, s);
        if (made.isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("log"));
        if (!s.fits(made)) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("full")).pointing(cell(m, LumberMill.TABLES), ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.cutting", s.kind().getHoverName(),
                Component.translatable(KEY + "plan." + plan(m).name().toLowerCase(java.util.Locale.ROOT))));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        FormedStock s = LumberMill.stock(m);
        int cap = LumberMill.deckCap(m);
        List<MachinePanel.Buffer> in = List.of(new MachinePanel.Buffer(s.kind().isEmpty() ? ItemStack.EMPTY : s.kind().copyWithCount(Math.min(99, s.count())),
                s.count() / (float) Math.max(1, cap), Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.deck", s.count(), cap)));
        List<MachinePanel.Buffer> out = new ArrayList<>();
        for (ItemStack i : s.table())
            out.add(new MachinePanel.Buffer(i.copy(), i.getCount() / (float) i.getMaxStackSize(), Cue.Gauge.PROGRESS.tint, false,
                    Component.translatable(KEY + "flow.table", i.getCount(), i.getHoverName())));
        return new MachinePanel.Flow(in, progress(m), out)
                .controls(MachinePanel.Buffer.TAKE | MachinePanel.Buffer.PUT, MachinePanel.Buffer.TAKE);
    }

    static MachinePanel.Recipe recipe(FormedMachine m) {
        var stock = LumberMill.stock(m);
        if (stock.count() == 0) return MachinePanel.Recipe.NONE;
        // Each log is paid for and fitted separately, even within one pass.
        int jobs = Math.max(1, PanelControl.jobs(m, MachinePanels.upgrades(m).stats().jobs()));
        return PanelReadings.machining(stock.kind().copyWithCount(1), product(m, stock),
                m.data().getInt(LumberMill.PERIOD), LumberMill.BATCH * jobs, LumberMill.feFor(m));
    }

    /** Take a table stack out, take a stack of logs back off the deck, or load the main hand on the deck. */
    static boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        if (!(m.level() instanceof ServerLevel level)) return false;
        FormedStock s = LumberMill.stock(m);
        switch (action) {
            case MachinePanels.PUT -> {
                return LumberMill.load(m, level, s, player.getMainHandItem()) > 0;
            }
            case MachinePanels.TAKE -> {
                if (MachinePanels.OUT.equals(arg)) {
                    List<ItemStack> lifted = s.lift(value);
                    if (lifted.isEmpty()) return false;
                    lifted.forEach(i -> MachinePanels.give(player, i));
                } else {
                    if (s.count() == 0) return false;
                    int n = Math.min(s.count(), s.kind().getMaxStackSize());
                    ItemStack back = s.kind().copyWithCount(n);
                    s.use(n);
                    MachinePanels.give(player, back);
                }
                LumberMill.save(m, s);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private static BlockPos cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos).orElse(m.controllerPos());
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
