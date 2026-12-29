package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile.rules.pottery.BlastRules;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.pottery.KilnRecipes;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The formed bloomery's panel and plate (#2582): hearth heat, fuel and the charge against the shaft's room on the
 * plate; the charge and fuel in, the smelt's progress and the metal waiting in Flow; what the charge smelts into in
 * Recipe; Run/Hold and redstone in Settings, which shut the tuyere ({@link BlastFurnaceBlockEntity#shut(boolean)}).
 * From the panel a click on the metal taps it and a right-click charges the main-hand stack. Server side.
 */
final class BloomeryPanel {
    static final String KEY = "exile_core.bloomery.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);

    private BloomeryPanel() {}

    static Optional<BlastFurnaceBlockEntity> hearth(FormedMachine m) {
        return KeptUse.pos(m, BloomeryForm.TAPHOLE).flatMap(p -> m.level().getBlockEntity(p) instanceof BlastFurnaceBlockEntity b
                ? Optional.of(b) : Optional.empty());
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        Optional<BlastFurnaceBlockEntity> found = hearth(m);
        if (found.isEmpty()) return List.of();
        BlastFurnaceBlockEntity b = found.get();
        float fuel = b.fuel() / (float) BlastFurnaceBlockEntity.maxFuel();
        int room = Math.max(1, b.chargeRoom());
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.HEAT, Items.BLAZE_POWDER, heat(b), Long.toString(Math.round(b.celsius())),
                        "exile_core.machine.unit.celsius", KEY + "gauge.heat"),
                new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.CHARCOAL, Math.min(1f, fuel), Math.round(fuel * 100) + "%", "", KEY + "gauge.fuel"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.RAW_IRON, Math.min(1f, b.chargeCount() / (float) room),
                        b.chargeCount() + "/" + room, "", KEY + "gauge.charge"));
    }

    static MachinePanel.State state(FormedMachine m) {
        Optional<BlastFurnaceBlockEntity> found = hearth(m);
        if (found.isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable("exile_core.machine.why.unknown"));
        BlastFurnaceBlockEntity b = found.get();
        BlockPos at = b.getBlockPos();
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (b.height() < BlastRules.MIN_HEIGHT) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("open")).pointing(at.above(), ItemStack.EMPTY);
        if (b.charge().isEmpty() && !b.metal().isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("tap")).pointing(at, ItemStack.EMPTY);
        BlockPos throat = part(m, BloomeryForm.THROAT).orElse(at);
        if (b.fuel() <= 0) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("fuel")).pointing(throat, first(Cue.of(SmeltingRegistry.BLAST_FUELS)));
        if (b.charge().isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("ore")).pointing(throat, new ItemStack(Items.RAW_IRON));
        if (BlastRules.smelting(b.celsius())) return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("smelting"));
        if (b.blast() <= 0) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("blast"))
                .pointing(part(m, BloomeryForm.BELLOWS).orElse(at), new ItemStack(AlchemyRegistry.BELLOWS.get()));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("heating"));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        Optional<BlastFurnaceBlockEntity> found = hearth(m);
        if (found.isEmpty()) return MachinePanel.Flow.NONE;
        BlastFurnaceBlockEntity b = found.get();
        int room = Math.max(1, b.chargeRoom());
        List<MachinePanel.Buffer> in = new ArrayList<>();
        for (ItemStack s : b.charge())
            in.add(new MachinePanel.Buffer(s.copy(), Math.min(1f, s.getCount() / (float) room), Cue.Gauge.FILL.tint, false,
                    Component.translatable(KEY + "flow.charge")));
        if (in.isEmpty()) in.add(new MachinePanel.Buffer(ItemStack.EMPTY, 0f, Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.empty")));
        in.add(new MachinePanel.Buffer(ItemStack.EMPTY, Math.min(1f, b.fuel() / (float) BlastFurnaceBlockEntity.maxFuel()), Cue.Gauge.FUEL.tint,
                false, Component.translatable(KEY + "flow.fuel")));
        List<MachinePanel.Buffer> out = new ArrayList<>();
        for (ItemStack s : b.metal())
            out.add(new MachinePanel.Buffer(s.copy(), 0f, Cue.Gauge.HEAT.tint, false, Component.translatable(KEY + "flow.metal")));
        return new MachinePanel.Flow(in, b.smeltProgress(), out)
                .controls(MachinePanel.Buffer.PUT, MachinePanel.Buffer.TAKE);
    }

    /** What each ore in the charge smelts into, in the order it goes. */
    static MachinePanel.Recipe recipe(FormedMachine m) {
        Optional<BlastFurnaceBlockEntity> found = hearth(m);
        if (found.isEmpty()) return MachinePanel.Recipe.NONE;
        List<ItemStack> queue = new ArrayList<>();
        for (ItemStack s : found.get().charge()) {
            ItemStack out = KilnRecipes.metal(m.level(), s);
            if (!out.isEmpty()) queue.add(out.copyWithCount(Math.max(1, out.getCount() * s.getCount())));
        }
        return queue.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(queue, false);
    }

    /** Tap a metal stack; charge the main-hand stack (ore or fuel), as dropping it down the throat would. */
    static boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        Optional<BlastFurnaceBlockEntity> found = hearth(m);
        if (found.isEmpty()) return false;
        BlastFurnaceBlockEntity b = found.get();
        switch (action) {
            case MachinePanels.TAKE -> {
                ItemStack s = MachinePanels.OUT.equals(arg) ? b.tap(Worker.of(player), value) : ItemStack.EMPTY;
                MachinePanels.give(player, s);
                return !s.isEmpty();
            }
            case MachinePanels.PUT -> {
                ItemStack held = player.getMainHandItem();
                return !held.isEmpty() && b.offer(Worker.of(player), held);
            }
            default -> {
                return false;
            }
        }
    }

    private static float heat(BlastFurnaceBlockEntity b) {
        return (float) Math.max(0, Math.min(1, (b.celsius() - BlastRules.AMBIENT) / (BlastRules.PEAK - BlastRules.AMBIENT)));
    }

    private static Optional<BlockPos> part(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    private static ItemStack first(ItemStack[] options) {
        return options.length == 0 ? ItemStack.EMPTY : options[0].copyWithCount(1);
    }

    private static Component why(String id) {
        return Component.translatable(KEY + "why." + id);
    }
}
