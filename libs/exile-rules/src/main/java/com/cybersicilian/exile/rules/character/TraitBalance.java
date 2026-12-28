package com.cybersicilian.exile.rules.character;

/** Composition rules for effects that would otherwise multiply, cancel, or bypass a cost. */
public final class TraitBalance {
    private TraitBalance() {}

    public static int townStanding(int base, boolean silver, boolean notorious) {
        int standing = base - (notorious ? 20 : 0);
        if (!silver) return standing;
        if (notorious) return standing + 10;
        return standing + (standing < 0 ? Math.min(20, -standing / 2) : 20);
    }

    /** Drinking magic already halves the incoming hit. The ward then stops a quarter of the rest. */
    public static double wardScale(double scale, boolean drinksMagic) {
        return drinksMagic && scale > 0 && scale < 1 ? (1 + scale) / 2 : scale;
    }

    /** One source of concealment, with a distinct noise floor even for a hidden character. */
    public static double visibility(boolean unnoticed, boolean heavy, boolean concealed) {
        if (concealed) return heavy ? 0.5 : 0.1;
        if (heavy) return unnoticed ? 1.275 : 1.5;
        return unnoticed ? 0.7 : 1;
    }

    public static float melee(float base, boolean ambush, boolean bare) {
        if (base <= 0) return 0;
        return base * (ambush ? 2 : 1) + (bare ? 3 : 0);
    }

    /** Only a harmful fall can be shared. The attack caps at six hearts, the fall does not. */
    public static float landing(float harm) {
        return harm > 0 ? Math.min(12, harm + 2) : 0;
    }

    /** Idle Mending can save half a kill heal for later, at most one large kill in reserve. */
    public static float bank(float reserve, float killHeal) {
        return Math.min(3, reserve + killHeal / 2);
    }

    public static float idlePulse(boolean needsKill, float reserve, boolean starvingKnitter) {
        if (starvingKnitter) return 0;
        return needsKill ? Math.clamp(reserve, 0f, 1f) : 1;
    }
}
