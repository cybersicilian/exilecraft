package com.cybersicilian.exile.rules.recipes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A set of resource-id patterns: an exact id ({@code botania:mana_pool}) or a glob in which {@code *} stands for any run of
 * characters, slashes included ({@code enderio:*}, {@code mysticalagriculture:seeds/*}, {@code *:*_dust}). Nothing else is
 * special. Exact ids and single trailing-star prefixes are answered from hash sets, so ten thousand ids cost one lookup.
 * The same rules are mirrored in {@code tools/progression/recipe_rules.py}; both are held to
 * {@code src/test/resources/recipe_rules_cases.txt}.
 */
public final class IdPatterns {
    public static final IdPatterns NONE = new IdPatterns(List.of());

    private final Set<String> exact = new HashSet<>();
    private final List<String> prefixes = new ArrayList<>();
    private final List<Pattern> globs = new ArrayList<>();
    private final int size;

    public IdPatterns(Collection<String> patterns) {
        int n = 0;
        for (String raw : patterns) {
            String p = raw.trim();
            if (p.isEmpty()) continue;
            n++;
            int star = p.indexOf('*');
            if (star < 0) exact.add(p);
            else if (star == p.length() - 1) prefixes.add(p.substring(0, star));
            else globs.add(toRegex(p));
        }
        size = n;
    }

    /** Whether {@code id} matches any pattern. */
    public boolean matches(String id) {
        if (id == null) return false;
        if (exact.contains(id)) return true;
        for (String prefix : prefixes) if (id.startsWith(prefix)) return true;
        for (Pattern g : globs) if (g.matcher(id).matches()) return true;
        return false;
    }

    public boolean isEmpty() { return size == 0; }

    public int size() { return size; }

    private static Pattern toRegex(String glob) {
        StringBuilder re = new StringBuilder();
        int from = 0;
        for (int star = glob.indexOf('*'); star >= 0; star = glob.indexOf('*', from)) {
            if (star > from) re.append(Pattern.quote(glob.substring(from, star)));
            re.append(".*");
            from = star + 1;
        }
        if (from < glob.length()) re.append(Pattern.quote(glob.substring(from)));
        return Pattern.compile(re.toString());
    }
}
