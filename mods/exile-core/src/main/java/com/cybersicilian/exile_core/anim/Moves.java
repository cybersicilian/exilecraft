package com.cybersicilian.exile_core.anim;

import net.minecraft.resources.ResourceLocation;

/**
 * The one door from Exile's systems to body animation (docs/animation.md).
 *
 * <p>A system says what the player is doing, as a moment ("exile:forge/hammer_strike") or a held condition
 * ("exile:station/at_anvil"); it never names an animation mod. The animation packs bind clips to those names. An
 * adapter installs the {@link Sink} at client setup when an animation mod is present (Punchy! and Punchy! Moves:
 * {@code compat/punchy}); with none installed every call is a no-op, so callers never check for a mod.
 *
 * <p>Client side only. Calls may come from any client thread; the sink queues them for the next tick.
 */
public final class Moves {

    /** What an animation adapter does with a moment, a clip request or a condition. */
    public interface Sink {
        /** A one-off beat of an action (a hammer strike, a reload's chamber, a door pulled open). */
        void moment(ResourceLocation id);

        /** Plays a named clip directly, for actions with no moment of their own. */
        void play(ResourceLocation clip);

        /** A state that holds until cleared (working at a station, carrying a load, transformed). */
        void condition(ResourceLocation id, boolean on);
    }

    private static final Sink NONE = new Sink() {
        @Override public void moment(ResourceLocation id) {}
        @Override public void play(ResourceLocation clip) {}
        @Override public void condition(ResourceLocation id, boolean on) {}
    };

    private static volatile Sink sink = NONE;

    private Moves() {}

    /** Called once by the adapter for the animation mod that is present. */
    public static void install(Sink adapter) {
        sink = adapter == null ? NONE : adapter;
    }

    public static boolean active() {
        return sink != NONE;
    }

    /** {@code path} is "system/beat", in the exile namespace. */
    public static void moment(String path) {
        sink.moment(id(path));
    }

    public static void play(String path) {
        sink.play(id(path));
    }

    public static void condition(String path, boolean on) {
        sink.condition(id(path), on);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("exile", path);
    }
}
