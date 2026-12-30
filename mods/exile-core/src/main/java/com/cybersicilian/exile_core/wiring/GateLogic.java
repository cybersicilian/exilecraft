package com.cybersicilian.exile_core.wiring;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/**
 * Terraria's six logic gates (#3408, wiring S3 of #2498): what a gate gives out for the lamps stacked on it, {@code on}
 * of {@code lamps} lit. A gate with no lamps gives nothing. XOR is "exactly one lit", as in Terraria, not parity.
 */
public enum GateLogic implements StringRepresentable {
    AND, OR, NAND, NOR, XOR, XNOR;

    public boolean out(int on, int lamps) {
        if (lamps <= 0) return false;
        return switch (this) {
            case AND -> on == lamps;
            case OR -> on > 0;
            case NAND -> on < lamps;
            case NOR -> on == 0;
            case XOR -> on == 1;
            case XNOR -> on != 1;
        };
    }

    boolean cascade(int input, int first, int on, int lamps) {
        if (input == 0 || lamps < 2) return out(on, lamps);
        return out(on - first + (values()[input - 1].out(first, 2) ? 1 : 0), lamps - 1);
    }

    public String path() { return name().toLowerCase(Locale.ROOT) + "_gate"; }

    @Override
    public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
}
