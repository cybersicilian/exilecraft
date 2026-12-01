package com.cybersicilian.exile_core.technique;

import net.minecraft.server.level.ServerPlayer;

/**
 * What a caller of {@link Techniques#play} does at the technique's moments. All run on the server thread. Exactly one
 * of {@link #onEnd} and {@link #onCancel} runs, once, after the marks that were reached.
 */
@FunctionalInterface
public interface TechniqueListener {
    TechniqueListener NONE = (player, mark) -> {};

    /** A named mark was reached ({@code release}, {@code hit}, ...). */
    void onMark(ServerPlayer player, String mark);

    /** It played to its end. */
    default void onEnd(ServerPlayer player) {}

    /** It was cut short before its end; marks not yet reached never fire. */
    default void onCancel(ServerPlayer player, Cancel why) {}

    /** Why a technique stopped early. */
    enum Cancel {
        /** The player died or was removed. */
        DIED,
        /** The player changed hotbar slot or swapped hands. */
        SWAPPED,
        /** The player logged out. */
        LOGGED_OUT,
        /** The player changed dimension. */
        LEFT_LEVEL,
        /** Another technique started over it. */
        REPLACED,
        /** Code stopped it ({@link Techniques#stop}). */
        STOPPED
    }
}
