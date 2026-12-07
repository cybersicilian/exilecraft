package com.cybersicilian.exile.rules.bestiary;

import com.cybersicilian.exile.rules.judge.Json;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * One page of the Artificer's Bestiary (design bible: "Combat skills, the bestiary and the map"). Every mob and boss
 * has one JSON file, {@code data/<namespace>/exile/bestiary/<entity path>.json}, in this format; the page fills in
 * stages as the player studies the creature (a kill or a sketch is one study). Exile Core owns the book and reads
 * these files; other mods only ship them. Format reference: {@code docs/bestiary.md}.
 *
 * @param entity      the entity type id, {@code namespace:path}
 * @param kind        {@link Kind}
 * @param act         the act the creature belongs to (0 to 12)
 * @param level       its usual Exile level (1 to 999, #1835); monsters that spawn with a level tag show that instead
 * @param habitat     dimension, biome or structure ids where it is found
 * @param drops       the loot table the drops page lists, or empty when it drops nothing
 * @param weaknesses  damage kinds it takes more from
 * @param resistances damage kinds it takes less from
 * @param prey        entity ids, or {@code #} entity tags, it hunts by a will the game can't read off its goals
 * @param flees       the same, for what it runs from
 * @param lore        translation key of the lore line, or empty
 * @param behaviour   translation key of the behaviour note, or empty
 * @param stages      what each study count reveals, in rising order
 */
public record BestiaryEntry(String entity, Kind kind, int act, int level, List<String> habitat, String drops,
                            List<String> weaknesses, List<String> resistances, List<String> prey, List<String> flees,
                            String lore, String behaviour, List<Stage> stages) {
    /** What a creature is to the book: it picks the default stages and how the page is drawn. A critter fits a jar, a cage or a bucket. */
    public enum Kind {
        MONSTER, BOSS, CREATURE, CRITTER, TOWNSFOLK;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /**
     * A thing a stage can reveal, in the bible's order: name and sketch, habitat, scientific name, size and level, drops
     * the sketches from every side and the body's shared traits, weaknesses, habits and who hunts whom, lore. The
     * scientific name comes from the {@link Systema}; the size, the sketches, the traits and most of the {@link Ecology}
     * from the creature itself, not the page.
     */
    public enum Field {
        NAME, SKETCH, HABITAT, TAXON, SIZE, LEVEL, HEALTH, POSES, TRAITS, DROPS, WEAKNESSES, RESISTANCES, BEHAVIOUR, ECOLOGY, LORE;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        static Field byId(String id) {
            for (Field f : values()) if (f.id().equals(id)) return f;
            return null;
        }
    }

    /** A stage: reached at {@code at} studies, it reveals {@code reveals}. */
    public record Stage(int at, Set<Field> reveals) {}

    public static final int MAX_ACT = 12;
    public static final int MAX_LEVEL = com.cybersicilian.exile.rules.Scaling.MAX_LEVEL;
    /** The highest reveal: a study count at or past the last stage shows the whole page. */
    private static final List<List<Field>> DEFAULT_REVEALS = List.of(
            List.of(Field.NAME, Field.SKETCH), List.of(Field.HABITAT, Field.TAXON, Field.SIZE, Field.LEVEL, Field.HEALTH),
            List.of(Field.DROPS, Field.POSES, Field.TRAITS),
            List.of(Field.WEAKNESSES, Field.RESISTANCES, Field.BEHAVIOUR, Field.ECOLOGY), List.of(Field.LORE));
    private static final Map<Kind, int[]> DEFAULT_AT = Map.of(
            Kind.MONSTER, new int[] {1, 5, 10, 20, 30},
            Kind.BOSS, new int[] {1, 2, 3, 5, 8},
            Kind.CREATURE, new int[] {1, 3, 5, 10, 15},
            Kind.CRITTER, new int[] {1, 3, 5, 10, 15},
            Kind.TOWNSFOLK, new int[] {1, 2, 3, 4, 5});

    public BestiaryEntry {
        habitat = List.copyOf(habitat);
        weaknesses = List.copyOf(weaknesses);
        resistances = List.copyOf(resistances);
        prey = List.copyOf(prey);
        flees = List.copyOf(flees);
        stages = List.copyOf(stages);
    }

    /** The stages a kind gets when its file names none. */
    public static List<Stage> defaultStages(Kind kind) {
        int[] at = DEFAULT_AT.get(kind);
        List<Stage> out = new ArrayList<>();
        for (int i = 0; i < at.length; i++) out.add(new Stage(at[i], EnumSet.copyOf(DEFAULT_REVEALS.get(i))));
        return out;
    }

    /**
     * Reads one entry file.
     *
     * @throws IllegalArgumentException when the text is not JSON or a field has the wrong shape
     */
    public static BestiaryEntry parse(String json) {
        Object root = Json.parse(json);
        if (!(root instanceof Map<?, ?> m)) throw new IllegalArgumentException("bestiary entry: not an object");
        String entity = str(m, "entity", "");
        Kind kind = kindOf(str(m, "kind", "monster"));
        int act = (int) num(m, "act", 0);
        int level = (int) num(m, "level", Math.max(1, Math.min(MAX_LEVEL, act * 100)));
        BestiaryEntry e = new BestiaryEntry(entity, kind, act, level, strings(m, "habitat"), str(m, "drops", ""),
                strings(m, "weaknesses"), strings(m, "resistances"), strings(m, "prey"), strings(m, "flees"),
                str(m, "lore", ""), str(m, "behaviour", ""),
                m.containsKey("stages") ? withDerived(stages(m.get("stages"))) : List.of());
        return m.containsKey("stages") ? e : e.withDefaultStages();
    }

    /** The entry with its kind's default stages, trimmed to the fields it carries (a stage left empty is dropped). */
    public BestiaryEntry withDefaultStages() {
        List<Stage> trimmed = new ArrayList<>();
        for (Stage s : defaultStages(kind)) {
            EnumSet<Field> reveals = EnumSet.noneOf(Field.class);
            for (Field f : s.reveals()) if (has(f)) reveals.add(f);
            if (!reveals.isEmpty()) trimmed.add(new Stage(s.at(), reveals));
        }
        return new BestiaryEntry(entity, kind, act, level, habitat, drops, weaknesses, resistances, prey, flees, lore, behaviour,
                trimmed);
    }

    /** Everything wrong with the entry, in words; empty when it is sound. */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        if (entity.indexOf(':') <= 0 || entity.endsWith(":")) out.add("entity must be namespace:path, not '" + entity + "'");
        if (act < 0 || act > MAX_ACT) out.add("act " + act + " is outside 0 to " + MAX_ACT);
        if (level < 1 || level > MAX_LEVEL) out.add("level " + level + " is outside 1 to " + MAX_LEVEL);
        if (habitat.isEmpty()) out.add("no habitat");
        if (stages.isEmpty()) out.add("no stages");
        int last = 0;
        EnumSet<Field> seen = EnumSet.noneOf(Field.class);
        for (Stage s : stages) {
            if (s.at() <= last) out.add("stage at " + s.at() + " does not come after " + last);
            last = s.at();
            for (Field f : s.reveals()) {
                if (!seen.add(f)) out.add(f.id() + " is revealed twice");
                if (!has(f)) out.add(f.id() + " is revealed but the entry has none");
            }
        }
        for (Field f : Field.values()) if (has(f) && !seen.contains(f) && f != Field.SKETCH) out.add(f.id() + " is never revealed");
        return out;
    }

    /**
     * Whether the entry carries data for a field (name, sketches, size, level, health, traits and ecology come from the
     * entity, the scientific name from the Systema, so the page always has them).
     */
    public boolean has(Field f) {
        return switch (f) {
            case NAME, SKETCH, TAXON, SIZE, LEVEL, HEALTH, POSES, TRAITS, ECOLOGY -> true;
            case HABITAT -> !habitat.isEmpty();
            case DROPS -> !drops.isEmpty();
            case WEAKNESSES -> !weaknesses.isEmpty();
            case RESISTANCES -> !resistances.isEmpty();
            case BEHAVIOUR -> !behaviour.isEmpty();
            case LORE -> !lore.isEmpty();
        };
    }

    /**
     * The fields a page shows after {@code studies} studies (kills plus sketches). {@code fillSpeed} is the
     * Exploration flat bonus {@code exploration.bestiary} (0.5 for +50%): each study counts for (1 + fillSpeed).
     * {@code oneStudy} is the Exploration 99 unlock: one study fills the whole page.
     */
    public Set<Field> revealed(int studies, double fillSpeed, boolean oneStudy) {
        EnumSet<Field> out = EnumSet.noneOf(Field.class);
        if (studies <= 0) return out;
        int reached = stageReached(studies, fillSpeed, oneStudy);
        for (int i = 0; i < reached; i++) out.addAll(stages.get(i).reveals());
        return out;
    }

    /** How many stages {@code studies} studies reach (0 to {@code stages.size()}). */
    public int stageReached(int studies, double fillSpeed, boolean oneStudy) {
        if (studies <= 0) return 0;
        if (oneStudy) return stages.size();
        double effective = studies * (1.0 + Math.max(0, fillSpeed));
        int reached = 0;
        for (Stage s : stages) {
            if (effective + 1e-9 < s.at()) break;
            reached++;
        }
        return reached;
    }

    /** The firsts key for reaching a stage (Exploration pays five times the first time): "bestiary:<entity>:<n>". */
    public static String firstKey(String entity, int stage) {
        return "bestiary:" + entity + ":" + stage;
    }

    // --- parsing helpers ---

    private static Kind kindOf(String id) {
        for (Kind k : Kind.values()) if (k.id().equals(id)) return k;
        throw new IllegalArgumentException("bestiary entry: unknown kind '" + id + "'");
    }

    /**
     * Stages written before a page drew the scientific name, the size, the further sketches, the traits and the ecology
     * don't list them: the name and size then ride with the stage that reveals the habitat, the sketches and traits with
     * the one that reveals the drops and the ecology with the habits (each else with the one before it, at last the
     * first), so every page shows them.
     */
    private static List<Stage> withDerived(List<Stage> stages) {
        if (stages.isEmpty()) return stages;
        int habitat = Math.max(0, stageOf(stages, Field.HABITAT)), drops = stageOf(stages, Field.DROPS), habits = stageOf(stages, Field.BEHAVIOUR);
        if (drops < 0) drops = habitat;
        List<Stage> out = with(with(stages, Field.TAXON, habitat), Field.SIZE, habitat);
        return with(with(with(out, Field.POSES, drops), Field.TRAITS, drops), Field.ECOLOGY, habits < 0 ? drops : habits);
    }

    private static int stageOf(List<Stage> stages, Field f) {
        for (int i = 0; i < stages.size(); i++) if (stages.get(i).reveals().contains(f)) return i;
        return -1;
    }

    /** The stages with {@code f} added to stage {@code at}, unless one already reveals it. */
    private static List<Stage> with(List<Stage> stages, Field f, int at) {
        if (stageOf(stages, f) >= 0) return stages;
        List<Stage> out = new ArrayList<>(stages);
        EnumSet<Field> reveals = EnumSet.of(f);
        reveals.addAll(stages.get(at).reveals());
        out.set(at, new Stage(stages.get(at).at(), reveals));
        return out;
    }

    private static List<Stage> stages(Object v) {
        if (!(v instanceof List<?> list)) throw new IllegalArgumentException("bestiary entry: stages must be a list");
        List<Stage> out = new ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> m)) throw new IllegalArgumentException("bestiary entry: a stage must be an object");
            EnumSet<Field> reveals = EnumSet.noneOf(Field.class);
            for (String id : strings(m, "reveals")) {
                Field f = Field.byId(id);
                if (f == null) throw new IllegalArgumentException("bestiary entry: unknown reveal '" + id + "'");
                reveals.add(f);
            }
            out.add(new Stage((int) num(m, "at", 0), reveals));
        }
        return out;
    }

    private static String str(Map<?, ?> m, String key, String fallback) {
        Object v = m.get(key);
        if (v == null) return fallback;
        if (!(v instanceof String s)) throw new IllegalArgumentException("bestiary entry: " + key + " must be a string");
        return s;
    }

    private static double num(Map<?, ?> m, String key, double fallback) {
        Object v = m.get(key);
        if (v == null) return fallback;
        if (!(v instanceof Double d)) throw new IllegalArgumentException("bestiary entry: " + key + " must be a number");
        return d;
    }

    private static List<String> strings(Map<?, ?> m, String key) {
        Object v = m.get(key);
        if (v == null) return Collections.emptyList();
        if (v instanceof String s) return List.of(s);
        if (!(v instanceof List<?> list)) throw new IllegalArgumentException("bestiary entry: " + key + " must be a list");
        List<String> out = new ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof String s)) throw new IllegalArgumentException("bestiary entry: " + key + " holds a non-string");
            out.add(s);
        }
        return out;
    }
}
