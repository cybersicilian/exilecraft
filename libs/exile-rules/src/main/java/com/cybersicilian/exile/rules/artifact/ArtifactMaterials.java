package com.cybersicilian.exile.rules.artifact;

import static com.cybersicilian.exile.rules.artifact.ArtifactForm.Family.ACCESSORY;
import static com.cybersicilian.exile.rules.artifact.ArtifactForm.Family.ARMOUR;
import static com.cybersicilian.exile.rules.artifact.ArtifactForm.Family.ARMS;
import static com.cybersicilian.exile.rules.artifact.ArtifactForm.Family.REGALIA;
import static com.cybersicilian.exile.rules.artifact.Part.BINDING;
import static com.cybersicilian.exile.rules.artifact.Part.CLOTH;
import static com.cybersicilian.exile.rules.artifact.Part.FRAME;
import static com.cybersicilian.exile.rules.artifact.Part.GEM;
import static com.cybersicilian.exile.rules.artifact.Part.HANDLE;
import static com.cybersicilian.exile.rules.artifact.Part.HEAD;
import static com.cybersicilian.exile.rules.artifact.Part.PLATE;
import static com.cybersicilian.exile.rules.artifact.Part.SETTING;

import com.cybersicilian.exile.rules.artifact.ArtifactForm.Family;
import com.cybersicilian.exile.rules.judge.Json;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The material table artifacts are built from (docs/progression/material-roles.md, #1425, #3288). Each row's role is a
 * verb the finished item itself performs: the material's gear role where its signature is a gear verb, else its
 * ingredient role (gold gilds and takes inscription; copper carries power, so it grounds lightning).
 *
 * <p>The canonical table lives in pack data ({@code data/exile_legends/legends/artifacts/materials.json}); at runtime
 * {@code ArtifactMaterialReload} loads all datapack files under {@code legends/artifacts} and installs the merged table
 * via {@link #install(List)}. Before that (Tinkers registers one modifier per trait at mod construction, long before
 * datapacks load), {@link #all()} reads the same file from the classpath, where the exile_legends jar carries it. In
 * pure-Java tests and build-time tools ({@code ArtSpriteTest}) it reads the checked-in file beside the working
 * directory. {@link #STARTER} is the last resort when none of these is available.
 */
public final class ArtifactMaterials {
    private ArtifactMaterials() {}

    /** The pack table as a classpath resource (inside the exile_legends jar at runtime). */
    static final String PACK_RESOURCE = "data/exile_legends/legends/artifacts/materials.json";

    /** Checked-in pack data relative paths (from repo root, or from {@code libs/exile-rules}). */
    private static final List<Path> PACK_DATA_PATHS = List.of(
            Path.of("mods/exile-legends/src/main/resources/data/exile_legends/legends/artifacts/materials.json"),
            Path.of("../../mods/exile-legends/src/main/resources/data/exile_legends/legends/artifacts/materials.json"));

    /**
     * Bootstrap fallback table covering every part at Act 0 (except optional gem) through Act 5, used only when no
     * datapack table has been installed and the checked-in pack data file is not beside the working directory.
     */
    public static final List<ArtifactMaterial> STARTER = List.of(
            m("oak", "Oak", 0, "a handle whose density sets its grip", "dense_grip",
                    Map.of(ARMS, "a handle whose density sets its grip",
                            REGALIA, "a body so dense its sound carries twice as far"), HANDLE, FRAME),
            m("flint", "Flint", 0, "the first edge, knapped by hand", "knapped_edge",
                    Map.of(ARMS, "the first edge, knapped by hand"), HEAD),
            m("stone", "Stone", 0, "the blunt head that breaks what it strikes", "blunt_head",
                    Map.of(ARMS, "the blunt head that breaks what it strikes",
                            ARMOUR, "a weight no blow can rock",
                            REGALIA, "a weight no hand can tip from where it stands"), HEAD, PLATE),
            m("leather", "Leather", 0, "light armour that never slows its wearer", "never_slows",
                    Map.of(ARMOUR, "light armour that never slows its wearer",
                            ACCESSORY, "a strap so light it never slows its wearer"), CLOTH, BINDING),
            m("cordage", "Cord", 0, "the binding that holds what it ties", "binding",
                    Map.of(ARMS, "the binding that holds what it ties",
                            ARMOUR, "straps that hold however it is struck"), BINDING),
            m("copper", "Copper", 0, "carrying power, so lightning that strikes its bearer goes to ground",
                    "grounded", every("carrying power, so lightning that strikes its bearer goes to ground",
                            REGALIA, "carrying power, so lightning that strikes near it goes to ground"),
                    SETTING, PLATE),
            m("bellbronze", "Bellbronze", 1, "a ring that strikes the enemies nearby", "tolling",
                    Map.of(ARMS, "a ring on every blow that strikes the enemies nearby",
                            ACCESSORY, "a ring, when its wearer is struck, that strikes the enemies nearby",
                            REGALIA, "a toll, when it is struck, that staggers the enemies nearby"), HEAD, SETTING),
            m("starglass", "Starglass", 1, "a focus shard, cut whole, that its bearer's spells are cast through",
                    "spell_focus", every("a focus shard, cut whole, that its bearer's spells are cast through"), GEM),
            m("lead", "Lead", 2, "mass that seals and weighs", "heavy",
                    Map.of(ARMS, "mass that weighs on every blow",
                            ARMOUR, "mass that will not be knocked back",
                            REGALIA, "mass that seals whatever it is set over"), HEAD, PLATE),
            m("silver", "Silver", 2, "bane of the undead", "bane_undead",
                    Map.of(ARMS, "bane of the undead, striking them harder",
                            ARMOUR, "bane of the undead, whose blows land light on it",
                            ACCESSORY, "bane of the undead, who shy from its wearer",
                            REGALIA, "bane of the undead, so none rises where it is kept"), HEAD, SETTING, PLATE),
            m("gold", "Gold", 2, "gilding that holds an inscription, so enchantments take to it", "gilded",
                    every("gilding that holds an inscription, so enchantments take to it",
                            REGALIA, "gilding that holds an inscription, so its house's oath stays written on it"),
                    SETTING, PLATE),
            m("rose_gold", "Rose Gold", 2, "luck on what falls", "luck",
                    Map.of(ACCESSORY, "luck on what falls",
                            REGALIA, "luck on what falls to its keeper's house"), SETTING),
            m("amethyst", "Amethyst", 2, "tuning", "tuned", every("tuning"), GEM),
            m("bronze", "Bronze", 3, "never corroding, wet or dry", "weatherproof",
                    every("never corroding, wet or dry"), HEAD, PLATE, SETTING),
            m("steel", "Steel", 4, "the quench, the temper and the fold", "tempered",
                    Map.of(ARMS, "the quench, the temper and the fold, so its edge holds",
                            ARMOUR, "the quench and the temper, so its plate keeps its shape"), HEAD, PLATE),
            m("scorchsteel", "Scorchsteel", 4, "striking harder at what burns", "scorching",
                    Map.of(ARMS, "striking harder at what burns"), HEAD),
            m("obsidian", "Obsidian", 4, "plates no blast breaks", "blastproof",
                    Map.of(ARMOUR, "plates no blast breaks", REGALIA, "a body no blast breaks"), PLATE),
            m("knightmetal", "Knightmetal", 5, "striking harder at the armoured", "valiant",
                    Map.of(ARMS, "striking harder at the armoured",
                            ARMOUR, "turning the blows of the armoured"), HEAD, PLATE),
            m("cobalt", "Cobalt", 5, "light, fast heads", "swift_head", Map.of(ARMS, "light, fast heads"), HEAD),
            m("manyullyn", "Manyullyn", 5, "each blow in a fight harder than the last", "insatiable",
                    Map.of(ARMS, "each blow in a fight harder than the last"), HEAD));

    private static volatile List<ArtifactMaterial> installed;
    private static volatile List<ArtifactMaterial> defaultLoaded;

    /**
     * The active artifact material table: the runtime datapack table installed via {@link #install(List)}, else the
     * pack's {@code legends/artifacts/materials.json} (checked-in file, then classpath), else {@link #STARTER}.
     */
    public static List<ArtifactMaterial> all() {
        List<ArtifactMaterial> live = installed;
        if (live != null && !live.isEmpty()) return live;
        List<ArtifactMaterial> cached = defaultLoaded;
        if (cached != null) return cached;
        List<ArtifactMaterial> loaded = loadPackDefault();
        defaultLoaded = loaded;
        return loaded;
    }

    /** Installs the active table loaded from datapacks (called by {@code ArtifactMaterialReload}). */
    public static void install(List<ArtifactMaterial> table) {
        if (table == null || table.isEmpty()) {
            installed = null;
            return;
        }
        installed = List.copyOf(table);
    }

    /** Clears any runtime-installed table (for tests). */
    public static void reset() {
        installed = null;
        defaultLoaded = null;
    }

    /** The trait ids carried by every material in {@code table}, one each (rule 11). */
    public static Set<String> traits(List<ArtifactMaterial> table) {
        Set<String> out = new LinkedHashSet<>();
        for (ArtifactMaterial m : table) out.add(m.trait());
        return Set.copyOf(out);
    }

    /** The trait ids carried by the default pack table (derived from data, not hand-copied). */
    public static final Set<String> TRAITS = traits(all());

    /** Parses a JSON material table ({@code {"materials": [...]}} or a top-level JSON array of material entries). */
    public static List<ArtifactMaterial> parse(String json) {
        Object root = Json.parse(json);
        List<?> rawList;
        if (root instanceof Map<?, ?> map && map.get("materials") instanceof List<?> list) {
            rawList = list;
        } else if (root instanceof List<?> list) {
            rawList = list;
        } else {
            throw new IllegalArgumentException("Expected {\"materials\": [...]} or JSON array");
        }
        List<ArtifactMaterial> out = new ArrayList<>(rawList.size());
        for (Object item : rawList) {
            out.add(readOne(item));
        }
        return List.copyOf(out);
    }

    /** Loads a JSON material table from {@code file}. */
    public static List<ArtifactMaterial> load(Path file) throws IOException {
        return parse(Files.readString(file));
    }

    /**
     * Merges multiple tables in order: later rows with the same material {@code id} replace earlier rows in place, and
     * new ids append in encounter order.
     */
    public static List<ArtifactMaterial> merge(List<List<ArtifactMaterial>> tables) {
        Map<String, ArtifactMaterial> byId = new LinkedHashMap<>();
        for (List<ArtifactMaterial> t : tables) {
            for (ArtifactMaterial m : t) byId.put(m.id(), m);
        }
        return List.copyOf(byId.values());
    }

    private static List<ArtifactMaterial> loadPackDefault() {
        for (Path p : PACK_DATA_PATHS) {
            if (Files.isRegularFile(p)) {
                try {
                    List<ArtifactMaterial> parsed = load(p);
                    if (!parsed.isEmpty()) return parsed;
                } catch (IOException | RuntimeException ignored) {
                    // Fall through to the classpath, then STARTER, if unreadable
                }
            }
        }
        for (ClassLoader cl : new ClassLoader[] {Thread.currentThread().getContextClassLoader(),
                ArtifactMaterials.class.getClassLoader()}) {
            List<ArtifactMaterial> parsed = loadResource(cl, PACK_RESOURCE);
            if (!parsed.isEmpty()) return parsed;
        }
        return STARTER;
    }

    /**
     * The table in classpath resource {@code name} as {@code loader} sees it, or empty when absent or unreadable. Uses
     * the loader, not {@code Class.getResource}: under the mod loader the table sits in another mod's jar, which a
     * class's own module lookup would not search.
     */
    static List<ArtifactMaterial> loadResource(ClassLoader loader, String name) {
        if (loader == null) return List.of();
        try (InputStream in = loader.getResourceAsStream(name)) {
            if (in == null) return List.of();
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException unreadable) {
            return List.of();
        }
    }

    private static ArtifactMaterial readOne(Object raw) {
        if (!(raw instanceof Map<?, ?> map)) throw new IllegalArgumentException("Material entry must be a JSON object");
        String id = reqString(map, "id");
        String word = reqString(map, "word");
        int act = reqInt(map, "act", id);
        String role = reqString(map, "role");
        String trait = reqString(map, "trait");
        Map<Family, String> uses = readUses(map.get("uses"), id);
        Set<Part> parts = readParts(map.get("parts"), id);
        return new ArtifactMaterial(id, word, act, role, trait, uses, parts);
    }

    private static Map<Family, String> readUses(Object raw, String id) {
        if (!(raw instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("Material " + id + " missing uses object");
        }
        Map<Family, String> out = new EnumMap<>(Family.class);
        Object allUse = map.get("all");
        if (allUse instanceof String s && !s.isBlank()) {
            for (Family f : Family.values()) out.put(f, s);
        }
        for (Map.Entry<?, ?> e : map.entrySet()) {
            String key = String.valueOf(e.getKey()).toLowerCase(Locale.ROOT);
            if ("all".equals(key)) continue;
            if (!(e.getValue() instanceof String s) || s.isBlank()) {
                throw new IllegalArgumentException("Material " + id + " use for " + key + " must be a non-empty string");
            }
            out.put(Family.valueOf(key.toUpperCase(Locale.ROOT)), s);
        }
        return out;
    }

    private static Set<Part> readParts(Object raw, String id) {
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new IllegalArgumentException("Material " + id + " missing non-empty parts list");
        }
        Set<Part> out = EnumSet.noneOf(Part.class);
        for (Object item : list) {
            if (!(item instanceof String s) || s.isBlank()) {
                throw new IllegalArgumentException("Material " + id + " has invalid part entry");
            }
            out.add(Part.valueOf(s.toUpperCase(Locale.ROOT)));
        }
        return out;
    }

    private static String reqString(Map<?, ?> map, String key) {
        Object v = map.get(key);
        if (!(v instanceof String s) || s.isBlank()) {
            throw new IllegalArgumentException("Missing string field '" + key + "'");
        }
        return s;
    }

    private static int reqInt(Map<?, ?> map, String key, String id) {
        Object v = map.get(key);
        if (!(v instanceof Number n)) {
            throw new IllegalArgumentException("Material " + id + " missing integer field '" + key + "'");
        }
        return n.intValue();
    }

    private static ArtifactMaterial m(String id, String word, int act, String role, String trait,
                                      Map<Family, String> uses, Part... parts) {
        return new ArtifactMaterial(id, word, act, role, trait, uses, Set.of(parts));
    }

    /** The same wording on every family. */
    private static Map<Family, String> every(String use) {
        Map<Family, String> out = new EnumMap<>(Family.class);
        for (Family f : Family.values()) out.put(f, use);
        return out;
    }

    /** The same wording on every family but one, which has its own. */
    private static Map<Family, String> every(String use, Family except, String own) {
        Map<Family, String> out = every(use);
        out.put(except, own);
        return out;
    }
}
