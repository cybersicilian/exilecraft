package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.ChargeRequest;
import com.cybersicilian.exile.rules.wiring.ChargeSignal;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings.Def;
import com.cybersicilian.exile_core.wiring.ChargeCircuit;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** All fitted faces share the machine settings. Only the strongest face supplies a batch limit.
 * Reads and requests are transient, never saved as authority to run after a reload. */
public final class PanelControl {
    private static final String KEY = "exile_core.panel.control.";
    private static Def option(String id, Item icon, int size) {
        return new Def("panel_" + id, icon, KEY + id, size);
    }
    static final Def REQUEST = option("request", Items.COMPARATOR, 2);
    static final Def BAND = option("band", Items.REPEATER, 4);
    static final Def SOURCE = option("source", Items.REDSTONE, 1 + WireColour.values().length);
    static final Def DELAY = option("delay", Items.CLOCK, 4);
    static final Def JOIN = option("join", Items.REDSTONE_TORCH, 3);
    static final Def LEAD = option("lead", Items.SPYGLASS, 4);
    private static final int[] LOW = {20, 10, 35, 60}, HIGH = {80, 40, 65, 90};
    private static final int[] DELAYS = {0, 20, 100, 200}, LEADS = {0, 300, 600, 1200};

    private record Face(BlockPos at, Direction side, PanelGrade grade) {}
    private record Policy(Face lead, int band, int source, int delay, int join, int forecast) {}
    private Policy last;
    private ChargeRequest primary = new ChargeRequest(), secondary = new ChargeRequest();
    private Face input;

