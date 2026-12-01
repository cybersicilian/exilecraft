package com.cybersicilian.exile.rules.keys;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * A set of registry ids written the way a pack author thinks of them: a literal id ({@code create:schematic}), a
 * glob ({@code chiselsandbits:*}, {@code *:*tube*}) or a tag ({@code #c:tools/bow}). Matches items, entity types,
 * anything with a namespaced id. The tag test is the caller's, so this stays free of any game classes.
 */
public record IdPattern(List<String> globs, List<String> tags) {
    public static final IdPattern ANY = new IdPattern(List.of("*"), List.of());
    /** Compiled globs, shared: contextual keys test every binding's patterns each tick (#205), so each compiles once. */
    private static final Map<String, Pattern> COMPILED = new ConcurrentHashMap<>();

    public IdPattern {
        globs = List.copyOf(globs);
        tags = List.copyOf(tags);
    }

    /** Entries starting with {@code #} are tags; the rest are ids, where {@code *} stands for any run of characters. */
    public static IdPattern of(List<String> entries) {
        List<String> globs = new ArrayList<>(), tags = new ArrayList<>();
        for (String e : entries) {
            if (e.startsWith("#")) tags.add(e.substring(1));
            else globs.add(e);
        }
        return new IdPattern(globs, tags);
    }

    public boolean matches(String id, Predicate<String> hasTag) {
        if (id == null) return false;
        for (String g : globs) if (glob(g).matcher(id).matches()) return true;
        for (String t : tags) if (hasTag.test(t)) return true;
        return false;
    }

    /** No tags and no wildcards: the set is exactly the listed ids. */
    public boolean isLiteral() {
        return tags.isEmpty() && globs.stream().noneMatch(g -> g.contains("*"));
    }

    /**
     * True only when nothing can match both: no tags on either side, and every pair of entries differs in a
     * namespace that neither leaves open ({@code create:*} and {@code createbigcannons:*}) or is two different
     * literal ids. Anything else might overlap.
     */
    public boolean disjointFrom(IdPattern o) {
        if (!tags.isEmpty() || !o.tags.isEmpty()) return false;
        for (String a : globs) for (String b : o.globs) if (!entriesDisjoint(a, b)) return false;
        return true;
    }

    private static boolean entriesDisjoint(String a, String b) {
        if (!a.contains("*") && !b.contains("*")) return !a.equals(b);
        String na = namespace(a), nb = namespace(b);
        return na != null && nb != null && !na.equals(nb);
    }

    /** The namespace when it is written out in full, else null. */
    private static String namespace(String entry) {
        int colon = entry.indexOf(':');
        if (colon < 0) return null;
        String ns = entry.substring(0, colon);
        return ns.contains("*") ? null : ns;
    }

    private static Pattern glob(String g) {
        return COMPILED.computeIfAbsent(g, IdPattern::compile);
    }

    private static Pattern compile(String g) {
        StringBuilder re = new StringBuilder();
        for (String part : g.split("\\*", -1)) {
            if (!re.isEmpty()) re.append(".*");
            re.append(Pattern.quote(part));
        }
        return Pattern.compile(re.toString());
    }
}
