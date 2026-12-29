package com.cybersicilian.exile_core.recipes;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * What the character at this client has met ({@link Met}), so what the Ledger can show them. Off (everything known) on
 * a server without Exile Core, which never says; on one with it, nothing is known from joining until it has said
 * ({@link #await}), so the Catalogue never shows the whole registry for the first moments of a session.
 */
public final class Known {
    @Nullable
    private static Set<String> met;

    // Keep each id once. Plain namespace:path pairs can be tested directly from a registry key.
    // Other keys, including fluid:namespace:path and effect:namespace:path, stay intact in met.
    private static Map<String, Set<String>> paths = Map.of();

    private static int snapshot;
    private static boolean preview;

    /** The advancement tree illustrates future steps. This render scope grants no discovery or actions. */
    public static boolean previewing() { return preview; }

    public static <T> T preview(java.util.function.Supplier<T> draw) {
        boolean before = preview;
        preview = true;
        try {
            return draw.get();
        } finally {
            preview = before;
        }
    }

    private Known() {}

    /** A full replacement can forget things. An incremental discovery only adds to them. */
    public static int snapshot() { return snapshot; }

    static void learn(Met.Sync news) {
        if (news.whole()) {
            snapshot++;
            met = new HashSet<>();
            paths = new HashMap<>();
        }
        if (met == null) return;
        boolean changed = news.whole();
        for (String key : news.ids()) {
            int split = separator(key);
            if (split < 0) changed |= met.add(key);
            else changed |= paths.computeIfAbsent(key.substring(0, split), k -> new HashSet<>())
                    .add(key.substring(split + 1));
        }
        if (news.whole()) RecipeBook.discoveryChanged();
        else if (changed) RecipeBook.discovered(news.ids());
    }

    private static int separator(String key) {
        if (!Catalogue.DEFER) return -1;
        int split = key.indexOf(':');
        return split > 0 && split == key.lastIndexOf(':') ? split : -1;
    }

    private static boolean hasPath(String namespace, String path) {
        var known = paths.get(namespace);
        return known != null && known.contains(path);
    }

    /** Joined a server that keeps what is met: until its first word, nothing that is met is known. */
    public static void await() {
        if (met != null) return;
        met = new HashSet<>();
        paths = new HashMap<>();
        RecipeBook.discoveryChanged();
    }

    public static void forget() {
        met = null;
        paths = Map.of();
        Catalogue.releaseSources();
        RecipeBook.reload();
    }

    public static boolean knowsItem(ResourceLocation id) {
        return met == null || (Catalogue.DEFER ? hasPath(id.getNamespace(), id.getPath()) : met.contains(id.toString()));
    }

    public static boolean on() { return met != null; }

    /** Items, fluids and effects are met; anything else is known from the start. */
    public static boolean knows(Thing t) {
        if (met == null) return true;
        if (t instanceof ItemThing) return knowsItem(t.id());
        if (!(t instanceof FluidThing) && !t.key().startsWith("effect:")) return true;
        String key = t.family();
        int split = separator(key);
        return split < 0 ? met.contains(key) : hasPath(key.substring(0, split), key.substring(split + 1));
    }

    /** A local bookmark or a saved choice cannot reveal a hidden or undiscovered item. */
    public static boolean visible(Thing t) { return knows(t) && !RecipeBook.hidden(t); }

    /** Whether any of the options has been met; a place that takes nothing asks for nothing. */
    public static boolean knows(Things things) {
        return met == null || things.isEmpty() || things.options().stream().anyMatch(Known::visible);
    }
}
