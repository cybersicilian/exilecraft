package com.cybersicilian.exile.compat.quark;

import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;

/**
 * Quark's wooden posts are never registered (#1360, Ian 1 Dec: "Quark wood posts out"). Each post has 4,374 block states
 * (waterlogged, axis and a chain or none on each of six sides); 14 woods with a plain and a stripped post made 122,472
 * states, about 60 MB of the 8 GB heap for the whole session.
 *
 * <p>Quark fires its registration event to every module, enabled or not, so switching the module off in its config only
 * hides the posts. {@code quark.SkipWoodenPostsMixin} skips the module's registration instead. Quark's own data still
 * names the posts in required tag entries ({@code minecraft:mineable/axe}, {@code quark:posts}, non-flammable wood), and
 * a missing required entry makes the whole tag fail to load, so {@code quark.SkippedTagEntryMixin} counts an entry for a
 * skipped post as present.
 */
public final class SkippedPosts {
    private static final Pattern POST = Pattern.compile("(stripped_)?[a-z0-9_]+_post");

    private SkippedPosts() {
    }

    /** Whether an id is one of Quark's wooden posts, which this patch never registers. */
    public static boolean isSkipped(ResourceLocation id) {
        return "quark".equals(id.getNamespace()) && POST.matcher(id.getPath()).matches();
    }
}
