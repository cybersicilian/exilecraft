package com.cybersicilian.exile_core.cue;

import net.minecraft.server.level.ServerPlayer;

/** An entity that answers the buttons of a {@link Talk} box. */
@FunctionalInterface
public interface Talker {
    /** Optional appearance at the meeting. Older entries and speakers without a portrait keep the ink silhouette. */
    default net.minecraft.nbt.CompoundTag diaryPortrait() { return null; }

    /** Public details already visible at the meeting. */
    default net.minecraft.network.chat.Component diaryDescription(ServerPlayer player) {
        return net.minecraft.network.chat.Component.empty();
    }

    /**
     * {@code player} pressed {@code option} (one of the ids this talker sent, or {@link Talk#CLOSE} when the box
     * closed). Answer with {@link Talk#open} to say something new, open another screen, or do nothing to leave it.
     */
    void choose(ServerPlayer player, String option);
}
