package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Bookkeeping for the action-bar ban ({@code mixin.ActionBarMixin}): each distinct message is logged once, as
 * {@code Dropped action-bar text: <key>}, so {@code logs/latest.log} after a playthrough is the audit of which
 * mods still send it and which of those deserve a {@link com.cybersicilian.exile_core.cue.Cue} instead.
 */
public final class ActionBar {
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();

    private ActionBar() {}

    public static void dropped(Component message) {
        String key = key(message);
        if (SEEN.size() < 512 && SEEN.add(key)) ExileCore.LOGGER.info("Dropped action-bar text: {}", key);
    }

    /** The translation key, or the start of a literal message. */
    static String key(Component message) {
        if (message.getContents() instanceof TranslatableContents t) return t.getKey();
        String s = message.getString();
        return "literal: " + (s.length() > 48 ? s.substring(0, 48) : s);
    }
}
