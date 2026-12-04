package com.cybersicilian.primal.rules;

/**
 * How well a forged piece was made. Primal only grades it; what a grade does is up to the mod that consumes the part
 * (Exile Tinkers maps it to the tool's affix slots). Grades come from the forging's mistakes, and for a metal that
 * hardens, from its heat treatment: an unquenched piece is soft and can't be better than {@link #SOUND}; a quenched,
 * untempered one is brittle ({@link #CRUDE}); a quench spoiled by overheating in the temper is soft again.
 */
public enum Quality {
    CRUDE, SOUND, FINE, MASTERWORK;

    /** The grade from forging alone: 0 or 1 mistakes masterwork, up to 5 fine, up to 12 sound, more crude. */
    public static Quality ofMistakes(int mistakes) {
        if (mistakes <= 1) {
            return MASTERWORK;
        }
        if (mistakes <= 5) {
            return FINE;
        }
        if (mistakes <= 12) {
            return SOUND;
        }
        return CRUDE;
    }

    /**
     * The grade once heat treatment is counted.
     *
     * @param hardens  whether the metal is one that quenching hardens (steels)
     * @param hardened whether it was quenched from working heat (and the hardness not drawn out again)
     * @param temper   the temper colour since the quench
     * @param wanted   the colour the piece's pattern asks for ({@link Heat.Temper#NONE} for any)
     */
    public static Quality treated(Quality forged, boolean hardens, boolean hardened, Heat.Temper temper,
                                  Heat.Temper wanted) {
        if (!hardens) {
            return forged;
        }
        if (!hardened) {
            return min(forged, SOUND);
        }
        if (temper == Heat.Temper.NONE) {
            return CRUDE;
        }
        if (wanted != Heat.Temper.NONE && temper != wanted) {
            return min(forged, FINE);
        }
        return forged;
    }

    public static Quality min(Quality a, Quality b) {
        return a.ordinal() <= b.ordinal() ? a : b;
    }
}
