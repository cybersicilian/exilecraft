package com.cybersicilian.exile.rules.recipes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * A set of resource-id patterns: an exact id ({@code botania:mana_pool}) or a glob in which {@code *} stands for any run of
 * characters, slashes included ({@code enderio:*}, {@code mysticalagriculture:seeds/*}, {@code *:*_dust}). Nothing else is
 * special. Exact IDs use a hash set. A single trailing star needs only a prefix match.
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
        return exact.contains(id) || matchesWildcard(id);
    }

    private boolean matchesWildcard(String id) {
        for (String prefix : prefixes) if (id.startsWith(prefix)) return true;
        for (Pattern g : globs) if (g.matcher(id).matches()) return true;
        return false;
    }

    /**
     * An ordered snapshot for callers that already have separate namespace and path strings.
     * Match exactly as a scan of {@code namespace + ":" + path} would, without building that
     * string unless an earlier rule has a general glob. Bare names never imply a namespace.
     */
    public static final class Index<T> {
        private record Prefix(int row, String path) {}
        private record Wildcard(int row, IdPatterns patterns) {}

        private static final class Namespace {
            private final Map<String, Integer> exact = new HashMap<>();
            private final List<Prefix> prefixes = new ArrayList<>();

            int first(String path) {
                int direct = exact.getOrDefault(path, -1);
                for (int i = 0; i < prefixes.size(); i++) {
                    Prefix prefix = prefixes.get(i);
                    if (direct >= 0 && prefix.row >= direct) break;
                    if (path.startsWith(prefix.path)) return prefix.row;
                }
                return direct;
            }
        }

        private final List<T> rows;
        private final Map<String, Namespace> namespaces = new HashMap<>();
        private final List<Wildcard> general = new ArrayList<>();

        public Index(List<T> groups, Function<? super T, IdPatterns> patterns) {
            rows = List.copyOf(groups);
            for (int i = 0; i < rows.size(); i++) {
                IdPatterns group = patterns.apply(rows.get(i));
                for (String id : group.exact) {
                    int colon = id.indexOf(':');
                    if (colon >= 0) space(id, colon).exact.putIfAbsent(id.substring(colon + 1), i);
                }
                boolean fallback = !group.globs.isEmpty();
                for (String prefix : group.prefixes) {
                    int colon = prefix.indexOf(':');
                    if (colon < 0) fallback = true;
                    else space(prefix, colon).prefixes.add(new Prefix(i, prefix.substring(colon + 1)));
                }
                if (fallback) general.add(new Wildcard(i, group));
            }
        }

        private Namespace space(String id, int colon) {
            return namespaces.computeIfAbsent(id.substring(0, colon), ignored -> new Namespace());
        }

        public List<T> rows() { return rows; }

        /** The first matching value, or null. */
        public T match(String namespace, String path) {
            int row = first(namespace, path);
            return row < 0 ? null : rows.get(row);
        }

        /** The first matching row, or -1. */
        public int first(String namespace, String path) {
            Namespace space = namespaces.get(namespace);
            int found = space == null ? -1 : space.first(path);
            if (general.isEmpty()) return found;
            String id = namespace + ":" + path;
            for (var entry : general) {
                if (found >= 0 && entry.row >= found) break;
                if (entry.patterns.matchesWildcard(id)) return entry.row;
            }
            return found;
        }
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
