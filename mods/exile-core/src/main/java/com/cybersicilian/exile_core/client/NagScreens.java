package com.cybersicilian.exile_core.client;

import java.util.Set;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Other mods' nag screens never open (Ian, 2026-12-09: no popups when a character spawns in; "PUNCHY! It was punchy").
 * Each is refused by class name as it opens, so the mod need not be loaded for this to compile. None of them is a
 * setting the player needs: the pack has already decided what they ask. Mods whose notice has a setting are switched
 * off in their pack config instead (Confluence's softcore question, {@code confluence-common.toml}).
 */
public final class NagScreens {
    /** The refused screens: a mod's first-join tour, or a warning about a pack or mod the pack has already settled. */
    static final Set<String> REFUSED = Set.of(
            "punchymoves.client.tutorial.TutorialScreen",             // Punchy Moves' first-join tour (camera, emotes, settings)
            "punchymoves.client.ui.MissingMovesPackScreen",           // its "enable the moves pack" warning
            "punchymoves.client.ui.MissingFirstPersonScreen",         // its "download Punchy" warning
            "punchymoves.client.ui.ConflictingAnimationsScreen",      // its clash warning with Not Enough Animations
            "punchy.client.gui.CompatibilityWarningScreen",           // Punchy's startup and missing-pack warnings
            "org.confluence.mod.client.gui.AskForSoftcoreScreen");    // Confluence's "Difficulty Selection" (also off in its config)

    private NagScreens() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            Screen next = e.getNewScreen();
            if (next != null && REFUSED.contains(next.getClass().getName())) e.setCanceled(true);
        });
    }
}
