package com.cybersicilian.exile.rules.character;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A test on a character's {@link DialogueTags}, written as one short line: terms separated by spaces, every one of
 * which must hold; a term is one tag or several joined by {@code |} (any of them), and {@code !} before a term means
 * none of its tags. {@code "mage|zealot !notorious"} opens for a mage or a zealot who is not notorious. An empty line
 * always opens.
 *
 * @param need  the terms that must each find one of their tags
 * @param never the tags none of which may be carried
 */
public record TagGate(List<Set<String>> need, Set<String> never) {
    private static final Pattern TAG = Pattern.compile("[a-z0-9_]+");
    public static final TagGate OPEN = new TagGate(List.of(), Set.of());

    public TagGate {
        need = need.stream().map(TagGate::ordered).toList();   // order kept: shown() names the first that fits
        never = ordered(never);
    }

    private static Set<String> ordered(Set<String> in) {
        return java.util.Collections.unmodifiableSet(new LinkedHashSet<>(in));
    }

    /** Whether {@code id} can be a tag: lower-case letters, digits and underscores. */
    public static boolean isTag(String id) { return id != null && TAG.matcher(id).matches(); }

    /** Reads a gate; throws on a term that names no tag. */
    public static TagGate parse(String text) {
        if (text == null || text.isBlank()) return OPEN;
        List<Set<String>> need = new ArrayList<>();
        Set<String> never = new LinkedHashSet<>();
        for (String term : text.trim().split("\\s+")) {
            boolean not = term.startsWith("!");
            Set<String> any = new LinkedHashSet<>();
            for (String t : (not ? term.substring(1) : term).split("\\|", -1)) {
                if (!isTag(t)) throw new IllegalArgumentException("not a tag in \"" + text + "\": \"" + t + "\"");
                any.add(t);
            }
            if (not) never.addAll(any);
            else need.add(any);
        }
        return new TagGate(need, never);
    }

    public boolean test(Set<String> tags) {
        return matches(tags::contains);
    }

    /** Lazy evaluation for facts that need a world or inventory query. */
    public boolean matches(java.util.function.Predicate<String> present) {
        for (Set<String> any : need) if (any.stream().noneMatch(present)) return false;
        for (String t : never) if (present.test(t)) return false;
        return true;
    }

    /**
     * The tag to show on a reply this gate opened, as Baldur's Gate 3 labels one {@code [Mage]}: the first of the first
     * term's tags the character carries. Empty when the gate is shut, or asks only what the character is not.
     */
    public Optional<String> shown(Set<String> tags) {
        if (!test(tags) || need.isEmpty()) return Optional.empty();
        return need.get(0).stream().filter(tags::contains).findFirst();
    }

    /** Every tag the gate names, for checking it against the table. */
    public Set<String> named() {
        Set<String> out = new LinkedHashSet<>(never);
        need.forEach(out::addAll);
        return out;
    }

    @Override
    public String toString() {
        List<String> terms = new ArrayList<>();
        need.forEach(any -> terms.add(String.join("|", any)));
        if (!never.isEmpty()) terms.add("!" + String.join("|", never));
        return String.join(" ", terms);
    }
}
