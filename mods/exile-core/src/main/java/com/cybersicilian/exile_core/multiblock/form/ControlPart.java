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
 *"control": { "part": "shaft", "face": "south" }</pre>
 * {@code face} is the side of that cell the plate stands on, as the pattern is written (front to the south, the
 * default); it turns with the machine. Only horizontal faces.
 */
public record ControlPart(String part, Direction face) {
    public static final String KEY = "control";

    public ControlPart {
        if (part.isBlank()) throw new IllegalArgumentException("control needs a part");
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
        return Optional.of(new ControlPart(GsonHelper.getAsString(o, "part"), face));
    }

    /** The plate's cell as an offset from the controller: the part's first cell, replaced or kept. */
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
}
