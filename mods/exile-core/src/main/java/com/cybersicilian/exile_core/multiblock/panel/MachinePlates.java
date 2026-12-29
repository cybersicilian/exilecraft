package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.ControlPart;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * The plate on a formed machine's control part (#2552): where it stands, which way it faces, its era's material and
 * the gauges it shows. The server writes it into the machine's {@link FormedMachine#data()} as the machine forms and
 * while it ticks ({@link #refresh}), only when it changed, so every client near the machine draws the same plate
 * ({@code ui/client/machine/MachinePlate}) with no packet of its own.
 */
public final class MachinePlates {
    static final String TAG = "machine_plate";
    /** How often a ticking machine's plate is read again. */
    public static final int REFRESH_TICKS = 20;
    /** Past this many blocks a plate is too small to read, so the client's {@code MachinePlate} doesn't draw it. */
    public static final double SEEN = 24;
    /** How near a player must be for a plate that costs a room scan to be read again: a margin over {@link #SEEN}. */
    private static final double WATCHED = SEEN + 16;

    /** Whether someone is near enough to see a plate at {@code pos} soon: a host whose reading scans a room asks first. */
    public static boolean watched(net.minecraft.world.level.Level level, BlockPos pos) {
        return level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, WATCHED, false) != null;
    }

    /** The plate fits this many dials. */
    public static final int MAX_GAUGES = 3;
    /** A full plate's half width and half height, in blocks, before its {@link Mount#scale}. */
    public static final float HALF_W = 0.42f, HALF_H = 0.28f;

    /**
     * How a plate sits on its face (#2589): a full plate is centred on the cell's face; a slate or a small plate hung on
     * a part of a block is smaller ({@code scale}), raised or lowered from the cell's middle ({@code rise}, blocks) and
     * set back from the face when the part stands inside the cell ({@code inset}, blocks: an anvil's base).
     */
    public record Mount(float scale, float rise, float inset) {
        public static final Mount FULL = new Mount(1f, 0f, 0f);

        /** A mount from a part's box in texels as the block faces north: its middle height and the size that fits it. */
        public static Mount ofTexels(float scale, float midY, float inset) { return new Mount(scale, midY / 16f - 0.5f, inset / 16f); }
    }

    /** The run lever occupies the right-hand strip of a full plate. Its face coordinates are also the pick target. */
    public enum Lever {
        NONE, RUN, HOLD;

        public static final float LEFT = 0.212f, RIGHT = 0.378f, HALF_HEIGHT = 0.166f;
    }

    /** Leave space for the lever on a full plate. Drawing and picking use the same transform. */
    public static final float DIAL_SHIFT = -0.093f, DIAL_SCALE = 0.76f, BORDER = 0.03f;

    /** A plate as the client reads it: the control cell (offset from the controller), its face in world axes. */
    public record Plate(BlockPos control, Direction face, MachinePanel.Era era, List<MachinePanel.Gauge> gauges, Mount mount, Lever lever) {
        public Plate(BlockPos control, Direction face, MachinePanel.Era era, List<MachinePanel.Gauge> gauges, Mount mount) {
            this(control, face, era, gauges, mount, Lever.NONE);
        }

        /** A slate on a small worktop has no space for a separately pickable switch. */
        Plate withLever(MachineHost host) {
            if (!mount.equals(Mount.FULL) || !host.settings().contains(MachineSettings.RUN)) return this;
            var mode = MachineSettings.get(host, MachineSettings.RUN) == 0 ? Lever.RUN : Lever.HOLD;
            return new Plate(control, face, era, gauges, mount, mode);
        }

        public boolean hitsLever(Direction side, net.minecraft.world.phys.Vec3 fromCentre) {
            if (side != face || lever == Lever.NONE || !mount.equals(Mount.FULL)) return false;
            double x = across(fromCentre);
            return x >= Lever.LEFT && x <= Lever.RIGHT && Math.abs(fromCentre.y) <= Lever.HALF_HEIGHT;
        }

        /** A full plate, centred on the face (a formed machine's control part, IE's kept machines). */
        public Plate(BlockPos control, Direction face, MachinePanel.Era era, List<MachinePanel.Gauge> gauges) {
            this(control, face, era, gauges, Mount.FULL);
        }

        // Inverse of the renderer's yaw. Local +x points east on a south-facing plate.
        private double across(net.minecraft.world.phys.Vec3 point) {
            Direction across = face.getCounterClockWise();
            return point.x * across.getStepX() + point.z * across.getStepZ();
        }

        /** The dial under the crosshair, before any screen opens. The lever and the bezel are separate targets. */
        public int reading(net.minecraft.world.phys.Vec3 point) {
            if (gauges.isEmpty() || mount.scale() <= 0f || !covers(point) || hitsLever(face, point)) return -1;
            double x = across(point) / mount.scale();
            if (lever != Lever.NONE) x = (x - DIAL_SHIFT) / DIAL_SCALE;
            double span = HALF_W - BORDER;
            if (Math.abs(x) >= span) return -1;
            return Math.min(gauges.size() - 1, (int) ((x + span) / (2 * span) * gauges.size()));
        }

        /** The same plate showing other readings (the kitchen's clock between full reads). */
        public Plate withGauges(List<MachinePanel.Gauge> now) { return new Plate(control, face, era, List.copyOf(now), mount, lever); }

        /**
         * Whether a point, as an offset from the plate cell's centre, lies on the plate's face area (a click's hit, which
         * lands on the block's shape; its depth is not checked).
         */
        public boolean covers(net.minecraft.world.phys.Vec3 fromCentre) {
            Direction across = face.getClockWise();
            double a = fromCentre.x * across.getStepX() + fromCentre.z * across.getStepZ();
            double slack = 0.5 / 16;
            return Math.abs(a) <= HALF_W * mount.scale() + slack && Math.abs(fromCentre.y - mount.rise()) <= HALF_H * mount.scale() + slack;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("control", control.asLong());
            t.putInt("face", face.get3DDataValue());
            t.putString("era", era.name());
            if (lever != Lever.NONE) t.putBoolean("run", lever == Lever.RUN);
            ListTag list = new ListTag();
            for (MachinePanel.Gauge g : gauges) list.add(g.save());
            t.put("gauges", list);
            if (!mount.equals(Mount.FULL)) {
                t.putFloat("scale", mount.scale());
                t.putFloat("rise", mount.rise());
                t.putFloat("inset", mount.inset());
            }
            return t;
        }

        static Plate load(CompoundTag t) {
            MachinePanel.Era era;
            try {
                era = MachinePanel.Era.valueOf(t.getString("era"));
            } catch (IllegalArgumentException ex) {
                era = MachinePanel.Era.HEARTH;
            }
            Direction face = Direction.from3DDataValue(t.getInt("face"));
            List<MachinePanel.Gauge> gauges = new ArrayList<>();
            for (Tag g : t.getList("gauges", Tag.TAG_COMPOUND)) {
                if (gauges.size() < MAX_GAUGES) gauges.add(MachinePanel.Gauge.load((CompoundTag) g));
            }
            Mount mount = t.contains("scale") ? new Mount(t.getFloat("scale"), t.getFloat("rise"), t.getFloat("inset")) : Mount.FULL;
            return new Plate(BlockPos.of(t.getLong("control")), face.getAxis().isHorizontal() ? face : Direction.SOUTH, era, List.copyOf(gauges), mount,
                    !t.contains("run", Tag.TAG_BYTE) ? Lever.NONE : t.getBoolean("run") ? Lever.RUN : Lever.HOLD);
        }
    }

    private MachinePlates() {}

    /** The plate a machine's data holds, if it has one (client or server). */
    public static Optional<Plate> of(CompoundTag data) {
        return data.contains(TAG, Tag.TAG_COMPOUND) ? Optional.of(Plate.load(data.getCompound(TAG))) : Optional.empty();
    }

    /** Reads the plate again and saves and syncs the machine when it changed. Server side. */
    public static void refresh(FormedMachine machine) {
        Optional<Plate> plate = build(machine);
        CompoundTag data = machine.data();
        if (plate.isEmpty()) {
            if (data.contains(TAG)) {
                data.remove(TAG);
                machine.changed();
            }
            return;
        }
        CompoundTag now = plate.get().save();
        if (!now.equals(data.get(TAG))) {
            data.put(TAG, now);
            machine.changed();
        }
    }

    /** The plate as it should read now: none when the definition names no control part (or it isn't in the layout). */
    static Optional<Plate> build(FormedMachine machine) {
        Optional<ControlPart> control = ControlPart.of(machine);
        if (control.isEmpty()) return Optional.empty();
        Optional<BlockPos> at = control.get().offset(machine.layout());
        if (at.isEmpty()) return Optional.empty();
        List<MachinePanel.Gauge> gauges = MachinePanels.source(machine).map(s -> s.gauges(machine)).orElse(List.of());
        if (gauges.size() > MAX_GAUGES) gauges = gauges.subList(0, MAX_GAUGES);
        return Optional.of(new Plate(at.get(), control.get().worldFace(machine.rotation()), era(machine), List.copyOf(gauges))
                .withLever(new FormedHost(machine)));
    }

    /** A machine's era, by the act its definition's {@code "upgrades"} block gives it. */
    static MachinePanel.Era era(FormedMachine machine) {
        return MachinePanel.Era.ofAct(MultiblockTable.INSTANCE.get(machine.definition()).map(MultiblockDefinition::upgrades)
                .orElse(MultiblockDefinition.UpgradeSpec.DEFAULT).act());
    }
}
