package com.cybersicilian.exile_core.compat.belt;

import com.cybersicilian.exile.rules.belt.BeltDrive;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelSignals.Point;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The drive pulley's plate and panel (#2680, docs/multiblock-look-and-panels.md § Plates on single-block hosts): a small
 * Mill-era plate on the motor drum at the pulley's axle end shows the belt's speed, the FE in the pulley's buffer and the
 * signal setting it; an empty hand on the plate opens the Dusk panel. Its controls come with the readout: Run/Hold
 * (a held belt stops, items kept, and draws nothing) and the direction, the same setting the wrench flips. The state
 * names what stops it: the panel's hold, a signal of 0, or no power on the wire (the why-mark points at the pulley).
 * Hosted over the belt segment the pulley is fitted to, found by {@link #at} ({@code MachinePanels.addHost}). With a
 * beam face fitted (#2386) it is the Beam Pulley, of the Act 7 era: its power gauge reads the shot landing on the face
 * against what the set speed needs, and its why names a missing beam.
 */
public final class BeltDrivePanel extends BlockEntityHost<BeltBlockEntity> {
    static final String KEY = "exile_core.belt_drive.";
    /** Forward (0) or reversed (1): which way the pulley runs its belt; the wrench flips it too. */
    public static final MachineSettings.Def DIRECTION = new MachineSettings.Def("direction", Items.ARROW, KEY + "setting.direction", 2);
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, DIRECTION);
    /** The pulley belongs to Act 3, the Mill era; with a beam face, to Act 7. */
    static final int ACT = 3, BEAM_ACT = 7;
    /** A small plate on the motor drum's end, centred on the axle. */
    static final MachinePlates.Mount DRUM = new MachinePlates.Mount(0.5f, 0f, 0f);

    private final DrivePulley pulley;

    private BeltDrivePanel(BeltBlockEntity be, DrivePulley pulley) {
        super(be);
        this.pulley = pulley;
    }

    /** The panel of a belt segment that holds a drive pulley. */
    static Optional<BeltDrivePanel> of(BlockEntity be) {
        if (!(be instanceof BeltBlockEntity belt) || !(be instanceof BeltDriveHolder h) || h.exile$pulley() == null) return Optional.empty();
        return Optional.of(new BeltDrivePanel(belt, h.exile$pulley()));
    }

    /** The {@code MachinePanels.addHost} finder. */
    static Optional<MachineHost> at(ServerLevel level, BlockPos pos) {
        return of(level.getBlockEntity(pos)).map(MachineHost.class::cast);
    }

    /** Whether the segment's panel holds the belt (Run/Hold on Hold). Reads without making the panel's data. */
    static boolean held(BlockEntity be) {
        return be.hasData(DATA) && MachineSettings.get(store(be), MachineSettings.RUN) == 1;
    }

    /** Whether the pulley runs its belt reversed. */
    static boolean reversed(BlockEntity be) {
        return be.hasData(DATA) && MachineSettings.get(store(be), DIRECTION) == 1;
    }

    /** Flips the direction, as the wrench does. */
    static void flip(BlockEntity be) {
        MachineSettings.set(store(be), DIRECTION, reversed(be) ? 0 : 1);
    }

    /** The side the axle comes out of: square to the belt's run. */
    static Direction drumSide(BlockState state) {
        return state.hasProperty(BeltBlock.HORIZONTAL_FACING) ? state.getValue(BeltBlock.HORIZONTAL_FACING).getClockWise() : Direction.NORTH;
    }

    /** The speed the pulley would run at now, before power: its body's cap scaled by its signal. */
    private int wanted() {
        return BeltDrive.rpm(BeltBodies.of(be), pulley.controlled(), pulley.signal());
    }

    @Override
    public Component name() { return Component.translatable(pulley.beam() ? KEY + "beam_pulley" : "item.exile_core.drive_pulley"); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.ofAct(pulley.beam() ? BEAM_ACT : ACT); }

    @Override
    protected Optional<BlockPlates.Placing> plateAt() { return Optional.of(new BlockPlates.Placing(BlockPos.ZERO, drumSide(be.getBlockState()), DRUM)); }

    @Override
    public List<Point> instruments() {
        // The belt body sets the tachometer scale, even when stopped. A beam is a shot, never a stored buffer.
        var rpm = new Point("speed", Math.abs(pulley.running()), BeltBodies.of(be).capRpm(), 0,
                KEY + "unit.rpm", KEY + "gauge.speed");
        if (pulley.beam()) return List.of(rpm);
        return List.of(rpm, new Point("charge", pulley.stored(), BeltDrive.BUFFER_FE, 0,
                KEY + "unit.fe", KEY + "gauge.buffer"));
    }

    @Override
    public List<MachinePanel.Gauge> gauges() {
        int cap = BeltBodies.of(be).capRpm();
        int rpm = Math.round(Math.abs(pulley.running()));
        boolean controlled = pulley.controlled();
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, AllItems.BELT_CONNECTOR.get(), cap <= 0 ? 0f : Math.min(1f, rpm / (float) cap),
                        String.valueOf(rpm), KEY + "unit.rpm", KEY + "gauge.speed"),
                power(),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.REDSTONE_TORCH, controlled ? pulley.signal() / (float) BeltDrive.SIGNAL_MAX : 1f,
                        controlled ? String.valueOf(pulley.signal()) : "-", "", KEY + (controlled ? "gauge.signal" : "gauge.unsignalled")));
    }

    /** The power gauge: the wire's FE held, or the beam's shot against the need at the set speed. */
    private MachinePanel.Gauge power() {
        if (!pulley.beam()) {
            int stored = pulley.stored();
            return new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.LIGHTNING_ROD, stored / (float) BeltDrive.BUFFER_FE, String.valueOf(stored),
                    KEY + "unit.fe", KEY + "gauge.buffer");
        }
        long shot = lit() ? pulley.shot() : 0;
        double need = Math.max(1, BeltDrive.beamDrawPerTick(wanted()));
        return new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.END_ROD, (float) Math.min(1, shot / need), String.valueOf(shot),
                KEY + "unit.fe", KEY + "gauge.beam");
    }

    private boolean lit() {
        return be.getLevel() != null && pulley.lit(be.getLevel().getGameTime());
    }

    @Override
    public MachinePanel.State state() {
        BlockPos at = be.getBlockPos();
        if (!MachineSettings.running(this)) return MachineSettings.stopped(this);
        if (wanted() == 0)
            return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.signal")).pointing(at, ItemStack.EMPTY);
        if (pulley.running() == 0f)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + (pulley.beam() ? "why.beam" : "why.power")))
                    .pointing(at, ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING,
                Component.translatable(KEY + (reversed(be) ? "why.running_back" : "why.running"), Math.round(Math.abs(pulley.running()))));
    }

    @Override
    public List<MachineSettings.Def> settings() { return SETTINGS; }
}
