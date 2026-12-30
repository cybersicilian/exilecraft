package com.cybersicilian.exile_core.multiblock.panel;

import java.util.Arrays;

/** Exact encoded fields are stable across stack copies and immune to later in-place mutations.
 * A null field means unchanged. A list going empty still has an explicit encoded length. */
record PanelBands(byte[][] fields) {
    static final int CREW = 9, SIGNALS = 14, COUNT = 15, ALL = (1 << COUNT) - 1;

    PanelBands {
        if (fields.length != COUNT) throw new IllegalArgumentException("wrong field count");
    }

    PanelBands withSignals(byte[] signals) {
        var copy = fields.clone();
        copy[SIGNALS] = signals;
        return new PanelBands(copy);
    }

    PanelBands withCrew(byte[] crew) {
        var copy = fields.clone();
        copy[CREW] = crew;
        return new PanelBands(copy);
    }

    int mask() {
        int mask = 0;
        for (int i = 0; i < COUNT; i++) if (fields[i] != null) mask |= 1 << i;
        return mask;
    }

    PanelBands since(PanelBands previous) {
        if (previous == null) return this;
        var changes = fields.clone();
        for (int i = 0; i < COUNT; i++) if (Arrays.equals(fields[i], previous.fields[i])) changes[i] = null;
        return new PanelBands(changes);
    }

    PanelBands applyTo(PanelBands previous) {
        if (mask() == ALL) return this;
        if (previous == null) throw new IllegalArgumentException("missing panel baseline");
        var combined = previous.fields.clone();
        for (int i = 0; i < COUNT; i++) if (fields[i] != null) combined[i] = fields[i];
        return new PanelBands(combined);
    }
}
