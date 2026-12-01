package com.cybersicilian.exile_core.hunt.pelt;

import com.cybersicilian.exile.rules.hunt.PeltRules;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** A rug's drawing: one tinted from the spawn egg for most species, and the big five's own (Ian's call, #1236). */
public enum RugPattern implements StringRepresentable {
    TINTED, TIGER, SNOW_LEOPARD, GORILLA, ELEPHANT, RHINOCEROS;

    private final String name = name().toLowerCase(Locale.ROOT);

    @Override
    public String getSerializedName() {
        return name;
    }

    public boolean tinted() {
        return this == TINTED;
    }

    public static RugPattern byName(String name) {
        for (RugPattern p : values()) if (p.name.equals(name)) return p;
        return TINTED;
    }

    static {
        // The rules list and this enum name the same patterns, in the same order (item model overrides rely on it).
        for (int i = 0; i < values().length; i++) {
            if (!values()[i].name.equals(PeltRules.patterns().get(i))) throw new IllegalStateException("RugPattern out of step with PeltRules");
        }
    }
}