    private static List<Face> faces(FormedMasterBlockEntity m) {
        var level = m.level();
        if (level == null || level.isClientSide || m.frameOffsets().isEmpty()) return List.of();
        var result = new ArrayList<Face>();
        for (var offset : m.frameOffsets()) {
            var at = m.controllerPos().offset(offset);
            if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || !part.fitted() || !part.masterPos().equals(m.controllerPos())) continue;
            for (var side : part.rack().faces()) {
                var module = part.rack().module(side);
                if (module != null && module.role() == FrameSocket.Role.PANEL
                        && FrameSocket.allows(m, at, module.role(), side))
                    result.add(new Face(at, side, module.grade()));
            }
        }
        return result;
    }

    private static Face best(List<Face> faces) {
        Face lead = null;
        for (var face : faces)
            if (lead == null || face.grade.compareTo(lead.grade) > 0) lead = face;
        return lead;
    }

    private static int limit(FormedMasterBlockEntity m, Face face) {
        if (face == null || face.grade.lanes == 1) return 1;
        return Math.min(face.grade.lanes, FormBehaviours.of(m.definition())
                .map(FormedBehaviour::maxPanelLanes).orElse(1));
    }

    record Capacity(PanelGrade grade, int channels, int active) {}

    static Capacity capacity(FormedMasterBlockEntity m) {
        var face = best(faces(m));
        if (face == null || face.grade == PanelGrade.PRIMITIVE) return null;
        int channels = limit(m, face);
        int active = channels == 1 ? 1 : lanes(m, channels, MachinePanels.upgrades(m).stats().jobs());
        return new Capacity(face.grade, channels, active);
    }

    private static Def cap(int limit) {
        return new Def("panel_lanes_" + limit, Items.PISTON, KEY + "lanes", 1 + Integer.numberOfTrailingZeros(limit));
    }

    /** Conventional builds keep their original chamber rules. On a modular build each
     * extra batch needs both a physical processing chamber and a controller channel. */
    public static boolean modular(FormedMachine machine) {
        return machine instanceof FormedMasterBlockEntity m && !m.frameOffsets().isEmpty();
    }

    public static int jobs(FormedMachine machine, int installedJobs) {
        if (!modular(machine) || installedJobs <= 1) return installedJobs;
        var master = (FormedMasterBlockEntity) machine;
        return lanes(master, limit(master, best(faces(master))), installedJobs);
    }

    private static int lanes(FormedMasterBlockEntity m, int max, int installedJobs) {
        if (max <= 1) return 1;
        int setting = MachineSettings.get(m, cap(max));
        int selected = setting == 0 ? max : 1 << (setting - 1);
        return Math.min(installedJobs, selected);
    }

    public static List<Def> settings(FormedMachine machine, List<Def> base) {
        if (!(machine instanceof FormedMasterBlockEntity m)) return base;
        var face = best(faces(m));
        if (face == null) return base;
        var result = new ArrayList<>(base);
        if (FusionServices.installed(m)) {
            result.add(FusionServices.RESERVE);
            result.add(FusionServices.SHUTTER);
        }
        int max = limit(m, face);
        if (max > 1) result.add(cap(max));
        if (!base.contains(MachineSettings.REDSTONE) && !base.contains(MachineSettings.TRANSFER)) return result;
        var grade = face.grade;
        boolean local = FrameTelemetry.local(m) != null;
        boolean remote = grade.compareTo(PanelGrade.BRONZE) >= 0;
        if (!local && !remote) return result;
        result.add(REQUEST);
        if (grade.compareTo(PanelGrade.BRASS) >= 0) result.add(BAND);
        if (remote) result.add(SOURCE);
        if (grade.compareTo(PanelGrade.STEEL) >= 0) result.add(DELAY);
        if (local && grade.compareTo(PanelGrade.COBALT) >= 0 && MachineSettings.get(m, SOURCE) != 0) result.add(JOIN);
        if (grade == PanelGrade.DURATIUM) result.add(LEAD);
        return result;
    }

    private static int value(FormedMasterBlockEntity m, PanelGrade grade, PanelGrade min, Def def) {
        return grade.compareTo(min) >= 0 ? MachineSettings.get(m, def) : 0;
    }

    private static ChargeSignal local(FormedMasterBlockEntity m) {
        var reading = FrameTelemetry.local(m);
        return reading == null ? ChargeSignal.NONE : reading.charge();
    }

    private static ChargeSignal remote(FormedMasterBlockEntity m, Face wire, int source) {
        return ChargeCircuit.read(m.level(), wire.at, wire.side, WireColour.values()[source - 1], m.controllerPos());
    }

    private record Input(Face face, ChargeSignal signal) {}
    private static Input wired(FormedMasterBlockEntity m, List<Face> faces, int source) {
        if (source == 0) return new Input(null, local(m));
        for (var face : faces) {
            var signal = remote(m, face, source);
            if (signal.sources() > 0) return new Input(face, signal);
        }
        return new Input(null, ChargeSignal.NONE);
    }

    public static void changed(FormedMasterBlockEntity m, Def def) {
        if (!def.id().startsWith("panel_")) return;
        if (def.equals(REQUEST) && MachineSettings.get(m, REQUEST) == 0
                && MachineSettings.get(m, SOURCE) != 0) {
            var face = best(faces(m));
            if (face != null && face.grade.compareTo(PanelGrade.BRONZE) < 0)
                MachineSettings.set(m, SOURCE, 0);
        }
        m.controls.poll(m);
    }

    /** Called on the server's five-tick signal cadence, even while the drive is held. */
    void poll(FormedMasterBlockEntity m) {
        if (last == null && MachineSettings.get(m, REQUEST) == 0) return;
        var faces = faces(m);
        var face = best(faces);
        if (face == null || MachineSettings.get(m, REQUEST) == 0) {
            if (last != null) output(m, last.lead, false);
            last = null;
            return;
        }
        var grade = face.grade;
        int source = MachineSettings.get(m, SOURCE);
        // Losing the required grade must never silently redirect a remote request to a local battery.
        if (grade.compareTo(PanelGrade.BRONZE) < 0 && source != 0) {
            if (last != null) output(m, last.lead, false);
            last = null;
            return;
        }
        var policy = new Policy(face, value(m, grade, PanelGrade.BRASS, BAND), source,
                DELAYS[value(m, grade, PanelGrade.STEEL, DELAY)],
                source == 0 ? 0 : value(m, grade, PanelGrade.COBALT, JOIN),
                LEADS[value(m, grade, PanelGrade.DURATIUM, LEAD)]);
        var wire = wired(m, faces, source);
        if (!policy.equals(last) || !java.util.Objects.equals(input, wire.face)) {
            if (last != null && !face.equals(last.lead)) output(m, last.lead, false);
            primary = new ChargeRequest();
            secondary = new ChargeRequest();
            last = policy;
            input = wire.face;
        }
        long now = m.level().getGameTime();
        int low = LOW[policy.band], high = HIGH[policy.band];
        boolean request = primary.update(wire.signal, now, low, high, policy.delay, policy.forecast);
        if (policy.join != 0) {
            boolean own = secondary.update(local(m), now, low, high, policy.delay, policy.forecast);
            request = policy.join == 1 ? request && own : request || own;
        }
        output(m, face, request);
    }

    private static void output(FormedMasterBlockEntity m, Face face, boolean request) {
        if (m.level().isLoaded(face.at) && m.level().getBlockEntity(face.at) instanceof FormedPartBlockEntity part
                && part.fitted() && part.masterPos().equals(m.controllerPos())
                && part.rack().role(face.side) == FrameSocket.Role.PANEL)
            part.rack().demand(face.side, request);
    }

    public static List<MachinePanel.Gauge> gauges(FormedMachine machine, List<MachinePanel.Gauge> base) {
        if (!(machine instanceof FormedMasterBlockEntity m)) return base;
        var faces = faces(m);
        var face = best(faces);
        if (face == null) return base;
        var result = new ArrayList<>(base);
        if (base.stream().noneMatch(gauge -> gauge.unit().endsWith(".fe"))) {
            var own = local(m);
            if (own.sources() > 0) result.add(meter(own, "local"));
        }
        int source = value(m, face.grade, PanelGrade.BRONZE, SOURCE);
        if (source != 0) {
            var wire = wired(m, faces, source);
            result.add(meter(wire.signal, "remote"));
        }
        int max = limit(m, face);
        if (max > 1) {
            int lanes = lanes(m, max, MachinePanels.upgrades(m).stats().jobs());
            result.add(new MachinePanel.Gauge(Cue.Gauge.FILL, Items.PISTON, (float) lanes / max,
                    lanes + "/" + max, "", KEY + "lanes"));
        }
        return result;
    }

    private static MachinePanel.Gauge meter(ChargeSignal signal, String label) {
        return new MachinePanel.Gauge(Cue.Gauge.FILL, Items.COMPARATOR,
                signal.sources() == 0 ? 0 : (float) signal.joules() / signal.capacity(),
                signal.sources() == 0 ? "—" : signal.joules() + "/" + signal.capacity(),
                signal.sources() == 0 ? "" : "exile_core.display.joules", KEY + label);
    }
}
