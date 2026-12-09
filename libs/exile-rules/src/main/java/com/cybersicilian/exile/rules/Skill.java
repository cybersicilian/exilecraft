package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A skill, by id. The 30 core skills (docs/progression/skills-30.md, ten per area) are constants here so code can
 * name them; every other skill is data: a skill table file registers it with {@link #of} when it loads, so a niche
 * skill (docs/progression/skills-niche*.md) needs no code. Skills are hidden until first trained, so areas need not be
 * equal and an action may train several distinct skills (Ian, 2026-11-29).
 *
 * <p>Instances are interned: one per id, so {@code ==} and identity maps work. Registration order is the listing
 * order ({@link #values}): core skills first, by area, then data skills as they load.
 */
public final class Skill implements Comparable<Skill> {
    /**
     * Settle: gathering, exploring, trading, moving. Make: crafting, cooking, brewing, building, sewing. Fight:
     * weapons, spells, constructs, armour, songs. Odd: the niche skills, which sit in no area. Super: a superskill,
     * which other skills nest under ({@link SkillTree}: it groups the visible list).
     */
    public enum Area {
        SETTLE, MAKE, FIGHT, ODD, SUPER;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public List<Skill> skills() {
            List<Skill> out = new ArrayList<>();
            for (Skill s : Skill.values()) if (s.area == this) out.add(s);
            return out;
        }

        /** The area named {@code id}, or {@link #ODD} for a missing or unknown one. */
        public static Area byId(String id) {
            if (id == null) return ODD;
            for (Area a : values()) if (a.id().equalsIgnoreCase(id.trim())) return a;
            return ODD;
        }
    }

    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Map<String, Skill> BY_ID = new LinkedHashMap<>();
    private static volatile Skill[] all = new Skill[0];

    // Settle
    public static final Skill MINING = core("mining", Area.SETTLE);
    public static final Skill LOGGING = core("logging", Area.SETTLE);
    public static final Skill FARMING = core("farming", Area.SETTLE);
    public static final Skill HUSBANDRY = core("husbandry", Area.SETTLE);
    public static final Skill FORAGING = core("foraging", Area.SETTLE);
    public static final Skill HUNTING = core("hunting", Area.SETTLE);
    public static final Skill FISHING = core("fishing", Area.SETTLE);
    public static final Skill EXPLORATION = core("exploration", Area.SETTLE);
    public static final Skill TRADE = core("trade", Area.SETTLE);
    public static final Skill AGILITY = core("agility", Area.SETTLE);
    // Make
    public static final Skill SMITHING = core("smithing", Area.MAKE);
    public static final Skill GUNSMITHING = core("gunsmithing", Area.MAKE);
    public static final Skill ENGINEERING = core("engineering", Area.MAKE);
    public static final Skill ARCANA = core("arcana", Area.MAKE);
    public static final Skill ENCHANTING = core("enchanting", Area.MAKE);
    public static final Skill ALCHEMY = core("alchemy", Area.MAKE);
    public static final Skill COOKING = core("cooking", Area.MAKE);
    public static final Skill CONSTRUCTION = core("construction", Area.MAKE);
    public static final Skill TAILORING = core("tailoring", Area.MAKE);
    public static final Skill GEMCUTTING = core("gemcutting", Area.MAKE);
    // Fight
    public static final Skill WARRIOR = core("warrior", Area.FIGHT);
    public static final Skill SENTINEL = core("sentinel", Area.FIGHT);
    public static final Skill ARCHERY = core("archery", Area.FIGHT);
    public static final Skill GUNNERY = core("gunnery", Area.FIGHT);
    public static final Skill CHANNELING = core("channeling", Area.FIGHT);
    public static final Skill WARDING = core("warding", Area.FIGHT);
    public static final Skill SUMMONING = core("summoning", Area.FIGHT);
    public static final Skill PERFORMANCE = core("performance", Area.FIGHT);
    public static final Skill THROWING = core("throwing", Area.FIGHT);
    public static final Skill SIEGECRAFT = core("siegecraft", Area.FIGHT);

    /** The number of core skills, the constants above. */
    public static final int CORE_COUNT = 30;

    /**
     * Retired ids and the skill each became (#548): Blades, Blunt and Polearms merged into Warrior, Defense became
     * Sentinel. Saves migrate through {@link #migrated}.
     */
    private static final Map<String, Skill> RETIRED = Map.of(
            "blades", WARRIOR, "blunt", WARRIOR, "polearms", WARRIOR, "defense", SENTINEL);

    private final String id;
    /** A data skill's area follows its skill table, the latest {@link #of}; a core skill's never changes. */
    private volatile Area area;
    /** Whether this skill feeds the character level; false for a bonus skill such as Social or Overachiever. */
    private volatile boolean levelled = true;
    /** 1 (most) to 5 (least): how much its levels weigh on the character level ({@link #importance()}). */
    private volatile int importance = DEFAULT_IMPORTANCE;
    /** The skill this one is built on ({@link #foundation()}), or null. */
    private volatile Skill foundation;
    private final int order;
    private final boolean core;

    private Skill(String id, Area area, int order, boolean core) {
        this.id = id;
        this.area = area;
        this.order = order;
        this.core = core;
    }

    private static Skill core(String id, Area area) { return register(id, area, true); }

    private static synchronized Skill register(String id, Area area, boolean core) {
        Skill s = BY_ID.get(id);
        if (s != null) return s;
        s = new Skill(id, area, BY_ID.size(), core);
        BY_ID.put(id, s);
        all = BY_ID.values().toArray(new Skill[0]);
        return s;
    }

    /**
     * The skill {@code id} in {@code area}, as its skill table file (or the server, to a client) defines it: registers
     * a new id, and moves a data skill to {@code area}. A core skill keeps its own area. Ids are lower snake case.
     *
     * @throws IllegalArgumentException for an id that is not lower snake case, or a retired one
     */
    public static Skill of(String id, Area area) {
        Skill s = register(checked(id), area == null ? Area.ODD : area, false);
        if (!s.core && area != null) s.area = area;
        return s;
    }

    /**
     * {@link #of}, also saying whether the skill feeds the character level. A bonus skill ({@code levelled} false: Social,
     * Overachiever) is left out of what level 999 takes and gives no character XP, so 999 is reached without it
     * (Ian, 2026-12-03). A core skill always feeds it.
     */
    public static Skill of(String id, Area area, boolean levelled) {
        Skill s = of(id, area);
        if (!s.core) s.levelled = levelled;
        return s;
    }

    /**
     * The skill {@code id} as another table names it (an XP source, a recipe rule): the registered one, else a new data
     * skill in {@link Area#ODD} until its skill table file loads, so tables need not load in any order.
     *
     * @throws IllegalArgumentException for an id that is not lower snake case, or a retired one
     */
    public static Skill named(String id) { return register(checked(id), Area.ODD, false); }

    private static String checked(String id) {
        String key = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        if (!ID.matcher(key).matches()) throw new IllegalArgumentException("bad skill id: " + id);
        if (RETIRED.containsKey(key)) {
            throw new IllegalArgumentException("retired skill id: " + key + " (now " + RETIRED.get(key).id + ")");
        }
        return key;
    }

    /** The registered skill {@code id}, or empty. Retired ids are not skills; see {@link #migrated}. */
    public static Optional<Skill> byId(String id) {
        if (id == null) return Optional.empty();
        String key = id.trim().toLowerCase(Locale.ROOT);
        synchronized (Skill.class) {
            return Optional.ofNullable(BY_ID.get(key));
        }
    }

    /** The registered skill {@code id}; for data files, whose errors should name the bad id. */
    public static Skill require(String id) {
        return byId(id).orElseThrow(() -> new IllegalArgumentException(retired(id)
                ? "retired skill " + id + " (now " + migrated(id).orElseThrow().id + ")" : "unknown skill " + id));
    }

    /** {@link #byId}, or the skill a retired id became (blades to warrior, defense to sentinel). For saves. */
    public static Optional<Skill> migrated(String id) {
        if (id == null) return Optional.empty();
        Skill to = RETIRED.get(id.trim().toLowerCase(Locale.ROOT));
        return to != null ? Optional.of(to) : byId(id);
    }

    /** Whether {@code id} names a skill that no longer exists under that name. */
    public static boolean retired(String id) {
        return id != null && RETIRED.containsKey(id.trim().toLowerCase(Locale.ROOT));
    }

    /** Every registered skill, core first, then data skills in load order. A fresh array each call. */
    public static Skill[] values() { return all.clone(); }

    /** The core skills, in order. */
    public static List<Skill> core() {
        List<Skill> out = new ArrayList<>(CORE_COUNT);
        for (Skill s : all) if (s.core) out.add(s);
        return Collections.unmodifiableList(out);
    }

    public Area area() { return area; }

    public String id() { return id; }

    /** The id upper-cased, as the enum this replaced named its constants. */
    public String name() { return id.toUpperCase(Locale.ROOT); }

    /** Whether this is one of the 30 constants rather than a data skill. */
    public boolean isCore() { return core; }

    /** The Fight skills (weapons, spells, constructs, armour, songs): the ones monster level gaps scale. */
    public boolean isCombat() { return area == Area.FIGHT; }

    /** Whether this skill counts toward the character level (and what level 999 takes); see {@link #of(String, Area, boolean)}. */
    public boolean levelled() { return levelled; }

    /** The most important rank, the one that weighs most on the character level. */
    public static final int MOST_IMPORTANT = 1;
    /** The least important rank. */
    public static final int LEAST_IMPORTANT = 5;
    /** The rank of a skill whose table names none: the middle, which weighs what every skill once did. */
    public static final int DEFAULT_IMPORTANCE = 3;

    /** How much this skill matters to the character's progression, 1 (most) to 5 (least); see {@link CharacterLevel#weight}. */
    public int importance() { return importance; }

    /**
     * Sets the rank from the skill's table (docs/progression/skill-importance.md; Ian, 2026-12-03: "not every skill should
     * weight equally"). Core skills take theirs from the table too.
     *
     * @throws IllegalArgumentException for a rank outside 1..5
     */
    public Skill importance(int rank) {
        if (rank < MOST_IMPORTANT || rank > LEAST_IMPORTANT) {
            throw new IllegalArgumentException("skill " + id + ": importance " + rank + " is not 1 to 5");
        }
        importance = rank;
        return this;
    }

    /** The skill this one is built on, which speeds or brakes its learning ({@link Foundation}); empty for most. */
    public Optional<Skill> foundation() { return Optional.ofNullable(foundation); }

    /**
     * Sets the foundation from the skill's table; {@code null} clears it.
     *
     * @throws IllegalArgumentException for a skill named as its own foundation
     */
    public Skill foundation(Skill on) {
        if (on == this) throw new IllegalArgumentException("skill " + id + " can't be its own foundation");
        foundation = on;
        return this;
    }

    /** Whether other skills nest under this one (a superskill): nothing trains it but their XP. */
    public boolean isSuper() { return area == Area.SUPER; }

    @Override
    public int compareTo(Skill o) { return Integer.compare(order, o.order); }

    @Override
    public String toString() { return id; }
}
