package com.cybersicilian.exile_core.recipes;

import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;

/**
 * What the character at this client has met ({@link Met}), so what the Ledger can show them. Off (everything known) on
 * a server without Exile Core, which never says; on one with it, nothing is known from joining until it has said
 * ({@link #await}), so the Catalogue never shows the whole registry for the first moments of a session.
 */
public final class Known {
    @Nullable
    private static Set<String> met;

    private Known() {}

    static void learn(Met.Sync news) {
        if (news.whole()) met = new HashSet<>();
        if (met == null) return;
        if (met.addAll(news.ids()) || news.whole()) Catalogue.reload();
    }

    /** Joined a server that keeps what is met: until its first word, nothing that is met is known. */
    public static void await() {
        if (met != null) return;
        met = new HashSet<>();
        Catalogue.reload();
    }

    public static void forget() {
        met = null;
        Catalogue.releaseSources();
        RecipeBook.reload();
    }

    public static boolean on() { return met != null; }

    /** Items, fluids and effects are met; anything else is known from the start. */
    public static boolean knows(Thing t) {
        if (met == null) return true;
        boolean kept = t instanceof ItemThing || t instanceof FluidThing || t.key().startsWith("effect:");
        return !kept || met.contains(t.family());
    }

    /** Whether any of the options has been met; a place that takes nothing asks for nothing. */
    public static boolean knows(Things things) {
        return met == null || things.isEmpty() || things.options().stream().anyMatch(Known::knows);
    }
}
