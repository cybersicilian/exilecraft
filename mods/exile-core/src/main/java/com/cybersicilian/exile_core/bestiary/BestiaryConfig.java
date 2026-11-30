package com.cybersicilian.exile_core.bestiary;

import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/exile_core-bestiary.toml}: the numbers of the Artificer's Bestiary (design bible: bestiary stages). */
public final class BestiaryConfig {
    private static final ModConfigSpec.DoubleValue STUDY_XP;
    private static final ModConfigSpec.IntValue SKETCH_COOLDOWN;
    private static final ModConfigSpec.DoubleValue SKETCH_REACH;
    private static final ModConfigSpec.IntValue STUDIES_PER_KILL;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("bestiary");
        STUDY_XP = b.comment("Base Exploration XP for reaching a page stage (the first time, paid five times over).")
                .defineInRange("study_xp", 30.0, 0.0, 10000.0);
        SKETCH_COOLDOWN = b.comment("Ticks before the sketching kit can be used again.")
                .defineInRange("sketch_cooldown_ticks", 100, 0, 72000);
        SKETCH_REACH = b.comment("How far, in blocks, the sketching kit reaches to a creature in sight.")
                .defineInRange("sketch_reach", 8.0, 1.0, 64.0);
        STUDIES_PER_KILL = b.comment("Studies a player's kill of a creature counts for.")
                .defineInRange("studies_per_kill", 1, 0, 100);
        b.pop();
        SPEC = b.build();
    }

    private BestiaryConfig() {}

    public static double studyXp() { return get(STUDY_XP); }

    public static int sketchCooldown() { return get(SKETCH_COOLDOWN); }

    public static double sketchReach() { return get(SKETCH_REACH); }

    public static int studiesPerKill() { return get(STUDIES_PER_KILL); }

    /** The default until the config file has loaded, so the rules hold from the first tick. */
    private static <T> T get(ModConfigSpec.ConfigValue<T> v) {
        try {
            return v.get();
        } catch (IllegalStateException notLoaded) {
            return v.getDefault();
        }
    }
}
