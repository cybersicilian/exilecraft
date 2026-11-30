package com.cybersicilian.exile_core.wiring;

import java.util.Locale;
import java.util.Optional;

/**
 * The four facades, as Ender IO had them. A plain facade still shows the wires through a see-through paint (glass); a
 * transparent one hides them whatever it is painted with. Hardened ones are blast-proof and break like obsidian.
 */
public enum FacadeKind {
    PLAIN("conduit_facade", false, false),
    TRANSPARENT("transparent_conduit_facade", true, false),
    HARDENED("hardened_conduit_facade", false, true),
    TRANSPARENT_HARDENED("transparent_hardened_conduit_facade", true, true);

    /** The facade item's registry path (ids kept from Ender IO's, in Exile Core's namespace). */
    public final String itemPath;
    public final boolean hidesWires;
    public final boolean hardened;

    FacadeKind(String itemPath, boolean hidesWires, boolean hardened) {
        this.itemPath = itemPath;
        this.hidesWires = hidesWires;
        this.hardened = hardened;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    static Optional<FacadeKind> byId(String id) {
        for (FacadeKind k : values()) if (k.id().equals(id)) return Optional.of(k);
        return Optional.empty();
    }
}
