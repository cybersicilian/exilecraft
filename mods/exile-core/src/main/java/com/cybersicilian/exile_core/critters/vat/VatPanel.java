package com.cybersicilian.exile_core.critters.vat;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The cloning vat's panel and plate (#2360): on the plate, the beam charge, the feed for the next clone and the
 * growth. Flow: the sample in (set and taken at the gene reader; a click here takes it back), the creature growing
 * out. Settings are the shared Run/Hold and redstone rule. Server side.
 */
final class VatPanel {
    static final String KEY = "exile_core.cloning_vat.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);

    private VatPanel() {}

    private static float chargeShare(FormedMachine m) { return Math.min(1f, CloningVat.charge(m) / (float) CloningVat.CHARGE_FE); }

    private static float growth(FormedMachine m) { return m.data().getInt(CloningVat.GROWN) / (float) CloningVat.STEPS; }

    private static int feed(FormedMachine m) {
        IItemHandler h = CloningVat.feeder(m, m.level());
        return h == null ? 0 : CloningVat.feedCount(h);
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        int feed = feed(m);
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.REDSTONE, chargeShare(m), Long.toString(CloningVat.charge(m)), "exile_core.machine.unit.fe", KEY + "gauge.charge"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BARREL, Math.min(1f, feed / (float) CloningVat.FEED_PER_CLONE),
                        feed + "/" + CloningVat.FEED_PER_CLONE, "", KEY + "gauge.feed"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.EGG, growth(m), Math.round(growth(m) * 100) + "%", "", KEY + "gauge.growth"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (CloningVat.framed(m) && (!CloningVat.sealed(m) || m.data().getBoolean(CloningVat.SERVICE)))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED,
                    Component.literal("Close the door, then sneak-use the reader with an empty hand to service the seal."))
                    .pointing(at(m, CloningVat.READER), ItemStack.EMPTY);
        if (Genomes.genome(CloningVat.sample(m)).isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.IDLE, why("no_sample")).pointing(at(m, CloningVat.READER), new ItemStack(Genomes.SWAB.get()));
        Optional<BlockPos> vat = CloningVat.vat(m);
        if (vat.isEmpty() || !m.level().isLoaded(vat.get()) || CloningVat.occupied(m.level(), vat.get()))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("vat_full")).pointing(at(m, CloningVat.DOOR), ItemStack.EMPTY);
        if (CloningVat.charge(m) < CloningVat.STEP_FE)
            return PanelReadings.powerShortage(m,
                    MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_beam"))
                            .pointing(at(m, CloningVat.PORT), ItemStack.EMPTY));
        if (m.data().getInt(CloningVat.GROWN) == 0 && feed(m) < CloningVat.FEED_PER_CLONE)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_feed")).pointing(at(m, CloningVat.FEED_PART), feedGhost());
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("growing"));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        ItemStack sample = CloningVat.sample(m);
        Optional<Component> name = Genomes.name(sample);
        MachinePanel.Buffer in = new MachinePanel.Buffer(sample.isEmpty() ? ItemStack.EMPTY : new ItemStack(sample.getItem()), chargeShare(m), Cue.Gauge.FUEL.tint, false,
                name.map(n -> Component.translatable(KEY + "flow.sample", n)).orElseGet(() -> Component.translatable(KEY + "flow.no_sample")));
        MachinePanel.Buffer out = new MachinePanel.Buffer(ItemStack.EMPTY, growth(m), Cue.Gauge.PROGRESS.tint, false,
                name.map(n -> Component.translatable(KEY + "flow.creature", n)).orElseGet(() -> Component.translatable(KEY + "flow.empty")));
        return new MachinePanel.Flow(List.of(in), growth(m), List.of(out))
                .controls(MachinePanel.Buffer.TAKE, 0);
    }

    /** Take: the sample comes back to the player (the growth is lost). */
    static boolean act(FormedMachine m, ServerPlayer player, String action) {
        if (!MachinePanels.TAKE.equals(action)) return false;
        ItemStack held = CloningVat.sample(m);
        if (held.isEmpty()) return false;
        CloningVat.setSample(m, ItemStack.EMPTY);
        MachinePanels.give(player, held);
        return true;
    }

    /** The first item the feed tag names, shown over the barrel when it runs short. */
    private static ItemStack feedGhost() {
        return BuiltInRegistries.ITEM.getTag(CloningVat.FEED).flatMap(set -> set.stream().findFirst())
                .map(h -> new ItemStack(h.value())).orElse(ItemStack.EMPTY);
    }

    private static BlockPos at(FormedMachine m, String part) {
        return CloningVat.cell(m, part).orElse(m.controllerPos());
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
