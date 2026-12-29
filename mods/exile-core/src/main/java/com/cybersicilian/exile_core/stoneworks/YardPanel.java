package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The stoneworks yard's panel and plate (#2358): on the plate, the bed, the tables and the drive's speed. Flow is the
 * bed in (a click takes a stack back, a right-click loads the main hand) and the tables out (a click takes that stack);
 * Recipe shows what the bed's stone becomes as set. Settings: Form (bricks, polished, tiles), then the shared Run/Hold
 * and redstone rule. Server side.
 */
final class YardPanel {
    static final String KEY = "exile_core.stoneworks_yard.panel.";
    /** What the saw cuts the stone to: bricks (0), polished (1) or tiles (2). */
    static final MachineSettings.Def FORM = new MachineSettings.Def("form", Items.STONE_BRICKS, KEY + "form", StoneDressing.Form.values().length);
    static final List<MachineSettings.Def> SETTINGS = List.of(FORM, MachineSettings.RUN, MachineSettings.REDSTONE);
    private static final ResourceLocation SHAFT = ResourceLocation.fromNamespaceAndPath("create", "shaft");

    private YardPanel() {}

    static StoneDressing.Form form(FormedMachine m) { return StoneDressing.Form.of(MachineSettings.get(m, FORM)); }

    private static YardStore store(FormedMachine m) { return YardStore.read(m.data(), m.level().registryAccess()); }

    private static ItemStack product(FormedMachine m, YardStore y) {
        return StoneDressing.product(m.level(), StoneYard.ID, y.kind(), form(m));
    }

    static float progress(FormedMachine m) {
        int period = Math.max(1, m.data().getInt(StoneYard.PERIOD));
        long left = m.data().getLong(StoneYard.NEXT) - m.level().getGameTime();
        return Math.max(0f, Math.min(1f, 1f - left / (float) period));
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        YardStore y = store(m);
        int cap = StoneYard.bedCap(m);
        float rpm = StoneYard.speed(m);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, y.kind().isEmpty() ? Items.COBBLESTONE : y.kind().getItem(),
                        y.count() / (float) Math.max(1, cap), y.count() + "/" + cap, "", KEY + "gauge.bed"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.STONE_BRICKS, y.tables().size() / (float) YardStore.TABLE_SLOTS,
                        Integer.toString(y.dressed()), "", KEY + "gauge.tables"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.STONECUTTER, Math.min(1f, rpm / 256f), Integer.toString(Math.round(rpm)),
                        KEY + "unit.rpm", KEY + "gauge.drive"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        YardStore y = store(m);
        if (StoneYard.speed(m) < StoneYard.MIN_RPM) {
            BlockPos drive = m.layout().cellsOf(StoneYard.DRIVE).stream().findFirst().map(m::worldPos).orElse(m.controllerPos());
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("drive")).pointing(drive, new ItemStack(BuiltInRegistries.ITEM.get(SHAFT)));
        }
        if (y.count() == 0) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("empty")).pointing(cell(m, StoneYard.BED), new ItemStack(Items.COBBLESTONE));
        ItemStack product = product(m, y);
        if (product.isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("form"));
        if (y.room(product) <= 0) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("full")).pointing(cell(m, StoneYard.TABLES), ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.dressing", y.kind().getHoverName(), product.getHoverName()));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        YardStore y = store(m);
        int cap = StoneYard.bedCap(m);
        List<MachinePanel.Buffer> in = List.of(new MachinePanel.Buffer(y.kind().isEmpty() ? ItemStack.EMPTY : y.kind().copyWithCount(Math.min(99, y.count())),
                y.count() / (float) Math.max(1, cap), Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.bed", y.count(), cap)));
        List<MachinePanel.Buffer> out = new ArrayList<>();
        for (ItemStack s : y.tables())
            out.add(new MachinePanel.Buffer(s.copy(), s.getCount() / (float) s.getMaxStackSize(), Cue.Gauge.PROGRESS.tint, false,
                    Component.translatable(KEY + "flow.table", s.getCount(), s.getHoverName())));
        return new MachinePanel.Flow(in, progress(m), out)
                .controls(MachinePanel.Buffer.TAKE | MachinePanel.Buffer.PUT, MachinePanel.Buffer.TAKE);
    }

    static MachinePanel.Recipe recipe(FormedMachine m) {
        ItemStack product = product(m, store(m));
        return product.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(List.of(product), false);
    }

    /** Take a table stack out, take the bed back a stack, or load the main hand on the bed. */
    static boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        if (!(m.level() instanceof ServerLevel level)) return false;
        YardStore y = store(m);
        switch (action) {
            case MachinePanels.PUT -> {
                return StoneYard.load(m, level, y, player.getMainHandItem()) > 0;
            }
            case MachinePanels.TAKE -> {
                if (MachinePanels.OUT.equals(arg)) {
                    List<ItemStack> lifted = y.lift(value);
                    if (lifted.isEmpty()) return false;
                    lifted.forEach(s -> MachinePanels.give(player, s));
                } else {
                    if (y.count() == 0) return false;
                    int n = Math.min(y.count(), y.kind().getMaxStackSize());
                    ItemStack back = y.kind().copyWithCount(n);
                    y.use(n);
                    MachinePanels.give(player, back);
                }
                StoneYard.save(m, level, y);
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
