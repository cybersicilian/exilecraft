package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Feats;
import com.cybersicilian.exile.rules.Perks;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillTree;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The skills table (Skills and perks tab), from {@code data/<ns>/exile/skills/<skill>.json}: each skill's flat bonuses
 * at 99, fixed unlocks and perk constellation (a free root plus three branches of five nodes at 15, 30, 50, 70, 90;
 * a branch's first node needs the root, each later one the node before it). Node ids are {@code <skill>.<node>}.
 * A file with {@code "groups"} is a superskill's (area {@code super}): the skills that nest under it, group by group
 * ({@link #tree()}, docs/progression/superskills.md); its perks are one branch of three. A file with
 * {@code "character_level": false} is a bonus skill's (Social, Overachiever): it stands under no superskill and is left
 * out of the character level ({@link Skill#levelled}). Every other file has an {@code "importance"} of 1 (most) to 5
 * (least): how much its levels weigh on the character level ({@link Skill#importance()}). An optional
 * {@code "foundation"} names the skill it is built on, which speeds or brakes its learning ({@link Skill#foundation()}).
 * Backgrounds come from {@code data/<ns>/exile/backgrounds/*.json} and feats from {@code data/<ns>/exile/feats/*.json};
 * what each looks like is drawn by tools/skills/skill_icons.py. Players never see the constellations: they
 * decide what the level-up draft may deal ({@link SkillDraft}).
 * {@code tools/skills/gen_skills.py} writes the skills and feats files from the design tab; the backgrounds are kept
 * by hand (docs/characters.md).
 */
public final class SkillTable {
    public record Unlock(int level, String text) {}

    /**
     * One skill's table. {@code grants} are counts some perk nodes add (node id to {grant to amount}), from a node's
     * optional {@code "grants"} object: e.g. a pockets node grants {@code inventory.rows: 1}. {@code discovered} is the
     * line the Ledger shows when the skill is first trained (a niche skill's announcement), or "". {@code groups} are
     * the skills nested under a superskill; empty for any other.
     */
    public record Def(Skill skill, String trainedBy, String stations, Map<String, Double> bonuses,
                      Map<String, String> bonusText, Set<String> pending, List<Unlock> unlocks, Perks.Constellation constellation,
                      Map<String, Map<String, Integer>> grants, String discovered, List<SkillTree.Group> groups) {
        /** Keep all stats available to rules and gear. Only show figures that affect play. */
        public void forEachActiveBonus(BiConsumer<String, Double> show) {
            bonuses.forEach((stat, amount) -> {
                if (!pending.contains(stat)) show.accept(stat, amount);
            });
        }
    }

    /** Short player guide shared with the wiki. Data packs without a translation keep their own training text. */
    public static net.minecraft.network.chat.MutableComponent blurb(String id, String fallback) {
        return net.minecraft.network.chat.Component.translatableWithFallback("exile_core.skill_blurb." + id, fallback);
    }

    public static final Skills SKILLS = new Skills();
    public static final Backgrounds BACKGROUNDS = new Backgrounds();
    public static final FeatList FEATS = new FeatList();

    /** Replaced whole on each reload, so readers on other threads see one table or the next, never half of one. */
    private static volatile Map<Skill, Def> DEFS = Map.of();
    private static volatile SkillTree TREE = SkillTree.EMPTY;
    private static final Map<String, Background> BG = new LinkedHashMap<>();
    /** Each background's kit, as item stacks still in JSON (kit.StarterKits). */
    private static final Map<String, List<JsonElement>> KITS = new LinkedHashMap<>();
    private static final Map<String, Feats.Feat> FEAT_MAP = new LinkedHashMap<>();
    /** Knacks: small feats that fill early offers ({@link Feats}), kept apart so they are never boons. */
    private static final Map<String, Feats.Feat> KNACK_MAP = new LinkedHashMap<>();

    private SkillTable() {}

    public static Optional<Def> def(Skill s) { return Optional.ofNullable(DEFS.get(s)); }

    /** Which skills nest under which superskill. */
    public static SkillTree tree() { return TREE; }

    public static Optional<Perks.Constellation> constellation(Skill s) { return def(s).map(Def::constellation); }

    public static Optional<Perks.Node> node(String id) {
        int dot = id.indexOf('.');
        if (dot < 0) return Optional.empty();
        return Skill.byId(id.substring(0, dot)).flatMap(SkillTable::constellation).flatMap(c -> c.node(id));
    }

    /** What a perk node grants, e.g. {@code inventory.rows -> 1}; empty for most nodes. */
    public static Map<String, Integer> grants(String nodeId) {
        int dot = nodeId.indexOf('.');
        if (dot < 0) return Map.of();
        return Skill.byId(nodeId.substring(0, dot)).flatMap(SkillTable::def)
                .map(d -> d.grants().getOrDefault(nodeId, Map.of())).orElse(Map.of());
    }

    /** The level-99 figure for a stat such as "mining.dig_speed", or 0 when unknown. */
    public static double at99(String stat) {
        int dot = stat.indexOf('.');
        if (dot < 0) return 0;
        return Skill.byId(stat.substring(0, dot)).flatMap(SkillTable::def)
                .map(d -> d.bonuses().getOrDefault(stat, 0.0)).orElse(0.0);
    }

    /** Human-readable fallback label for a skill stat from the skill table. */
    public static String bonusText(String stat) {
        int dot = stat.indexOf('.');
        if (dot < 0) return stat;
        return Skill.byId(stat.substring(0, dot)).flatMap(SkillTable::def)
                .map(d -> d.bonusText().getOrDefault(stat, stat)).orElse(stat);
    }

    /**
     * A skill's name: its lang key {@code exile_core.skill.<id>}, falling back to the id in title case, so a data skill
     * (a niche one) reads well before it has a lang line.
     */
    public static net.minecraft.network.chat.MutableComponent name(String id) {
        String key = id.trim();
        StringBuilder title = new StringBuilder();
        for (String w : key.split("_")) {
            if (w.isEmpty()) continue;
            if (!title.isEmpty()) title.append(' ');
            title.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return net.minecraft.network.chat.Component.translatableWithFallback("exile_core.skill." + key, title.toString());
    }

    public static Map<String, Background> backgrounds() { return BG; }

    /** What a background hands over, as item stacks still in JSON. */
    public static List<JsonElement> kit(String background) { return KITS.getOrDefault(background, List.of()); }

    /** Every perk node of every skill, roots aside. */
    public static int perkCount() {
        return DEFS.values().stream().mapToInt(d -> (int) d.constellation().nodes().stream().filter(n -> !n.isRoot()).count()).sum();
    }

    /** The feats list by id, in table order. */
    public static Map<String, Feats.Feat> feats() { return FEAT_MAP; }

    /** The knacks ({@code "knack": true} in any file of {@code exile/feats}). */
    public static Map<String, Feats.Feat> knacks() { return KNACK_MAP; }

    /** A feat or a knack by id. */
    public static Optional<Feats.Feat> feat(String id) {
        Feats.Feat f = FEAT_MAP.get(id);
        return Optional.ofNullable(f != null ? f : KNACK_MAP.get(id));
    }

    /** Every feat, then every knack. */
    public static List<Feats.Feat> allFeats() {
        List<Feats.Feat> out = new ArrayList<>(FEAT_MAP.values());
        out.addAll(KNACK_MAP.values());
        return out;
    }

    public static final class Skills extends SimpleJsonResourceReloadListener {
        private Skills() { super(new Gson(), "exile/skills"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<Skill, Def> defs = new LinkedHashMap<>();
            files.forEach((file, json) -> {
                try {
                    Def d = parse(json.getAsJsonObject());
                    defs.put(d.skill(), d);
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad skill file {}: {}", file, ex.getMessage());
                }
            });
            DEFS = java.util.Collections.unmodifiableMap(defs);
            TREE = tree(defs);
            com.cybersicilian.exile_core.skills.passive.Passives.load(files);   // the data-read passives (docs/progression/passives.md)
            PerkGuide.load(files, rm);   // each perk's needs, how and whether it acts yet, for its tooltip
            // Level 999 is every levelled skill at 99: bonus skills ("character_level": false) are left out of the count.
            // Each counts by its "importance" (1 to 5): rank 1 skills weigh most (docs/progression/skill-importance.md).
            com.cybersicilian.exile.rules.CharacterLevel.skills(defs.keySet());
            for (Skill s : Skill.core()) if (!defs.containsKey(s)) ExileCore.LOGGER.error("Skill {} has no skills table entry", s.id());
            for (Skill s : defs.keySet()) s.foundation().filter(f -> !defs.containsKey(f) || !f.levelled() || f.isSuper())
                    .ifPresent(f -> ExileCore.LOGGER.error("Skill {} is founded on {}, which is no levelled skill", s.id(), f.id()));
            ExileCore.LOGGER.info("Exile Core: {} skills ({} core), {} perk nodes", defs.size(),
                    defs.keySet().stream().filter(Skill::isCore).count(), defs.values().stream().mapToInt(d -> d.constellation().nodes().size()).sum());
        }

        /** The superskills of {@code defs} by id, with an error for each skill nested nowhere or not a skill. */
        private static SkillTree tree(Map<Skill, Def> defs) {
            SkillTree tree;
            try {
                tree = SkillTree.of(defs.values().stream().filter(d -> !d.groups().isEmpty())
                        .sorted(Comparator.comparing(d -> d.skill().id()))
                        .map(d -> new SkillTree.Superskill(d.skill(), d.groups())).toList());
            } catch (IllegalArgumentException ex) {
                ExileCore.LOGGER.error("Bad superskills: {}", ex.getMessage());
                return SkillTree.EMPTY;
            }
            // Bonus skills stand apart on purpose: under a superskill they would count toward it, and so toward 999.
            for (Skill s : tree.loose(defs.keySet())) if (s.levelled()) ExileCore.LOGGER.error("Skill {} is under no superskill", s.id());
            for (SkillTree.Superskill s : tree.superskills()) {
                for (Skill n : s.skills()) if (!defs.containsKey(n)) ExileCore.LOGGER.error("Superskill {} holds {}, which has no skills table entry", s.skill(), n);
            }
            return tree;
        }

        static Def parse(JsonObject o) {
            // A file names its skill, so a new one (a niche skill) is just data: it registers here, in its area.
            Skill skill = Skill.of(o.get("skill").getAsString(), Skill.Area.byId(str(o, "area")),
                    !o.has("character_level") || o.get("character_level").getAsBoolean());
            skill.importance(o.has("importance") ? o.get("importance").getAsInt() : Skill.DEFAULT_IMPORTANCE);
            skill.foundation(o.has("foundation") ? Skill.named(o.get("foundation").getAsString()) : null);
            Map<String, Double> bonuses = new LinkedHashMap<>();
            Map<String, String> bonusText = new LinkedHashMap<>();
            Set<String> pending = new HashSet<>();
            for (JsonElement e : o.getAsJsonArray("bonuses")) {
                JsonObject b = e.getAsJsonObject();
                String stat = b.get("stat").getAsString();
                bonuses.put(stat, b.get("at99").getAsDouble());
                bonusText.put(stat, b.get("text").getAsString());
                if (b.has("pending")) pending.add(stat);
            }
            List<Unlock> unlocks = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("unlocks")) {
                JsonObject u = e.getAsJsonObject();
                unlocks.add(new Unlock(u.get("level").getAsInt(), u.get("text").getAsString()));
            }
            List<Perks.Node> nodes = new ArrayList<>();
            Map<String, Map<String, Integer>> grants = new LinkedHashMap<>();
            JsonObject root = o.getAsJsonObject("root");
            Perks.Node rootNode = Perks.Constellation.root(skill, root.get("name").getAsString(), root.get("text").getAsString());
            nodes.add(rootNode);
            for (JsonElement be : o.getAsJsonArray("branches")) {
                JsonObject b = be.getAsJsonObject();
                String branch = b.get("id").getAsString();
                String previous = rootNode.id();
                for (JsonElement ne : b.getAsJsonArray("nodes")) {
                    JsonObject n = ne.getAsJsonObject();
                    String id = skill.id() + "." + n.get("id").getAsString();
                    int level = n.get("level").getAsInt();
                    String requires = n.has("requires") ? skill.id() + "." + n.get("requires").getAsString() : previous;
                    nodes.add(new Perks.Node(id, skill, n.get("name").getAsString(), n.get("text").getAsString(), branch,
                            requires, level, level >= 90));
                    if (n.has("grants")) {
                        Map<String, Integer> g = new LinkedHashMap<>();
                        for (Map.Entry<String, JsonElement> e : n.getAsJsonObject("grants").entrySet()) {
                            g.put(e.getKey(), e.getValue().getAsInt());
                        }
                        grants.put(id, Map.copyOf(g));
                    }
                    previous = id;
                }
            }
            List<SkillTree.Group> groups = new ArrayList<>();
            if (o.has("groups")) for (JsonElement e : o.getAsJsonArray("groups")) {
                JsonObject g = e.getAsJsonObject();
                List<Skill> nested = new ArrayList<>();
                for (JsonElement n : g.getAsJsonArray("skills")) nested.add(Skill.named(n.getAsString()));
                groups.add(new SkillTree.Group(g.get("id").getAsString(), g.get("name").getAsString(), nested));
            }
            return new Def(skill, str(o, "trained_by"), str(o, "stations"), bonuses, bonusText, Set.copyOf(pending), unlocks,
                    new Perks.Constellation(skill, nodes), Map.copyOf(grants), str(o, "discovered"), List.copyOf(groups));
        }

        private static String str(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsString() : ""; }
    }

    public static final class Backgrounds extends SimpleJsonResourceReloadListener {
        private Backgrounds() { super(new Gson(), "exile/backgrounds"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            BG.clear();
            KITS.clear();
            new java.util.TreeMap<>(files).forEach((file, json) -> {
                try {
                    for (JsonElement e : json.getAsJsonObject().getAsJsonArray("backgrounds")) {
                        JsonObject b = e.getAsJsonObject();
                        List<Skill> head = new ArrayList<>();
                        for (JsonElement s : b.getAsJsonArray("head_start")) head.add(Skill.byId(s.getAsString()).orElseThrow());
                        Background bg = new Background(b.get("id").getAsString(), b.get("name").getAsString(),
                                Background.Group.byId(b.get("group").getAsString()), head, b.get("kit_text").getAsString(),
                                b.get("flaw").getAsString(), b.get("flaw_text").getAsString(),
                                b.has("boon") ? b.get("boon").getAsString() : "");
                        BG.put(bg.id(), bg);
                        if (b.has("kit")) KITS.put(bg.id(), List.copyOf(b.getAsJsonArray("kit").asList()));
                    }
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad backgrounds file {}: {}", file, ex.getMessage());
                }
            });
        }
    }

    /**
     * {@code data/<ns>/exile/feats/*.json}: {@code {"feats": [{"id", "name", "text"}]}}. A feat that carries
     * {@code "deferred"} (why it is not in play yet) is left out: {@code feats/written.json}.
     */
    public static final class FeatList extends SimpleJsonResourceReloadListener {
        private FeatList() { super(new Gson(), "exile/feats"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            FEAT_MAP.clear();
            KNACK_MAP.clear();
            files.forEach((file, json) -> {
                try {
                    for (JsonElement e : json.getAsJsonObject().getAsJsonArray("feats")) {
                        JsonObject f = e.getAsJsonObject();
                        if (f.has("deferred")) continue;   // written, its verb not in code yet: never offered (#2232)
                        String id = f.get("id").getAsString();
                        boolean knack = f.has("knack") && f.get("knack").getAsBoolean();
                        (knack ? KNACK_MAP : FEAT_MAP).put(id, new Feats.Feat(id, f.get("name").getAsString(), f.get("text").getAsString(), knack));
                    }
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad feats file {}: {}", file, ex.getMessage());
                }
            });
            ExileCore.LOGGER.info("Exile Core: {} feats, {} knacks", FEAT_MAP.size(), KNACK_MAP.size());
        }
    }
}
