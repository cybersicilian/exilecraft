package com.cybersicilian.exile.rules.character;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Dialogue tags (docs/characters.md § Dialogue tags), as Baldur's Gate 3 keys conversations off a character's race and
 * class: a handful of words a character carries from what it picked on the creation sheet, which a conversation tests
 * with a {@link TagGate} to offer a line or a reply only to some. Each tag says which picks give it ({@link Source}),
 * so one tag can gather several species or backgrounds ({@code faithful}: every zealot and the Cloistered) and a
 * conversation keys off the idea rather than a list. The table is data (Exile Core's
 * {@code exile/characters/dialogue_tags.json}).
 */
public final class DialogueTags {
    /** What on the sheet gives a tag. */
    public enum Source {
        SPECIES, GROUP, BACKGROUND, ORIGIN, BOON, FLAW;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Source byId(String id) { return valueOf(id.trim().toUpperCase(Locale.ROOT)); }
    }

    /** One tag, its name as a reply's label shows it ({@code [Mage]}), and the picks that give it: any one is enough. */
    public record Tag(String id, String name, Map<Source, Set<String>> from) {
        public Tag {
            if (id == null || !TagGate.isTag(id)) throw new IllegalArgumentException("a tag id is lower-case letters, digits and _: " + id);
            if (name == null || name.isBlank()) throw new IllegalArgumentException(id + ": a tag needs a name");
            EnumMap<Source, Set<String>> copy = new EnumMap<>(Source.class);
            if (from != null) from.forEach((k, v) -> { if (!v.isEmpty()) copy.put(k, Set.copyOf(v)); });
            if (copy.isEmpty()) throw new IllegalArgumentException(id + ": a tag needs something on the sheet that gives it");
            from = java.util.Collections.unmodifiableMap(copy);   // in Source order, so problems() reads the same each time
        }

        public Set<String> from(Source source) { return from.getOrDefault(source, Set.of()); }

        boolean givenTo(Who who) { return givenBy(who).isPresent(); }

        /**
         * The pick that gives this tag to {@code who}, looked for in sheet order (species, group, background, origin, a
         * boon, a flaw), for a sheet to draw the tag with that pick's picture; empty when it isn't given.
         */
        public Optional<Given> givenBy(Who who) {
            if (from(Source.SPECIES).contains(who.species())) return Optional.of(new Given(Source.SPECIES, who.species()));
            if (from(Source.GROUP).contains(who.group())) return Optional.of(new Given(Source.GROUP, who.group()));
            if (from(Source.BACKGROUND).contains(who.background())) return Optional.of(new Given(Source.BACKGROUND, who.background()));
            if (from(Source.ORIGIN).contains(who.origin())) return Optional.of(new Given(Source.ORIGIN, who.origin()));
            for (String b : who.boons()) if (from(Source.BOON).contains(b)) return Optional.of(new Given(Source.BOON, b));
            for (String f : who.flaws()) if (from(Source.FLAW).contains(f)) return Optional.of(new Given(Source.FLAW, f));
            return Optional.empty();
        }
    }

    /** What gave a character a tag: where on the sheet, and the pick's id there. */
    public record Given(Source source, String id) {}

    /**
     * What a character picked, as tags read it: its species, background, the background's group and its origin (ids,
     * empty when none), every boon it carries and every flaw that still bites (a flaw bought off gives its tag no more).
     */
    public record Who(String species, String background, String group, String origin, Collection<String> boons,
                      Collection<String> flaws) {
        public Who {
            species = species == null ? "" : species;
            origin = origin == null ? "" : origin;
            background = background == null ? "" : background;
            group = group == null ? "" : group;
            boons = boons == null ? List.of() : List.copyOf(boons);
            flaws = flaws == null ? List.of() : List.copyOf(flaws);
        }

        /** A character with no origin (one made before the Background page). */
        public Who(String species, String background, String group, Collection<String> boons, Collection<String> flaws) {
            this(species, background, group, "", boons, flaws);
        }
    }

    public static final DialogueTags NONE = new DialogueTags(List.of());

    private final Map<String, Tag> tags;

    public DialogueTags(List<Tag> tags) {
        Map<String, Tag> byId = new LinkedHashMap<>();
        for (Tag t : tags) if (byId.put(t.id(), t) != null) throw new IllegalArgumentException("tag " + t.id() + " twice");
        this.tags = java.util.Collections.unmodifiableMap(byId);
    }

    /** Every tag, in the table's order. */
    public Map<String, Tag> all() { return tags; }

    /** The tags a character carries, in the table's order. */
    public Set<String> of(Who who) {
        Set<String> out = new LinkedHashSet<>();
        for (Tag t : tags.values()) if (t.givenTo(who)) out.add(t.id());
        return java.util.Collections.unmodifiableSet(out);
    }

    /** The tags a character carries, in the table's order, each with the pick that gave it ({@link Tag#givenBy}). */
    public Map<String, Given> given(Who who) {
        Map<String, Given> out = new LinkedHashMap<>();
        for (Tag t : tags.values()) t.givenBy(who).ifPresent(g -> out.put(t.id(), g));
        return java.util.Collections.unmodifiableMap(out);
    }

    /**
     * What is wrong with the table against what creation offers: a pick no species, group, background, boon or flaw
     * has, and any species or background that gives no tag at all (every character carries at least its species' and
     * its background's). Empty when the table is sound.
     */
    public List<String> problems(Creation.Catalog catalog, Set<String> groups) {
        List<String> out = new ArrayList<>();
        Map<Source, Set<String>> known = new EnumMap<>(Source.class);
        known.put(Source.SPECIES, catalog.species().keySet());
        known.put(Source.GROUP, groups);
        known.put(Source.BACKGROUND, catalog.backgrounds().keySet());
        known.put(Source.ORIGIN, catalog.origins().keySet());
        known.put(Source.BOON, catalog.feats());
        known.put(Source.FLAW, catalog.flaws().keySet());
        for (Tag t : tags.values()) {
            t.from().forEach((source, ids) -> ids.stream().filter(id -> !known.get(source).contains(id)).sorted()
                    .forEach(id -> out.add(t.id() + ": no " + source.id() + " " + id)));
        }
        for (String s : catalog.species().keySet()) {
            if (tags.values().stream().noneMatch(t -> t.from(Source.SPECIES).contains(s))) out.add("species " + s + ": no tag");
        }
        for (String b : catalog.backgrounds().keySet()) {
            if (tags.values().stream().noneMatch(t -> t.from(Source.BACKGROUND).contains(b))) out.add("background " + b + ": no tag");
        }
        for (String o : catalog.origins().keySet()) {
            if (tags.values().stream().noneMatch(t -> t.from(Source.ORIGIN).contains(o))) out.add("origin " + o + ": no tag");
        }
        return out;
    }
}
