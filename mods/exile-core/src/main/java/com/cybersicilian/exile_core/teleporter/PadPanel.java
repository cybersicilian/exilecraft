package com.cybersicilian.exile_core.teleporter;

import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The teleporter pad's panel and plate (#2345): on the plate, the beam charge, the sends it holds for one body on this
 * trip, and the trip's length. Flow: the key in (set and taken at the socket; a click here takes it back), the paired
 * pad out. Settings are the shared Run/Hold and redstone rule, which hold the pad from sending. Server side.
 */
final class PadPanel {
    static final String KEY = "exile_core.teleporter_pad.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);
    /** Oritech's laser arm, the ghost an uncharged port asks for. */
    private static final ResourceLocation LASER_ARM = ResourceLocation.fromNamespaceAndPath("oritech", "laser_arm_block");

    private PadPanel() {}

    static float chargeShare(FormedMachine m) { return Math.min(1f, TeleporterPad.charge(m) / (float) TeleporterPad.CHARGE_FE); }

    /** The pairing as the panel reads it: never loads the far pad's chunk. */
    private static TeleporterPad.Link link(FormedMachine m) {
        return m.level() instanceof ServerLevel level ? TeleporterPad.link(m, level, false) : TeleporterPad.Link.of(TeleporterPad.Pairing.NO_KEY);
    }

    /** The trip's length in blocks, when paired. */
    private static Optional<Double> trip(FormedMachine m, TeleporterPad.Link link) {
        return link.partner() == null ? Optional.empty() : Optional.of(TeleporterPad.distance(m.controllerPos(), link.partner()));
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        TeleporterPad.Link link = link(m);
        Optional<Double> trip = trip(m, link);
        long charge = TeleporterPad.charge(m);
        long cost = Math.max(1, TeleporterPad.sendFe(m, trip.orElse(0d)));
        long sends = charge / cost;
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.REDSTONE, chargeShare(m), Long.toString(charge), "exile_core.machine.unit.fe", KEY + "gauge.charge"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.ENDER_PEARL, Math.min(1f, charge / (float) cost), Long.toString(sends), "", KEY + "gauge.sends"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.COMPASS, trip.isPresent() ? 1f : 0f,
                        trip.map(d -> Long.toString(Math.round(d))).orElse("-"), KEY + "unit.blocks", KEY + "gauge.trip"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        BlockPos socket = at(m, TeleporterPad.SOCKET);
        if (!(m.level() instanceof ServerLevel server)) return MachinePanel.State.of(MachinePanel.Kind.IDLE, why("unloaded"));
        var phase = PadTransit.phase(m, server);
        var text = why(phase.name().toLowerCase(Locale.ROOT));
        return switch (phase) {
            case SENDING, RECEIVING -> MachinePanel.State.of(MachinePanel.Kind.WORKING, text);
            case NO_KEY -> MachinePanel.State.of(MachinePanel.Kind.BLOCKED, text).pointing(socket, ItemStack.EMPTY);
            case NO_PARTNER, CROSSED -> MachinePanel.State.of(MachinePanel.Kind.BLOCKED, text).pointing(socket, TeleporterPad.key(m));
            case NO_BEAM -> PanelReadings.powerShortage(m,
                    MachinePanel.State.of(MachinePanel.Kind.STARVED, text).pointing(m.controllerPos(), laserGhost()));
            case FAR_DARK -> {
                var far = link(m).partner();
                boolean unavailable = far != null && TeleporterPad.pad(server, far, false)
                        .map(remote -> FormedBeams.receiverUnavailable(remote.definition())).orElse(false);
                yield MachinePanel.State.of(MachinePanel.Kind.STARVED, unavailable ? why("far_unavailable") : text);
            }
            case NO_ROOM, FAR_HELD, BUSY -> MachinePanel.State.of(MachinePanel.Kind.BLOCKED, text);
            case UNLOADED -> MachinePanel.State.of(MachinePanel.Kind.IDLE, text);
            case HELD -> MachineSettings.stopped(m);
            default -> MachinePanel.State.of(MachinePanel.Kind.IDLE, why("ready"));
        };
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        ItemStack key = TeleporterPad.key(m);
        TeleporterPad.Link link = link(m);
        BlockPos far = link.partner();
        MachinePanel.Buffer in = new MachinePanel.Buffer(key, key.isEmpty() ? 0f : 1f, Cue.Gauge.FILL.tint, false,
                key.isEmpty() ? Component.translatable(KEY + "flow.no_key") : Component.translatable(KEY + "flow.key", key.getHoverName()));
        Component where = far != null ? Component.translatable(KEY + "flow.partner", far.getX(), far.getY(), far.getZ())
                : Component.translatable(KEY + "flow.unpaired." + link.pairing().name().toLowerCase(Locale.ROOT));
        MachinePanel.Buffer out = new MachinePanel.Buffer(ItemStack.EMPTY, far != null ? 1f : 0f, Cue.Gauge.PROGRESS.tint, false, where);
        return new MachinePanel.Flow(List.of(in), chargeShare(m), List.of(out))
                .controls(MachinePanel.Buffer.TAKE, 0);
    }

    /** Take: the key comes back to the player, and the pad leaves its pair. */
    static boolean act(FormedMachine m, ServerPlayer player, String action) {
        if (!MachinePanels.TAKE.equals(action) || !(m.level() instanceof ServerLevel level)) return false;
        ItemStack held = TeleporterPad.key(m);
        if (held.isEmpty()) return false;
        TeleporterPad.setKey(m, level, ItemStack.EMPTY);
        MachinePanels.give(player, held);
        return true;
    }

    /** The laser an uncharged port asks for; empty without Oritech. */
    private static ItemStack laserGhost() {
        return BuiltInRegistries.ITEM.getOptional(LASER_ARM).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    private static BlockPos at(FormedMachine m, String part) {
        return TeleporterPad.cell(m, part).orElse(m.controllerPos());
    }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
