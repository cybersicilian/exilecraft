package com.cybersicilian.exile_tinkers.forge.trip;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.ForgeTable;
import com.cybersicilian.exile_tinkers.forge.Heat;
import com.cybersicilian.exile_tinkers.forge.Work;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlockEntity;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * The trip-hammer forge's panel and plate (#2552): heat and drive speed on the plate; the piece on the anvil, its heat
 * and how far it is drawn in Flow; the part it becomes in Recipe; Run/Hold, redstone and pace in Settings. The Record
 * counts blows. Read on the server only, by {@link TripHammerForge}'s {@link com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource} methods.
 */
final class TripHammerPanel {
    static final String KEY = "exile_tinkers.trip_hammer.";
    /** Every cam turn (0) or every second turn (1): half the blows for a smith who wants time between them. */
    static final MachineSettings.Def PACE = new MachineSettings.Def("pace", Items.CLOCK, KEY + "pace", 2);
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE, PACE);
    /** The drive's top speed, for the dial: Create's fastest. */
    static final float TOP_RPM = 256f;
    private static final ResourceLocation COGWHEEL = ResourceLocation.fromNamespaceAndPath("create", "cogwheel");

    private TripHammerPanel() {}

    static List<MachinePanel.Gauge> gauges(FormedMachine machine) {
        double celsius = TripHammerForge.hearth(machine).celsius();
        float rpm = Math.abs(TripHammerForge.speed(machine));
        Item cog = BuiltInRegistries.ITEM.getOptional(COGWHEEL).orElse(Items.CLOCK);
        // The real period includes the pace setting, minimum stroke interval and upgrades.
        int period = Math.max(0, machine.data().getInt(TripHammerForge.PERIOD));
        long elapsed = machine.level().getGameTime() - machine.data().getLong(TripHammerForge.STRUCK);
        float phase = period == 0 ? 0 : Math.clamp(elapsed / (float) period, 0f, 1f);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.HEAT, Items.BLAZE_POWDER, (float) (celsius / HeatLevel.BLAZING.celsius()),
                        Long.toString(Math.round(celsius)), "exile_core.machine.unit.celsius", KEY + "gauge.heat"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, cog, Math.min(1f, rpm / TOP_RPM), Integer.toString(Math.round(rpm)),
                        "exile_core.machine.unit.rpm", KEY + "gauge.speed"),
                SmithyHub.gauge(machine),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, phase, Integer.toString(period),
                        "exile_core.machine.unit.ticks", "exile_core.machine.reading.interval"));
    }

    static MachinePanel.State state(FormedMachine machine) {
        Level level = machine.level();
        BlockPos anvil = TripHammerForge.anvil(machine);
        if (!MachineSettings.running(machine)) {
            String why = MachineSettings.get(machine, MachineSettings.RUN) == 1 ? "held" : "signal";
            return MachinePanel.State.of(MachinePanel.Kind.IDLE, why(why));
        }
        Optional<MachinePanel.State> stopped = SmithyHub.stopped(machine);   // a hub job that needs a hand (#2674)
        if (stopped.isPresent()) {
            return stopped.get();
        }
        if (TripHammerForge.speed(machine) <= 0f) {
            return MachinePanel.State.of(MachinePanel.Kind.IDLE, why("still")).pointing(TripHammerForge.drive(machine), ItemStack.EMPTY);
        }
        ItemStack metal = level.getBlockEntity(anvil) instanceof WorkpieceBlockEntity piece ? piece.piece() : ItemStack.EMPTY;
        if (metal.isEmpty()) {
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_piece")).pointing(anvil, new ItemStack(Items.IRON_INGOT));
        }
        Work work = metal.get(Forge.WORK.get());
        Optional<ForgeTable.Metal> kind = ForgeTable.metalFor(metal);
        if (work == null || kind.isEmpty()) {
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_part")).pointing(anvil, ItemStack.EMPTY);
        }
        if (work.draw().done()) {
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("done")).pointing(anvil, ItemStack.EMPTY);
        }
        if (!TripHammerForge.workable(metal, kind.get(), level.getGameTime())) {
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("cold")).pointing(TripHammerForge.hearthPos(machine), metal.copyWithCount(1));
        }
        if (level.getNearestPlayer(anvil.getX() + 0.5, anvil.getY() + 0.5, anvil.getZ() + 0.5, TripHammerForge.SMITH_REACH,
                EntitySelector.NO_SPECTATORS) == null) {
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("no_smith")).pointing(anvil, ItemStack.EMPTY);
        }
        int period = machine.data().getInt(TripHammerForge.PERIOD);
        int perMinute = period > 0 ? Math.round(TripHammerForge.TICKS_PER_MINUTE / period) : 0;
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.working", perMinute));
    }

    static MachinePanel.Flow flow(FormedMachine machine) {
        Level level = machine.level();
        ItemStack metal = level.getBlockEntity(TripHammerForge.anvil(machine)) instanceof WorkpieceBlockEntity piece
                ? piece.piece() : ItemStack.EMPTY;
        if (metal.isEmpty()) {
            return new MachinePanel.Flow(List.of(new MachinePanel.Buffer(ItemStack.EMPTY, 0f, Cue.Gauge.HEAT.tint, false,
                    Component.translatable(KEY + "flow.empty"))), 0f, List.of());
        }
        Optional<ForgeTable.Metal> kind = ForgeTable.metalFor(metal);
        double temp = Heat.of(metal, level.getGameTime());
        float heat = kind.map(k -> (float) Math.min(1.0, temp / Math.max(1.0, k.workTemp()))).orElse(0f);
        MachinePanel.Buffer in = new MachinePanel.Buffer(metal.copy(), heat, Cue.Gauge.HEAT.tint, false,
                Component.translatable(KEY + "flow.piece", Math.round(temp)));
        Work work = metal.get(Forge.WORK.get());
        if (work == null) return new MachinePanel.Flow(List.of(in), 0f, List.of());
        int whole = Math.max(1, work.draw().piece().count());
        float drawn = Math.min(1f, work.draw().metal().count() / (float) whole);
        MachinePanel.Buffer out = new MachinePanel.Buffer(part(work), 0f, 0, false, Component.translatable(KEY + "flow.part"));
        return new MachinePanel.Flow(List.of(in), drawn, List.of(out));
    }

    private static ItemStack part(Work work) {
        return TinkersParts.part(work.result(), work.material());
    }

    private static Component why(String id) {
        return Component.translatable(KEY + "why." + id);
    }
}
