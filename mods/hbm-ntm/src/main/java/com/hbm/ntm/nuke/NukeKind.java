package com.hbm.ntm.nuke;

import java.util.Locale;

/**
 * The devices' crater sizes and fallout (docs/plans/hbm-port.md § 2.2): the gun-type bomb (Alex's Caves' nuclear bomb
 * merges into it), the implosion bomb (smaller core, bigger crater), and the thermonuclear excavation device of slice 8,
 * which is clean: a fifth of the fallout, which is why it digs.
 */
public enum NukeKind {
    GUN_TYPE(40, 1.0), IMPLOSION(48, 1.0), THERMONUCLEAR(112, 0.2);

    /** Crater radius in blocks. */
    public final int radius;
    /** Fallout relative to a fission bomb's. */
    public final double fallout;

    NukeKind(int radius, double fallout) {
        this.radius = radius;
        this.fallout = fallout;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    static NukeKind byId(String id) {
        for (NukeKind k : values()) if (k.id().equals(id)) return k;
        return IMPLOSION;
    }
}
