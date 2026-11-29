package rearth.oritech.util;

import java.util.Locale;

/**
 * Pack change (#449, the shell rule's ports): a machine core's one job. A plain core ({@link #NONE}) passes nothing,
 * so where belts, pipes and wires meet the shell is the player's design. The ids match Exile Core's shell rule
 * ({@code libs/exile-rules} {@code Shell.Role}) and the port tags {@code exile_core:ports/<id>}; the fork keeps its
 * own copy so it still builds alone.
 */
public enum PortRole {
    NONE, ITEM_IN, ITEM_OUT, FLUID_IN, FLUID_OUT, POWER;

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public boolean items() { return this == ITEM_IN || this == ITEM_OUT; }

    public boolean fluids() { return this == FLUID_IN || this == FLUID_OUT; }

    public boolean takesIn() { return this == ITEM_IN || this == FLUID_IN; }

    /** The wrench steps through the roles in this order and back to plain. */
    public PortRole next() { return values()[(ordinal() + 1) % values().length]; }

    public static PortRole of(String id) {
        for (PortRole r : values()) if (r.id().equals(id)) return r;
        return NONE;
    }
}
