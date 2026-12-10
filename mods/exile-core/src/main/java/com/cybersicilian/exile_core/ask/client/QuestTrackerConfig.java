package com.cybersicilian.exile_core.ask.client;

import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code config/exile_core-quest_tracker.toml} (client): how much of the quest tracker shows (#2683). Sneaking and
 * pressing the Ledger key turns it to the next view ({@link QuestTracker#turn}); the Ledger's settings show it too.
 */
public final class QuestTrackerConfig {
    /** The whole panel; only the wanted things with their marks and days; or nothing. */
    public enum View {
        FULL, ICONS, HIDDEN;

        View next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private static final ModConfigSpec.EnumValue<View> VIEW;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        VIEW = b.comment("How the quests you have taken show in the top right corner: FULL (icon, who asked, where, days left), ICONS (icon, ready mark and days only) or HIDDEN. Sneak and press the Ledger key to turn it.")
                .defineEnum("view", View.FULL);
        SPEC = b.build();
    }

    private QuestTrackerConfig() {}

    /** Registers the client file on Core's container; called once when the tracker loads. */
    static void register() {
        ModList.get().getModContainerById(ExileCore.MODID)
                .ifPresent(c -> c.registerConfig(ModConfig.Type.CLIENT, SPEC, "exile_core-quest_tracker.toml"));
    }

    public static View view() {
        try {
            return VIEW.get();
        } catch (IllegalStateException notLoaded) {
            return VIEW.getDefault();
        }
    }

    /** Sets and saves the view; ignored before the file has loaded. */
    static void set(View v) {
        try {
            VIEW.set(v);
            VIEW.save();
        } catch (IllegalStateException notLoaded) {
            // the file loads with the client; a press before then changes nothing
        }
    }
}
