package com.cybersicilian.exile_core.hints.client;

import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code config/exile_core-hint_journal.toml} (client): how the hint journal shows. Sneaking and tapping the How-to key
 * turns it to the next view ({@link HintJournal#turn}); the Ledger's settings show it too.
 */
public final class HintJournalConfig {
    /** Open for a new hint and at a station it tells of, else folded to a tab; always open; or nothing. */
    public enum View {
        AUTO, OPEN, HIDDEN;

        View next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private static final ModConfigSpec.EnumValue<View> VIEW;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        VIEW = b.comment("How your latest hints show at the left of the screen: AUTO (opens for a new hint and at its station, else a small tab), OPEN (always open) or HIDDEN. Sneak and tap the How-to key to turn it.")
                .defineEnum("view", View.AUTO);
        SPEC = b.build();
    }

    private HintJournalConfig() {}

    static void register() {
        ModList.get().getModContainerById(ExileCore.MODID)
                .ifPresent(c -> c.registerConfig(ModConfig.Type.CLIENT, SPEC, "exile_core-hint_journal.toml"));
    }

    static View view() {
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
