package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.FireRules;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The formed kiln's panel and plate (#2582): pieces against room, fuel against the firing's need and the firing's
 * progress on the plate; the pieces, the fuel and the fired pieces in Flow; what each piece fires into in Recipe;
 * Run/Hold and redstone in Settings, which shut the damper ({@link KilnHatchBlockEntity#damp}). From the panel a click
 * on a fired piece takes it out and a right-click puts the main-hand stack in, as the hatch takes it. Server side.
 */
final class KilnPanel {
    static final String KEY = "exile_core.kiln.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE, KilnYard.SETTING);

    private KilnPanel() {}

    static Optional<KilnHatchBlockEntity> hatch(FormedMachine m) {
        return KeptUse.pos(m, KilnForm.HATCH).flatMap(p -> m.level().getBlockEntity(p) instanceof KilnHatchBlockEntity k
                ? Optional.of(k) : Optional.empty());
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        Optional<KilnHatchBlockEntity> found = hatch(m);
        if (found.isEmpty()) return List.of();
        KilnHatchBlockEntity k = found.get();
        int room = Math.max(1, k.room());
        float fuel = k.lit() || k.fired() ? 1f : Math.min(1f, k.energy() / (float) Math.max(1, k.need()));
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.CLAY_BALL, Math.min(1f, k.pieceCount() / (float) room),
                        k.pieceCount() + "/" + room, "", KEY + "gauge.pieces"),
                new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.CHARCOAL, fuel, Math.round(fuel * 100) + "%", "", KEY + "gauge.fuel"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, k.fired() ? 1f : k.progress(),
                        k.lit() ? Tell.Figure.time(k.burnLeft()) : k.fired() ? "100%" : "-", "", KEY + "gauge.firing"));
    }

    static MachinePanel.State state(FormedMachine m) {
        Optional<KilnHatchBlockEntity> found = hatch(m);
        if (found.isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable("exile_core.machine.why.unknown"));
        KilnHatchBlockEntity k = found.get();
        BlockPos at = k.getBlockPos();
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (k.fired()) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("fired")).pointing(at, ItemStack.EMPTY);
        if (k.lit()) return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.firing", Tell.Figure.time(k.burnLeft())));
        if (k.box() == null) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("open")).pointing(at, ItemStack.EMPTY);
        if (k.pieces().isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_pieces")).pointing(at, first(Cue.of(PotteryRegistry.FIRABLE)));
        int need = k.need(), min = FuelTable.kilnMinKindling();
        if (k.kindling() < min) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("kindling")).pointing(at, first(Cue.of(PotteryRegistry.KINDLING)));
        if (!FireRules.kilnReady(k.energy(), need, k.kindling(), min))
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("fuel")).pointing(at, new ItemStack(Items.CHARCOAL));
        return MachinePanel.State.of(MachinePanel.Kind.IDLE, why("light")).pointing(at, first(Cue.of(PotteryRegistry.IGNITERS)));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        Optional<KilnHatchBlockEntity> found = hatch(m);
        if (found.isEmpty()) return MachinePanel.Flow.NONE;
        KilnHatchBlockEntity k = found.get();
        List<MachinePanel.Buffer> in = new ArrayList<>();
        List<MachinePanel.Buffer> out = new ArrayList<>();
        int room = Math.max(1, k.room());
        for (ItemStack s : k.pieces()) {
            MachinePanel.Buffer b = new MachinePanel.Buffer(s.copy(), Math.min(1f, s.getCount() / (float) room), Cue.Gauge.FILL.tint, false,
                    Component.translatable(KEY + (k.fired() ? "flow.fired" : "flow.piece")));
            (k.fired() ? out : in).add(b);
        }
        if (in.isEmpty()) in.add(new MachinePanel.Buffer(ItemStack.EMPTY, 0f, Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.empty")));
        float fuel = Math.min(1f, k.energy() / (float) Math.max(1, k.need()));
        ItemStack shown = k.fuel().isEmpty() ? ItemStack.EMPTY : k.fuel().get(0).copy();
        in.add(new MachinePanel.Buffer(shown, k.lit() ? 1f : fuel, Cue.Gauge.FUEL.tint, false, Component.translatable(KEY + "flow.fuel")));
        return new MachinePanel.Flow(in, k.fired() ? 1f : k.progress(), out)
                .controls(MachinePanel.Buffer.PUT, MachinePanel.Buffer.TAKE);
    }

    /** What each kind of piece in the chamber fires into. */
    static MachinePanel.Recipe recipe(FormedMachine m) {
        Optional<KilnHatchBlockEntity> found = hatch(m);
        if (found.isEmpty() || found.get().fired()) return MachinePanel.Recipe.NONE;
        List<ItemStack> queue = new ArrayList<>();
        for (ItemStack s : found.get().pieces()) {
            PotteryTables.Firing f = KilnRecipes.firing(m.level(), s, true);
            if (f != null) queue.add(new ItemStack(BuiltInRegistries.ITEM.get(f.result()), Math.max(1, f.count() * s.getCount())));
        }
        return queue.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(queue, false);
    }

    /** Take a fired stack out; put the main-hand stack in (a piece while loading, else fuel), as the hatch would. */
    static boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        Optional<KilnHatchBlockEntity> found = hatch(m);
        if (found.isEmpty()) return false;
        KilnHatchBlockEntity k = found.get();
        switch (action) {
            case MachinePanels.TAKE -> {
                ItemStack s = MachinePanels.OUT.equals(arg) ? k.takeFired(value) : ItemStack.EMPTY;
                MachinePanels.give(player, s);
                return !s.isEmpty();
            }
            case MachinePanels.PUT -> {
                ItemStack held = player.getMainHandItem();
                return !held.isEmpty() && k.offer(Worker.of(player), held);
            }
            default -> {
                return false;
            }
        }
    }

    private static ItemStack first(ItemStack[] options) {
        return options.length == 0 ? ItemStack.EMPTY : options[0].copyWithCount(1);
    }

    private static Component why(String id) {
        return Component.translatable(KEY + "why." + id);
    }
}
