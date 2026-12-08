package com.cybersicilian.exile_core.client.perf;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * The topics the Video spread's settings fall under, in the order their names stand under its title (Ian, 2026-12-07:
 * "We need better organization of settings pages"). Every mod's pages in Sodium's video settings (Sodium's own, Sodium
 * Extra's, More Culling's, ...) go to the topic that claims the page name's translation key, so a topic gathers one
 * kind of setting whichever mod adds it, each page a heading within it. A key ending in a dot claims every key it
 * begins; a mod's pages may be claimed whole (Iris's go to Shaders, after the book's own shader lines). A page no topic
 * claims goes to Misc.
 */
enum VideoTopic {
    QUALITY("sodium.options.pages.general", "sodium.options.pages.quality", "sodium-extra.option.render"),
    EFFECTS("sodium-extra.option.animations", "options.particles", "sodium-extra.option.details"),
    CULLING("moreculling.config.category."),
    PERFORMANCE("sodium.options.pages.performance", "sodium.options.pages.advanced"),
    SHADERS,
    MISC;

    /** Mods whose pages stay out of the book: Reese's Sodium Options sets up a screen the book replaces. */
    static final Set<String> LEFT_OUT = Set.of("reeses_sodium_options");

    /** The mod whose pages are the Shaders topic's; its page that only opens its own screen (Shader Packs) is left out. */
    static final String SHADER_MOD = "iris";

    /**
     * Sodium's options that are the game's own, already written on the Sight and Comfort spreads (Sodium's General page
     * repeats them); every other one of the game's options it holds (fullscreen resolution, biome blend, ...) stays.
     */
    static final Set<String> ELSEWHERE = Set.of("options.renderDistance", "options.simulationDistance", "options.gamma",
            "options.guiScale", "options.fullscreen", "options.vsync", "options.framerateLimit", "options.viewBobbing",
            "options.attackIndicator", "options.autosaveIndicator", "options.graphics", "options.particles",
            "options.renderClouds", "options.ao", "options.entityShadows", "options.fov");

    private final List<String> keys;

    VideoTopic(String... keys) { this.keys = List.of(keys); }

    static VideoTopic of(String mod, Component pageName) {
        if (mod.equals(SHADER_MOD)) return SHADERS;
        String key = key(pageName);
        if (key != null) {
            for (VideoTopic t : values()) {
                for (String k : t.keys) if (k.endsWith(".") ? key.startsWith(k) : key.equals(k)) return t;
            }
        }
        return MISC;
    }

    /** The translation key a name is written from, or null for a literal one. */
    static String key(Component name) {
        return name.getContents() instanceof TranslatableContents t ? t.getKey() : null;
    }

    Component title() { return Component.translatable("exile_core.ledger.settings.topic." + name().toLowerCase(Locale.ROOT)); }
}
