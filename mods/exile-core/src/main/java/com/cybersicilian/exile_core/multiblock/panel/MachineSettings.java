package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.cybersicilian.exile_core.multiblock.panel.PanelHost.Input;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * A machine's settings (#2552, the panel's Settings band): each a short list of options kept in its panel host's
 * {@link PanelHost#data()} under {@code "machine_settings"} (a formed machine's own data, a station's attachment, #2556),
 * so they save and survive a reload with no code of the machine's. A machine declares which it has ({@link MachinePanelSource#settings()}) and reads them where they
 * matter; {@link #running} is the shared Run/Hold and redstone rule every machine can use as is.
 */
public final class MachineSettings {
    static final String TAG = "machine_settings";

    /**
     * A setting: its id, icon, translation key ({@code key} names it, {@code key.0}, {@code key.1}... its options) and
     * how many options it has. The first option is the default.
     */
    public record Def(String id, Item icon, String key, int options) {
        public Def {
            if (options < 2) throw new IllegalArgumentException("a setting needs two options or more");
        }
    }

    /** Run (0) or Hold (1): a held machine stops where it is and keeps what it holds. */
    public static final Def RUN = new Def("run", Items.LEVER, "exile_core.machine.setting.run", 2);
    /** Always (0), only with a redstone signal (1), only without one (2), read at a Signal Interface on machines built with frames. */
    public static final Def REDSTONE = new Def("redstone", Items.REDSTONE_TORCH, "exile_core.machine.setting.redstone", 3);

    /** For machines whose signal controls transport alone, without stopping a manual process. */
    public static final Def TRANSFER = new Def(REDSTONE.id(), REDSTONE.icon(), "exile_core.machine.setting.transfer", 3);

    /** Zero keeps existing worlds connected. Hand access is independent of the external valves. */
    public static final Def FEED = new Def("feed", Items.HOPPER, "exile_core.machine.setting.feed", 2);
    public static final Def EJECT = new Def("eject", Items.DROPPER, "exile_core.machine.setting.eject", 2);

    private MachineSettings() {}

    public static boolean feeds(PanelHost host) { return get(host, FEED) == 0; }
    public static boolean ejects(PanelHost host) { return get(host, EJECT) == 0; }

    /** The option chosen, the first when never set. */
    public static int get(PanelHost machine, Def def) {
        return Math.floorMod(machine.data().getCompound(TAG).getInt(def.id()), def.options());
    }

    /** Chooses an option (wrapped into range) and saves and syncs the machine. */
    public static void set(PanelHost machine, Def def, int option) {
        if (get(machine, def) == Math.floorMod(option, def.options())) return;
        CompoundTag all = machine.data().getCompound(TAG);
        all.putInt(def.id(), Math.floorMod(option, def.options()));
        machine.data().put(TAG, all);
        PanelHost target = machine instanceof FormedHost h ? h.machine() : machine;
        if (target instanceof FormedMasterBlockEntity master) {
            com.cybersicilian.exile_core.multiblock.form.PanelControl.changed(master, def);
            if (def.equals(RUN) || def.equals(REDSTONE)) master.body().refreshState(master);
            if (def.equals(FEED) || def.equals(EJECT)) master.invalidateFaces();
        }
        machine.changed();
    }

    /** Whether the machine should work now by its Run/Hold and redstone settings. */
    public static boolean running(PanelHost machine) {
        if (get(machine, RUN) == 1) return false;
        PanelHost target = machine instanceof FormedHost h ? h.machine() : machine;
        if (target instanceof FormedMasterBlockEntity m && !com.cybersicilian.exile_core.multiblock.form.FrameSignals
                .permits(m,com.cybersicilian.exile.rules.wiring.SignalProgram.Target.RUN)) return false;
        var site=machine.signalInput();
        if (site!=Input.LEGACY) return site!=Input.UNAVAILABLE
                && Signal.accepts(get(machine,REDSTONE),site==Input.HIGH);
        int redstone = get(machine, REDSTONE);
        if (redstone == 0) return true;
        return admits(machine,redstone==1);
    }

    /** The State band for a machine {@link #running} stops: held from its panel, or waiting on its redstone setting (#2582). */
    public static MachinePanel.State stopped(PanelHost machine) {
        String why = get(machine, RUN) == 1 ? "held" : "signal";
        return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable("exile_core.machine.why." + why));
    }

    /** The local meter is physical redstone. A relay requests work without injecting a
     * fictitious level into that meter. The interlock uses the same policy as the drive. */
    record Signal(int strength, boolean demand, boolean available) {
        Signal(int strength, boolean demand) { this(strength,demand,true); }
        static boolean accepts(int mode, boolean requested) {
            return mode == 0 || (mode == 1) == requested;
        }

        boolean admits(int mode) { return available && accepts(mode, strength > 0 || demand); }
        boolean relayOnly() { return demand && strength == 0; }
    }

    /** Existing unframed installations keep their original input rules and save keys. */
    private static FormedMasterBlockEntity framed(PanelHost machine) {
        PanelHost target = machine instanceof FormedHost host ? host.machine() : machine;
        return target instanceof FormedMasterBlockEntity m && !m.frameOffsets().isEmpty() ? m : null;
    }

    static Signal signal(PanelHost machine) {
        var site=machine.signalInput();
        if (site!=Input.LEGACY) return new Signal(site==Input.HIGH ? 15 : 0,false,site!=Input.UNAVAILABLE);
        var master=framed(machine);
        if (master!=null) {
            var input=FrameTelemetry.strength(master);
            return new Signal(input.orElse(0), input.isPresent() && frameDemand(machine), input.isPresent());
        }
        Level level = machine.level();
        int strength = 0;
        for (BlockPos cell : machine.signalCells()) {
            if (level.isLoaded(cell)) strength = Math.max(strength, level.getBestNeighborSignal(cell));
            if (strength == 15) break;
        }
        return new Signal(strength, frameDemand(machine));
    }

    private static boolean frameDemand(PanelHost machine) {
        Level level = machine.level();
        PanelHost target = machine instanceof FormedHost h ? h.machine() : machine;
        if (target instanceof FormedMasterBlockEntity m) {
            for (var offset : m.frameOffsets()) {
                if (com.cybersicilian.exile_core.multiblock.form.FrameTelemetry.demand(level,m.controllerPos().offset(offset)))
                    return true;
            }
        }
        return false;
    }

    /** Both polarities need a valid reading. Never treat an unknown level as a low one. */
    public static boolean admits(PanelHost machine,boolean high) {
        var site=machine.signalInput();
        if (site!=Input.LEGACY) return site!=Input.UNAVAILABLE && (site==Input.HIGH)==high;
        var master=framed(machine);
        if (master!=null) {
            var input=FrameTelemetry.strength(master);
            return input.isPresent() && (input.getAsInt()>0 || frameDemand(machine))==high;
        }
        return legacyPower(machine)==high;
    }

    public static boolean powered(PanelHost machine) { return admits(machine,true); }

    private static boolean legacyPower(PanelHost machine) {
        if (frameDemand(machine)) return true;
        Level level = machine.level();
        for (BlockPos cell : machine.signalCells()) {
            if (level.isLoaded(cell) && level.hasNeighborSignal(cell)) return true;
        }
        return false;
    }

    /** The settings as the panel shows them. */
    static List<MachinePanel.Setting> shown(PanelHost machine, List<Def> defs) {
        List<MachinePanel.Setting> out = new ArrayList<>(defs.size());
        for (Def d : defs) {
            List<Component> options = new ArrayList<>(d.options());
            for (int i = 0; i < d.options(); i++) options.add(Component.translatable(d.key() + "." + i));
            out.add(new MachinePanel.Setting(d.id(), new ItemStack(d.icon()), Component.translatable(d.key()), options, get(machine, d)));
        }
        return out;
    }
}
