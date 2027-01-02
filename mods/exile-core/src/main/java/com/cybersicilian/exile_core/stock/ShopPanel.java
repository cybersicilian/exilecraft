package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile.rules.work.PartsPlan;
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
 * The machine shop's panel and plate (#2337): on the plate, the rack, the bins and the charge. Flow is the rack in (a
 * click takes a stack back, a right-click loads the main hand) and the bins out; Recipe shows what the next pass of the
 * rack's metal is cut into on the plan set. Settings: Plan (plates, rods, wire, screws, kit), then the shared Run/Hold
 * and redstone rule. Server side.
 */
final class ShopPanel {
    static final String KEY = "exile_core.machine_shop.panel.";
    /** The parts plan: plates (0), rods (1), wire (2), screws (3) or a kit of all four (4). */
    static final MachineSettings.Def PLAN = new MachineSettings.Def("plan", Items.IRON_NUGGET, KEY + "plan", PartsPlan.values().length);
    static final List<MachineSettings.Def> SETTINGS = List.of(PLAN, MachineSettings.RUN, MachineSettings.REDSTONE);

    private ShopPanel() {}

    static PartsPlan plan(FormedMachine m) { return PartsPlan.of(MachineSettings.get(m, PLAN)); }

    /** Apply exactly the controller's stock, job and energy bounds. In particular,
     * do not test bin space for an eight-piece order when only two pieces are funded. */
    private static int funded(FormedMachine m, FormedStock stock) {
        return MachineShop.pass(m, stock, PanelControl.jobs(m, MachinePanels.upgrades(m).stats().jobs()), MachineShop.laserGrade(m));
    }

    private static List<ItemStack> product(FormedMachine m, FormedStock s, int pieces) {
        if (s.kind().isEmpty() || pieces <= 0 || !(m.level() instanceof ServerLevel level)) return List.of();
        return Machining.parts(level, s.kind(), plan(m), pieces, MachineShop.laserGrade(m));
    }

    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(MachineShop.PERIOD));
        long left = m.data().getLong(MachineShop.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        FormedStock s = MachineShop.stock(m);
        int cap = MachineShop.rackCap(m);
        int fe = MachineShop.charge(m);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, s.kind().isEmpty() ? Items.IRON_INGOT : s.kind().getItem(),
                        s.total() / (float) Math.max(1, cap), s.total() + "/" + cap, "", KEY + "gauge.rack"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BARREL, s.table().size() / (float) s.slots(),
                        Integer.toString(s.made()), "", KEY + "gauge.bins"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.REDSTONE, fe / (float) MachineShop.capacity(m), fe + "/" + MachineShop.capacity(m),
                        KEY + "unit.fe", KEY + "gauge.charge"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        FormedStock s = MachineShop.stock(m);
        if (s.count() == 0) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("empty")).pointing(cell(m, MachineShop.RACK), MetalStock.ingotSample());
        if (!MachineShop.laserGrade(m) && Machining.bar(s.kind(), false) == null && Machining.bar(s.kind(), true) != null)
            return com.cybersicilian.exile_core.multiblock.form.Fittings.required(m, "laser", KEY + "why.laser");
        if (!MachineShop.toolAllows(m, plan(m)))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.literal("Installed tool does not match the selected plan"))
                    .pointing(cell(m, MachineShop.LATHE), MachineShop.tool(m));
        int n = funded(m, s);
        if (n == 0)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("power")).pointing(cell(m, MachineShop.POWER), new ItemStack(Items.REDSTONE));
        List<ItemStack> made = product(m, s, n);
        if (made.isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("stock"));
        if (!s.fits(made)) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("full")).pointing(cell(m, MachineShop.BINS), ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.cutting", s.kind().getHoverName(),
                s.kind().getItem() instanceof Machining.Blank ? made.getFirst().getHoverName()
                        : Component.translatable(KEY + "plan." + plan(m).name().toLowerCase(java.util.Locale.ROOT))));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        FormedStock s = MachineShop.stock(m);
        int cap = MachineShop.rackCap(m);
        List<MachinePanel.Buffer> in = List.of(new MachinePanel.Buffer(s.kind().isEmpty() ? ItemStack.EMPTY : s.kind().copyWithCount(Math.min(99, s.count())),
                s.count() / (float) Math.max(1, cap), Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.rack", s.count(), cap)));
        List<MachinePanel.Buffer> out = new ArrayList<>();
        for (ItemStack i : s.table())
            out.add(new MachinePanel.Buffer(i.copy(), i.getCount() / (float) i.getMaxStackSize(), Cue.Gauge.PROGRESS.tint, false,
                    Component.translatable(KEY + "flow.bin", i.getCount(), i.getHoverName())));
        return s.withReserves(new MachinePanel.Flow(in, progress(m), out)
                .controls(MachinePanel.Buffer.TAKE | MachinePanel.Buffer.PUT, MachinePanel.Buffer.TAKE));
    }

    static MachinePanel.Recipe recipe(FormedMachine m) {
        var stock = MachineShop.stock(m);
        if (stock.count() == 0) return MachinePanel.Recipe.NONE;
        // With an empty battery, show the smallest payable job and its shortfall.
        // The START/STOP state is independent of this prospective bill.
        int n = Math.max(1, funded(m, stock));
        return PanelReadings.machining(stock.kind().copyWithCount(n), product(m, stock, n),
                m.data().getInt(MachineShop.PERIOD), 1, Math.multiplyExact(n, MachineShop.toolFeFor(m, plan(m))));
    }

    /** Take a bin stack out, take a stack of bar stock back off the rack, or load the main hand on the rack. */
    static boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        if (!(m.level() instanceof ServerLevel level)) return false;
        FormedStock s = MachineShop.stock(m);
        switch (action) {
            case MachinePanels.PUT -> {
                return MachineShop.load(m, level, s, player.getMainHandItem(), MachineShop.laserGrade(m)) > 0;
            }
            case MachinePanels.TAKE -> {
                if (MachinePanels.OUT.equals(arg)) {
                    List<ItemStack> lifted = s.lift(value);
                    if (lifted.isEmpty()) return false;
                    lifted.forEach(i -> MachinePanels.give(player, i));
                } else {
                    ItemStack back = s.take(value);
                    if (back.isEmpty()) return false;
                    MachinePanels.give(player, back);
                }
                MachineShop.save(m, s);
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
