package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.implant.ImplantConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/exile_core-implants.toml}: the numbers of the implant rules (design bible: Body, movement and implants). */
public final class ImplantSettings {
    private static final ModConfigSpec.DoubleValue FLOOR;
    private static final ModConfigSpec.IntValue BASE_SLOTS;
    private static final ModConfigSpec.IntValue FRAME_SLOTS;
    private static final ModConfigSpec.IntValue COOLDOWN;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("implants");
        FLOOR = b.comment("Share of its effect an implant keeps when its body part is at zero health (a hurt limb weakens",
                        "its implant until it heals; full health gives 100%).")
                .defineInRange("strength_floor", ImplantConfig.DEFAULTS.strengthFloor(), 0.0, 1.0);
        BASE_SLOTS = b.comment("Implants each body part holds at first.")
                .defineInRange("base_slots", ImplantConfig.DEFAULTS.baseSlots(), 0, 4);
        FRAME_SLOTS = b.comment("Extra slots per body part once the implant frame is fitted (Act 9).")
                .defineInRange("frame_slots", ImplantConfig.DEFAULTS.frameSlots(), 0, 4);
        COOLDOWN = b.comment("Ticks before the same implant item can be used again after a fitting.")
                .defineInRange("install_cooldown_ticks", 40, 0, 1200);
        b.pop();
        SPEC = b.build();
    }

    private ImplantSettings() {}

    /** The rule numbers; the defaults until the config file has loaded, so the rules hold from the first tick. */
    public static ImplantConfig rules() {
        try {
            return new ImplantConfig(FLOOR.get(), BASE_SLOTS.get(), FRAME_SLOTS.get());
        } catch (IllegalStateException notLoaded) {
            return ImplantConfig.DEFAULTS;
        }
    }

    public static int cooldownTicks() {
        try {
            return COOLDOWN.get();
        } catch (IllegalStateException notLoaded) {
            return COOLDOWN.getDefault();
        }
    }
}
