package com.cybersicilian.exile_core.multiblock.form;

import java.util.Locale;

/** Frame order. Limits are per face and tick. Late power grades carry one to three fusion rings. */
enum PanelGrade {
    PRIMITIVE(1, 125, 625, 1),
    BRASS(2, 250, 2_500, 1),
    BRONZE(4, 500, 5_000, 1),
    STEEL(8, 1_000, 8_192, 2),
    COBALT(16, 2_000, 16_384, 4),
    DURATIUM(32, 4_000, 24_576, 8);

    final int items, millibuckets, fe, lanes;

    PanelGrade(int items, int millibuckets, int fe, int lanes) {
        this.lanes=lanes;
        this.items=items;
        this.millibuckets=millibuckets;
        this.fe=fe;
    }

    String id() { return name().toLowerCase(Locale.ROOT); }

    String item(FrameSocket.Role role) {
        return this==BRASS && !role.rated() ? role.id : id()+"_"+role.id;
    }

    // Pre-rack blocks encoded the face as a role plus a clamped 1–3 rating.
    static PanelGrade legacy(FrameSocket.Role role, int frame) {
        if (!role.rated() || frame<=1) return BRASS;
        return frame==2 ? BRONZE : COBALT;
    }
}
