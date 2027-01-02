package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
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
        return DisplaySources.watched(level, pos) || level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, WATCHED, false) != null;
    }

    /** The plate fits this many dials. */
    public static final int MAX_GAUGES = 3;
    /** Maximum physical reach above the mount. Shared with the client gesture projection. */
    public static final double MAX_REACH = .16;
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
    public record Plate(BlockPos control, Direction face, MachinePanel.Era era, List<MachinePanel.Gauge> gauges, Mount mount, Lever lever, Glance glance) {
        public Plate(BlockPos control, Direction face, MachinePanel.Era era, List<MachinePanel.Gauge> gauges, Mount mount, Lever lever) {
            this(control, face, era, gauges, mount, lever, Glance.EMPTY);
        }

        public Plate(BlockPos control, Direction face, MachinePanel.Era era, List<MachinePanel.Gauge> gauges, Mount mount) {
            this(control, face, era, gauges, mount, Lever.NONE);
        }

        /** A slate on a small worktop has no space for a separately pickable switch. */
        Plate withLever(MachineHost host) {
            var settings = host.settings();
            var mode = !mount.equals(Mount.FULL) || !settings.contains(MachineSettings.RUN) ? Lever.NONE
                    : MachineSettings.get(host, MachineSettings.RUN) == 0 ? Lever.RUN : Lever.HOLD;
            var faceState = Glance.read(host, settings);
            return new Plate(control, face, era, gauges, mount, mode, faceState);
        }

        /** Place the emitter just outside the housing so the casing cannot muffle its own controls.
         * The caller supplies the mounted cell in world coordinates, including any wall offset. */
        public net.minecraft.world.phys.Vec3 soundPosition(BlockPos cell) {
            return net.minecraft.world.phys.Vec3.atCenterOf(cell)
                    .add(face.getStepX() * .75, mount.rise(), face.getStepZ() * .75);
        }

        public boolean hitsLever(Direction side, net.minecraft.world.phys.Vec3 fromCentre) {
            if (side != face || lever == Lever.NONE || !mount.equals(Mount.FULL)) return false;
            double x = across(fromCentre);
            return x >= Lever.LEFT && x <= Lever.RIGHT && Math.abs(fromCentre.y) <= Lever.HALF_HEIGHT;
        }

        /** Fractions measured from the top left of the mounted face. Account for parallax on a raised control
         * and for a recessed slate on a worktop. Aim and render use the same yaw, rise, inset and scale. */
        public record Aim(double u, double v) {
            public boolean inside() { return u >= 0 && u < 1 && v >= 0 && v < 1; }
        }
        public Optional<Aim> aim(net.minecraft.world.phys.Vec3 eye, net.minecraft.world.phys.Vec3 ray, double depth) {
            double dot = ray.x * face.getStepX() + ray.z * face.getStepZ();
            if (dot >= -1e-5 || !(mount.scale() > 0)) return Optional.empty();
            double distance = eye.x * face.getStepX() + eye.z * face.getStepZ();
            double t = (.502 - mount.inset() + depth * mount.scale() - distance) / dot;
            if (!Double.isFinite(t) || t < 0) return Optional.empty();
            var point = eye.add(ray.scale(t));
            var result = new Aim(.5 + across(point) / (2 * HALF_W * mount.scale()),
                    .5 - (point.y - mount.rise()) / (2 * HALF_H * mount.scale()));
            return result.inside() ? Optional.of(result) : Optional.empty();
        }

        /** Conservative envelope for resource-pack mounting depths, in local blocks. The block and
         * exposed face must still have been hit. No client coordinates or cosmetic pack are trusted. */
        public boolean aimedAtCabinet(net.minecraft.world.phys.Vec3 eye, net.minecraft.world.phys.Vec3 ray) {
            // A ray can enter by either side of the shallow box and leave before reaching the wall.
            double forward = -(ray.x * face.getStepX() + ray.z * face.getStepZ());
            if (forward <= 1e-5 || !(mount.scale() > 0)) return false;
            double z = eye.x * face.getStepX() + eye.z * face.getStepZ() - (.502 - mount.inset());
            double start = Math.max(0, (z - MAX_REACH * mount.scale()) / forward), end = z / forward;
            if (!(end >= start)) return false;
            double x = across(eye), dx = across(ray), w = HALF_W * mount.scale();
            if (Math.abs(dx) < 1e-8) {
                if (Math.abs(x) > w) return false;
            } else {
                start = Math.max(start, -x / dx - w / Math.abs(dx));
                end = Math.min(end, -x / dx + w / Math.abs(dx));
            }
            double y = eye.y - mount.rise(), h = HALF_H * mount.scale();
            if (Math.abs(ray.y) < 1e-8) return Math.abs(y) <= h && start <= end;
            return Math.max(start, -y / ray.y - h / Math.abs(ray.y))
                    <= Math.min(end, -y / ray.y + h / Math.abs(ray.y));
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
        public Plate withGauges(List<MachinePanel.Gauge> now) { return new Plate(control, face, era, List.copyOf(now), mount, lever, glance); }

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
            glance.write(t);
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
                    !t.contains("run", Tag.TAG_BYTE) ? Lever.NONE : t.getBoolean("run") ? Lever.RUN : Lever.HOLD, Glance.load(t));
        }
    }

    /** Resolve the synchronized face without generating chunks, including small and inset host plates. */
    public static Optional<Plate> at(net.minecraft.world.level.Level level, BlockPos origin) {
        if (!level.isLoaded(origin)) return Optional.empty();
        if (level.getBlockEntity(origin) instanceof com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity master)
            return of(master.data());
        return BlockPlates.plateAt(level, origin);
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
        boolean modular = machine instanceof FormedMasterBlockEntity master && !master.frameOffsets().isEmpty();
        Optional<BlockPos> at = control.get().stationOffset(machine.layout(), modular);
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

    /** A thumbnail sent in the existing, change-only block update. Never serialize a panel or stacks
     * into the plate. A face with no reported process is stationary, even with its run lever up. */
    /** Public hardware description. A legacy knob position with no named axis stays
     * anonymous. Neither operation nor inspection-only data is exposed by this tag. */
    public enum Knob {
        NONE("",0), REDSTONE("redstone",3), DIRECTION("direction",2);
        public final String setting;
        public final int stops;
        Knob(String setting,int stops) { this.setting=setting;this.stops=stops; }
        static Knob of(String key,int stops,int selected) {
            if (selected<0 || selected>=stops) return NONE;
            for(var axis:values()) if(axis.setting.equals(key) && axis.stops==stops) return axis;
            return NONE;
        }
    }

    /** Only the fitted gates and a normalized bed level. No items, recipe, viewing
     * context or claims enter this thumbnail. -1 means the channel is not fitted. */
    public record Hardware(int feed, int eject, int bed, int readings) {
        /** Distinguish reported empty buffers from a host without those readings. */
        public static final int IN = 1, OUT = 2, CYCLE = 4;
        public Hardware(int feed, int eject, int bed) { this(feed,eject,bed,0); }
        public static final Hardware NONE = new Hardware(-1, -1, -1);
        public Hardware {
            if (feed < -1 || feed > 1) feed = -1;
            if (eject < -1 || eject > 1) eject = -1;
            if (bed < -1 || bed > 255) bed = -1;
            if ((readings & ~7) != 0) readings = 0;
        }

        int packed() { return (feed + 1) | ((eject + 1) << 2) | ((bed + 1) << 4); }
        static Hardware unpack(int bits) {
            if ((bits & ~0x1fff) != 0) return NONE;
            return new Hardware((bits & 3) - 1, ((bits >>> 2) & 3) - 1, (bits >>> 4) - 1);
        }

        static Hardware load(CompoundTag tag) {
            var h = unpack(tag.getInt("plate_fittings"));
            return new Hardware(h.feed,h.eject,h.bed,tag.getInt("plate_readings"));
        }

        static Hardware read(MachineHost host, List<MachineSettings.Def> settings, MachinePanel.Flow flow, boolean hand) {
            int feed = settings.contains(MachineSettings.FEED) ? MachineSettings.get(host, MachineSettings.FEED) : -1;
            int eject = settings.contains(MachineSettings.EJECT) ? MachineSettings.get(host, MachineSettings.EJECT) : -1;
            int bed = hand && !flow.in().isEmpty() ? Math.round(255 * flow.in().getFirst().fill()) : -1;
            int visible = (!flow.in().isEmpty() ? IN : 0) | (!flow.out().isEmpty() ? OUT : 0);
            if (hand || flow.progress() > 0) visible |= CYCLE;
            return new Hardware(feed, eject, bed, visible);
        }
    }

    public record Glance(MachinePanel.Kind state, int stroke, int load, int selector, String title, Knob knob,
                         boolean manual, Hardware hardware) {
        public Glance(MachinePanel.Kind state, int stroke, int load, int selector, String title, Knob knob, boolean manual) {
            this(state, stroke, load, selector, title, knob, manual, Hardware.NONE);
        }
        public Glance(MachinePanel.Kind state, int stroke, int load, int selector, String title) {
            this(state,stroke,load,selector,title,Knob.NONE,false);
        }
        public Glance(MachinePanel.Kind state, int stroke, int load, int selector) {
            this(state,stroke,load,selector,"");
        }
        static final Glance EMPTY = new Glance(MachinePanel.Kind.IDLE, 0, 0, -1);

        private static boolean stock(List<MachinePanel.Buffer> bins) {
            for (var b : bins) if (!b.stack().isEmpty() || b.fill() > 0) return true;
            return false;
        }

        static Glance read(MachineHost host, List<MachineSettings.Def> settings) {
            var def = settings.stream().filter(d -> d.id().equals("redstone") || d.id().equals("direction")).findFirst();
            int selected = def.map(d -> MachineSettings.get(host, d)).orElse(-1);
            var flow = host.flow();
            int stock = (stock(flow.in()) ? 1 : 0) | (stock(flow.out()) ? 2 : 0);
            int stroke = Math.clamp(Math.round(flow.progress() * 255), 0, 255);
            var state = host instanceof FormedHost h && h.machine() instanceof
                    com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity m
                    ? m.body().state() : host.state().kind();
            // An ordinary block can represent different assemblies. Send the public translation key
            // of a static title only. Never copy a player's naming arguments or their observations.
            String title="";
            if (!(host instanceof FormedHost)
                    && host.name().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                    && text.getArgs().length==0 && text.getKey().length()<=160) title=text.getKey();
            var knob=def.map(d->Knob.of(d.id(),d.options(),selected)).orElse(Knob.NONE);
            boolean manual=!flow.in().isEmpty() && flow.in().getFirst().allows(MachinePanel.Buffer.STROKE);
            return new Glance(state, stroke, stock, selected, title,knob,manual,Hardware.read(host,settings,flow,manual));
        }

        void write(CompoundTag tag) {
            if (!title.isEmpty()) tag.putString("plate_title",title);
            if (knob!=Knob.NONE) tag.putString("plate_axis",knob.setting);
            if (manual) tag.putBoolean("plate_stroke",true);
            if (hardware.packed()!=0) tag.putInt("plate_fittings",hardware.packed());
            if (hardware.readings()!=0) tag.putInt("plate_readings",hardware.readings());
            if (!equals(EMPTY))
                tag.putInt("glance", state.ordinal() | (stroke << 3) | (load << 11) | ((selector + 1) << 13));
        }
        static Glance load(CompoundTag tag) {
            if (!tag.contains("glance", Tag.TAG_INT)) return EMPTY;
            int bits = tag.getInt("glance");
            int n = bits & 7;
            if (n >= MachinePanel.Kind.values().length) return EMPTY;
            int selected=(bits >>> 13)-1;
            String axis=tag.getString("plate_axis");
            var knob=Knob.of(axis,axis.equals("redstone")?3:2,selected);
            return new Glance(MachinePanel.Kind.values()[n], (bits >>> 3) & 255, (bits >>> 11) & 3,
                    selected,tag.getString("plate_title"),knob,tag.getBoolean("plate_stroke"),
                    Hardware.load(tag));
        }
    }
}
