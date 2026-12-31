package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;

/**
 * A formed machine's control part (#2552, docs/multiblock-look-and-panels.md § Part 2): the part whose first cell
 * carries the machine's plate. The plate shows its gauges in the world to everyone near, and an empty-handed use on
 * that cell opens the machine panel ({@code multiblock/panel/MachinePanels}). Hand verbs stay on their own parts.
 *
 * <p>Read from the {@code "control"} key of a {@code "form"} block, either a part name or an object:
 * <pre>"control": "shaft"
 *"control": { "part": "shaft", "face": "south", "station": "frame" }</pre>
 * The optional station moves the classic operator controls off a working surface.
 * The original part remains an empty-hand access point. Paid displays keep their own addresses.
 * {@code face} is the side of that cell the plate stands on, as the pattern is written (front to the south, the
 * default); it turns with the machine. Only horizontal faces.
 */
public record ControlPart(String part, Direction face, String station, Clock clock) {
    /** AUTO recognizes known work intervals. Use FLOW for a separate process
     * such as drying, INTERVAL for a next/period driven mechanism. */
    public enum Clock { AUTO, INTERVAL, FLOW }
    public ControlPart(String part, Direction face, String station) { this(part, face, station, Clock.AUTO); }
    public ControlPart(String part, Direction face) { this(part, face, part); }

    public static final String KEY = "control";

    public ControlPart {
        java.util.Objects.requireNonNull(clock, "control clock");
        if (part.isBlank()) throw new IllegalArgumentException("control needs a part");
        if (station.isBlank()) throw new IllegalArgumentException("control station needs a part");
        if (!face.getAxis().isHorizontal()) throw new IllegalArgumentException("control face must be horizontal");
    }

    /** The {@code "control"} key of a form block, if it has one. */
    public static Optional<ControlPart> parse(JsonObject form) {
        if (!form.has(KEY)) return Optional.empty();
        JsonElement e = form.get(KEY);
        if (e.isJsonPrimitive()) return Optional.of(new ControlPart(e.getAsString(), Direction.SOUTH));
        JsonObject o = GsonHelper.convertToJsonObject(e, KEY);
        Direction face = Direction.byName(GsonHelper.getAsString(o, "face", "south"));
        if (face == null) throw new IllegalArgumentException("control face \"" + GsonHelper.getAsString(o, "face") + "\" is no direction");
        String part = GsonHelper.getAsString(o, "part");
        if (o.has("station") && !GsonHelper.isStringValue(o, "station"))
            throw new IllegalArgumentException("control station needs a part name");
        Clock clock = switch (GsonHelper.getAsString(o, "clock", "auto")) {
            case "auto" -> Clock.AUTO;
            case "interval" -> Clock.INTERVAL;
            case "flow" -> Clock.FLOW;
            default -> throw new IllegalArgumentException("control clock must be auto, interval or flow");
        };
        return Optional.of(new ControlPart(part, face, GsonHelper.getAsString(o, "station", part), clock));
    }

    /** The original access point, including any kept part that predates optional stations. */
    public Optional<BlockPos> offset(FormLayout layout) {
        return layout.cellsOf(part).stream().findFirst().map(c -> new BlockPos(c.dx(), c.dy(), c.dz()));
    }

    /** The face in world axes for a machine turned {@code rotation} quarter turns clockwise. */
    public Direction worldFace(int rotation) {
        Direction d = face;
        for (int i = 0; i < Math.floorMod(rotation, 4); i++) d = d.getClockWise();
        return d;
    }

    /** The control part of a formed machine (server data), if its definition names one. */
    public static Optional<ControlPart> of(FormedMachine machine) {
        return FormTable.INSTANCE.control(machine.definition());
    }

    /** Use the installed layout, already rotated into world axes. Never take over a
     * kept block, missing legacy site or the binding of a fitted display. */
    public Optional<BlockPos> stationOffset(FormLayout layout, boolean modular) {
        var access = offset(layout);
        if (access.isEmpty() || modular || station.equals(part)) return access;
        return layout.cellsOf(station).stream()
                .filter(c -> layout.partAt(c.dx(), c.dy(), c.dz()).isPresent())
                .findFirst().map(c -> new BlockPos(c.dx(), c.dy(), c.dz())).or(() -> access);
    }

    /** An empty hand may still open the full panel on the old part. Only the
     * station itself receives lever hits or sight gestures. */
    public boolean accessOnly(FormLayout layout, BlockPos relative, BlockPos mounted) {
        return !part.equals(station) && !relative.equals(mounted)
                && offset(layout).filter(relative::equals).isPresent()
                && stationOffset(layout, false).filter(mounted::equals).isPresent();
    }
}
