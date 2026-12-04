package com.cybersicilian.exile.rules.bestiary;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.judge.Json;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * One page of the Herbarium or the Lapidary: a plant, or a mineral, gem, ore or rock. Generated from
 * {@code tools/bestiary/flora.csv} and {@code minerals.csv} ({@code gen_cabinet.py}); its words are translation keys by
 * id. A page fills in stages as the player studies it (picked up from the wild, or sketched), with the Bestiary's own
 * fields, so the book's bars and frames are the same ones.
 *
 * @param id       {@code exile_herbarium:<taxon>} or {@code exile_lapidary:<mineral>}
 * @param latin    the scientific name of a plant, the formula of a mineral
 * @param lineage  the ranks over it, from the kingdom down to its own name
 * @param hardness the Mohs hardness of a mineral; 0 for a plant
 * @param items    every item and block of it, the first its usual one
 * @param gem      the Apotheosis gem it is cut to, or empty
 */
public record Specimen(String id, Kind kind, String latin, int act, List<String> lineage, double hardness, List<String> items, String gem) {
    /** The two books. */
    public enum Book {
        HERBARIUM, LAPIDARY;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** What a page is of; the book's filters are these. */
    public enum Kind {
        TREE(Book.HERBARIUM), SHRUB(Book.HERBARIUM), FLOWER(Book.HERBARIUM), CROP(Book.HERBARIUM), WILD(Book.HERBARIUM),
        FUNGUS(Book.HERBARIUM), WATER(Book.HERBARIUM), GEM(Book.LAPIDARY), ORE(Book.LAPIDARY), MINERAL(Book.LAPIDARY), ROCK(Book.LAPIDARY);

        private final Book book;

        Kind(Book book) { this.book = book; }

        public Book book() { return book; }

        public String id() { return name().toLowerCase(Locale.ROOT); }

        /**
         * Whether its scientific name shows in the world (Jade's look-at panel, the item's tooltip) only once the
         * reader's page shows it: grass, ferns, vines, moss and shrubs grow everywhere and go unlabelled until studied
         * (Ian, 2026-12-04). Every other kind wears its name from the start.
         */
        public boolean namedByStudy() { return this == SHRUB || this == WILD; }

        static Kind byId(String id) {
            for (Kind k : values()) if (k.id().equals(id)) return k;
            throw new IllegalArgumentException("specimen: unknown kind '" + id + "'");
        }
    }

    /** Studies of which each stage needs, and what it shows. */
    private static final int[] AT = {1, 2, 4, 7, 10};
    private static final List<Set<Field>> REVEALS = List.of(Set.of(Field.NAME, Field.SKETCH), Set.of(Field.HABITAT, Field.TAXON, Field.SIZE),
            Set.of(Field.DROPS, Field.POSES), Set.of(Field.BEHAVIOUR), Set.of(Field.LORE));
    /** The hardest a mineral is (diamond). */
    public static final double HARDEST = 10;

    public Specimen {
        lineage = List.copyOf(lineage);
        items = List.copyOf(items);
    }

    public Book book() { return kind.book(); }

    /** Whether a page of this has the field at all: only a mineral has a hardness to draw. */
    public boolean has(Field f) { return f != Field.SIZE || hardness > 0; }

    /** The page's unlocks for this reader ({@link BestiaryEntry#stageReached}'s rule: study speed, or one study fills it). */
    public StudyTrack track(int studies, double fillSpeed, boolean oneStudy) {
        List<StudyTrack.Unlock> out = new ArrayList<>();
        for (int i = 0; i < AT.length; i++) {
            EnumSet<Field> shows = EnumSet.noneOf(Field.class);
            for (Field f : REVEALS.get(i)) if (has(f)) shows.add(f);
            out.add(new StudyTrack.Unlock(oneStudy ? 1 : Math.max(1, (int) Math.ceil(AT[i] / (1.0 + Math.max(0, fillSpeed)) - 1e-9)), shows));
        }
        return new StudyTrack(studies, out);
    }

    /** What a track has shown so far. */
    public static Set<Field> shown(StudyTrack track) {
        EnumSet<Field> out = EnumSet.noneOf(Field.class);
        track.unlocks().stream().limit(track.reached()).forEach(u -> out.addAll(u.reveals()));
        return out;
    }

    /**
     * The scientific names a reader has not yet learned of the kinds that are {@linkplain Kind#namedByStudy named by
     * study}: those whose page has not reached its {@link Field#TAXON} stage on the reader's {@code track}.
     */
    public static Set<String> unlearned(Collection<Specimen> all, Function<Specimen, StudyTrack> track) {
        Set<String> out = new TreeSet<>();
        for (Specimen s : all) {
            if (s.kind.namedByStudy() && !shown(track.apply(s)).contains(Field.TAXON)) out.add(s.latin);
        }
        return out;
    }

    /**
     * Reads a book file: {@code {"specimens": [{id, kind, latin, act, lineage, hardness, items, gem}, ...]}}.
     *
     * @throws IllegalArgumentException when the text is not JSON, or a specimen is not sound
     */
    public static List<Specimen> parse(String json) {
        if (!(Json.parse(json) instanceof Map<?, ?> m) || !(m.get("specimens") instanceof List<?> list)) {
            throw new IllegalArgumentException("specimen file: no 'specimens' list");
        }
        List<Specimen> out = new ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> s)) throw new IllegalArgumentException("specimen: not an object");
            Specimen made = new Specimen(str(s, "id"), Kind.byId(str(s, "kind")), str(s, "latin"), (int) num(s, "act"), strings(s, "lineage"),
                    num(s, "hardness"), strings(s, "items"), str(s, "gem"));
            List<String> wrong = made.problems();
            if (!wrong.isEmpty()) throw new IllegalArgumentException("specimen " + made.id + ": " + String.join("; ", wrong));
            out.add(made);
        }
        return out;
    }

    /** Everything wrong with it, in words; empty when it is sound. */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        if (!id.startsWith("exile_" + book().id() + ":") || id.endsWith(":")) out.add("id '" + id + "' is not in the " + book().id());
        if (latin.isEmpty()) out.add("no scientific name or formula");
        if (lineage.isEmpty()) out.add("no lineage");
        if (items.isEmpty() && gem.isEmpty()) out.add("no item and no gem");
        if (act < 0 || act > BestiaryEntry.MAX_ACT) out.add("act " + act + " is outside 0 to " + BestiaryEntry.MAX_ACT);
        if (book() == Book.LAPIDARY ? hardness < 1 || hardness > HARDEST : hardness != 0) out.add("hardness " + hardness);
        return out;
    }

    private static String str(Map<?, ?> m, String key) { return m.get(key) instanceof String s ? s : ""; }

    private static double num(Map<?, ?> m, String key) { return m.get(key) instanceof Double d ? d : 0; }

    private static List<String> strings(Map<?, ?> m, String key) {
        return m.get(key) instanceof Collection<?> list ? list.stream().map(String::valueOf).toList() : List.of();
    }
}
