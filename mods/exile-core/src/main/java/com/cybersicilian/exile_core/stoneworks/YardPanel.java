package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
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

    static float progress(FormedMachine m) { return YardDrive.progress(m); }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        YardStore y = store(m);
        int cap = StoneYard.bedCap(m);
        float speed = StoneYard.speed(m);
        float rpm = Float.isFinite(speed) ? speed : 0f;
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, y.kind().isEmpty() ? Items.COBBLESTONE : y.kind().getItem(),
                        y.total() / (float) Math.max(1, cap), y.total() + "/" + cap, "", KEY + "gauge.bed"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.STONE_BRICKS, y.tables().size() / (float) YardStore.TABLE_SLOTS,
                        Integer.toString(y.dressed()), "", KEY + "gauge.tables"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.STONECUTTER, Math.min(1f, rpm / 256f), Integer.toString(Math.round(rpm)),
                        KEY + "unit.rpm", KEY + "gauge.drive"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        YardStore y = store(m);
        float rpm = StoneYard.speed(m);
        if (!Float.isFinite(rpm) || rpm < StoneYard.MIN_RPM) {
            BlockPos drive = m.layout().cellsOf(StoneYard.DRIVE).stream().findFirst().map(m::worldPos).orElse(m.controllerPos());
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("drive")).pointing(drive, new ItemStack(BuiltInRegistries.ITEM.get(SHAFT)));
        }
        if (OrderBook.enabled(m)) return OrderBook.state(m);
        if (y.count() == 0) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("empty")).pointing(cell(m, StoneYard.BED), new ItemStack(Items.COBBLESTONE));
        ItemStack product = product(m, y);
        if (product.isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("form"));
        if (y.room(product) <= 0) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("full")).pointing(cell(m, StoneYard.TABLES), ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.dressing", y.kind().getHoverName(), product.getHoverName()));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        return YardItems.ports(m).flow(progress(m));
    }

    static MachinePanel.Recipe recipe(FormedMachine m) {
        ItemStack product = product(m, store(m));
        return product.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(List.of(product), false);
    }

    static boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return m.level() instanceof ServerLevel && YardItems.ports(m).act(player,action,arg,value);
    }

    private static BlockPos cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos).orElse(m.controllerPos());
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
