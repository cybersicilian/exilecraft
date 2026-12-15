package com.cybersicilian.exile.rules.story.delve;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * One hand-drawn delve set piece (docs/progression/design-calls-endgame-1211.md § Set pieces, #3241):
 * inspired by Dungeon Crawl Stone Soup's vaults, with original drawings and palette-driven glyphs only (lore rule 4:
 * content glyphs name plan roles like grave/hoard/lord/beast/telling, never item ids).
 *
 * <p>File format ({@code data/exile_legends/exile/set_pieces/<name>.txt}):
 * <pre>
 * name: keep_pillared_hall
 * fit: room
 * weight: 10
 * once: false
 * rotate: true
 * mirror: true
 * shells: keep, village
 * roles: story, threshold
 * acts: 0-10
 * decays: fresh, worn, old, ancient
 * cultures:
 * omens:
 * vary: w = x 3, c 1
 * vary: nsub 2 r = r .
 * vary: shuffle = c m
 * MAP
 * .....
 * .p.p.
 * .....
 * ---
 * .....
 * .p.p.
 * .....
 * ENDMAP
 * </pre>
 */
public record SetPiece(
        String name,
        Fit fit,
        int weight,
        boolean once,
        boolean allowRotate,
        boolean allowMirror,
        Tags tags,
        List<Variant> variants,
        List<List<String>> layers
) {
    /** How a piece sits in a room: centered inside, hugging the far wall, or filling the room. */
    public enum Fit {
        ROOM, EDGE, WHOLE
    }

    /** One glyph substitution option with weight (for {@code vary: g = a 3, b 1}). */
    public record Option(char to, int weight) {
    }

    /**
     * A {@code vary:} rule:
     * <ul>
     *   <li>{@link Kind#SUBST}: replace each occurrence of {@code glyph} with weighted {@code options}.</li>
     *   <li>{@link Kind#NSUBST}: replace up to {@code count} randomly chosen occurrences of {@code glyph} with
     *       {@code options.get(0).to()}, leaving remaining occurrences (or replacing with {@code options.get(1)} if present).
     *       Written {@code nsub <count> <glyph> = <chosen> [<rest>]}, the glyphs apart by spaces: no weights.</li>
     *   <li>{@link Kind#SHUFFLE}: randomly permute the glyphs listed in {@code pool} across the piece.</li>
     * </ul>
     */
    public record Variant(Kind kind, char glyph, int count, List<Option> options, String pool) {
        public enum Kind { SUBST, NSUBST, SHUFFLE }

        public Variant {
            options = options == null ? List.of() : List.copyOf(options);
            pool = pool == null ? "" : pool;
        }
    }

    /** Filter tags; any empty set matches everything. */
    public record Tags(
            Set<Delve.Shell> shells,
            Set<Delve.Room.Kind> roles,
            int minAct,
            int maxAct,
            Set<Delve.Decay> decays,
            Set<String> cultures,
            Set<String> omens
    ) {
        public Tags {
            shells = shells == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(shells));
            roles = roles == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(roles));
            decays = decays == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(decays));
            cultures = cultures == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(cultures));
            omens = omens == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(omens));
        }

        public boolean matches(Delve delve, Delve.Room room, Set<String> activeOmens) {
            if (!shells.isEmpty() && !shells.contains(delve.shell())) return false;
            if (!roles.isEmpty() && !roles.contains(room.kind())) return false;
            if (delve.band().high() < minAct || delve.band().low() > maxAct) return false;
            if (!decays.isEmpty() && !decays.contains(delve.decay())) return false;
            if (!cultures.isEmpty()) {
                String c = delve.style() == null ? "" : delve.style().v().toLowerCase(Locale.ROOT);
                if (!cultures.contains(c)) return false;
            }
            if (!omens.isEmpty()) {
                if (activeOmens == null || activeOmens.isEmpty()) return false;
                boolean any = false;
                List<String> list = List.copyOf(activeOmens);
                for (String want : omens) {
                    if (HauntRules.hasEffect(list, want)) {
                        any = true;
                        break;
                    }
                }
                if (!any) return false;
            }
            return true;
        }
    }

    /**
     * A set piece resolved onto one room's box: rotated, mirrored, and with {@code vary:} rules applied, ready for
     * {@code DelveBuilder} to render through {@code DelvePalette}.
     */
    public record Placement(
            String pieceName,
            int room,
            int x0,
            int y0,
            int z0,
            int rotation,
            boolean mirrored,
            List<List<String>> layers
    ) {
        public Placement {
            List<List<String>> copy = new ArrayList<>(layers.size());
            for (List<String> layer : layers) copy.add(List.copyOf(layer));
            layers = List.copyOf(copy);
        }

        public int height() { return layers.size(); }
        public int length() { return layers.isEmpty() ? 0 : layers.get(0).size(); }
        public int width() { return (layers.isEmpty() || layers.get(0).isEmpty()) ? 0 : layers.get(0).get(0).length(); }
    }

    public SetPiece {
        variants = variants == null ? List.of() : List.copyOf(variants);
        List<List<String>> copy = new ArrayList<>(layers.size());
        for (List<String> layer : layers) copy.add(List.copyOf(layer));
        layers = List.copyOf(copy);
    }

    public int height() { return layers.size(); }
    public int length() { return layers.isEmpty() ? 0 : layers.get(0).size(); }
    public int width() { return (layers.isEmpty() || layers.get(0).isEmpty()) ? 0 : layers.get(0).get(0).length(); }

    /** Parses a {@code .txt} set piece definition. Throws {@link IllegalArgumentException} on malformed input. */
    public static SetPiece parse(String defaultName, String text) {
        String name = defaultName;
        Fit fit = Fit.ROOM;
        int weight = 10;
        boolean once = false;
        boolean allowRotate = true;
        boolean allowMirror = true;
        Set<Delve.Shell> shells = EnumSet.noneOf(Delve.Shell.class);
        Set<Delve.Room.Kind> roles = EnumSet.noneOf(Delve.Room.Kind.class);
        int minAct = 0, maxAct = 11;
        Set<Delve.Decay> decays = EnumSet.noneOf(Delve.Decay.class);
        Set<String> cultures = new LinkedHashSet<>();
        Set<String> omens = new LinkedHashSet<>();
        List<Variant> variants = new ArrayList<>();
        List<List<String>> rawLayers = new ArrayList<>();
        List<String> currentLayer = null;

        boolean inMap = false;
        String[] lines = text.replace("\r\n", "\n").replace("\r", "\n").split("\n", -1);
        for (String raw : lines) {
            if (inMap) {
                String trimmed = raw.trim();
                if (trimmed.equalsIgnoreCase("ENDMAP")) {
                    if (currentLayer != null && !currentLayer.isEmpty()) rawLayers.add(currentLayer);
                    currentLayer = null;
                    inMap = false;
                    continue;
                }
                if (trimmed.equals("---") || trimmed.equalsIgnoreCase("LAYER")) {
                    if (currentLayer != null && !currentLayer.isEmpty()) rawLayers.add(currentLayer);
                    currentLayer = new ArrayList<>();
                    continue;
                }
                if (currentLayer == null) currentLayer = new ArrayList<>();
                if (!raw.isEmpty()) currentLayer.add(raw);
                continue;
            }

            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.equalsIgnoreCase("MAP")) {
                inMap = true;
                currentLayer = new ArrayList<>();
                continue;
            }
            int colon = line.indexOf(':');
            if (colon < 0) continue;
            String key = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String val = line.substring(colon + 1).trim();
            switch (key) {
                case "name" -> { if (!val.isEmpty()) name = val; }
                case "fit" -> fit = Fit.valueOf(val.toUpperCase(Locale.ROOT));
                case "weight" -> weight = Math.max(1, Integer.parseInt(val));
                case "once" -> once = Boolean.parseBoolean(val);
                case "rotate" -> allowRotate = Boolean.parseBoolean(val);
                case "mirror" -> allowMirror = Boolean.parseBoolean(val);
                case "shells" -> parseEnums(val, Delve.Shell.class, shells);
                case "roles" -> parseEnums(val, Delve.Room.Kind.class, roles);
                case "decays" -> parseEnums(val, Delve.Decay.class, decays);
                case "cultures" -> parseWords(val, cultures);
                case "omens" -> parseWords(val, omens);
                case "acts" -> {
                    if (!val.isEmpty()) {
                        int dash = val.indexOf('-');
                        if (dash >= 0) {
                            minAct = Integer.parseInt(val.substring(0, dash).trim());
                            maxAct = Integer.parseInt(val.substring(dash + 1).trim());
                        } else {
                            minAct = maxAct = Integer.parseInt(val);
                        }
                    }
                }
                case "vary" -> variants.add(parseVariant(val));
                default -> { }
            }
        }
        if (inMap && currentLayer != null && !currentLayer.isEmpty()) {
            rawLayers.add(currentLayer);
        }
        if (rawLayers.isEmpty()) {
            throw new IllegalArgumentException("Set piece '" + name + "' has no MAP layers");
        }
        int maxW = 0, maxL = 0;
        for (List<String> layer : rawLayers) {
            maxL = Math.max(maxL, layer.size());
            for (String row : layer) maxW = Math.max(maxW, row.length());
        }
        if (maxW <= 0 || maxL <= 0) {
            throw new IllegalArgumentException("Set piece '" + name + "' has empty dimensions");
        }
        List<List<String>> normLayers = new ArrayList<>(rawLayers.size());
        for (List<String> layer : rawLayers) {
            List<String> norm = new ArrayList<>(maxL);
            for (int z = 0; z < maxL; z++) {
                String row = z < layer.size() ? layer.get(z) : "";
                if (row.length() < maxW) row = row + " ".repeat(maxW - row.length());
                norm.add(row);
            }
            normLayers.add(norm);
        }
        Tags tags = new Tags(shells, roles, minAct, maxAct, decays, cultures, omens);
        return new SetPiece(name, fit, weight, once, allowRotate, allowMirror, tags, variants, normLayers);
    }

    private static <E extends Enum<E>> void parseEnums(String val, Class<E> type, Set<E> out) {
        if (val.isEmpty()) return;
        for (String part : val.split(",")) {
            String t = part.trim();
            if (!t.isEmpty()) out.add(Enum.valueOf(type, t.toUpperCase(Locale.ROOT)));
        }
    }

    private static void parseWords(String val, Set<String> out) {
        if (val.isEmpty()) return;
        for (String part : val.split(",")) {
            String t = part.trim().toLowerCase(Locale.ROOT);
            if (!t.isEmpty()) out.add(t);
        }
    }

    private static Variant parseVariant(String spec) {
        int eq = spec.indexOf('=');
        if (eq < 0) throw new IllegalArgumentException("Bad vary line (missing '='): " + spec);
        String lhs = spec.substring(0, eq).trim();
        String rhs = spec.substring(eq + 1).trim();
        if (lhs.equalsIgnoreCase("shuffle")) {
            StringBuilder pool = new StringBuilder();
            for (String tok : rhs.split("[\\s,]+")) {
                if (!tok.isEmpty()) pool.append(tok.charAt(0));
            }
            if (pool.length() < 2) throw new IllegalArgumentException("Bad shuffle vary: " + spec);
            return new Variant(Variant.Kind.SHUFFLE, '\0', 0, List.of(), pool.toString());
        }
        if (lhs.toLowerCase(Locale.ROOT).startsWith("nsub ")) {
            String[] parts = lhs.split("\\s+");
            if (parts.length < 3) throw new IllegalArgumentException("Bad nsub vary: " + spec);
            int count = Math.max(1, Integer.parseInt(parts[1]));
            char glyph = parts[2].charAt(0);
            // The n-of rule names glyphs, not weighted options: "nsub 2 r = r ." keeps two r and turns the rest to
            // floor. Its right side is one or two glyphs apart by spaces (or commas), so it can't go through
            // parseOptions, which reads a second token as a weight.
            List<Option> opts = new ArrayList<>(2);
            for (String tok : rhs.split("[\\s,]+")) {
                if (!tok.isEmpty()) opts.add(new Option(tok.charAt(0), 1));
            }
            if (opts.isEmpty() || opts.size() > 2) throw new IllegalArgumentException("Bad nsub vary: " + spec);
            return new Variant(Variant.Kind.NSUBST, glyph, count, opts, "");
        }
        if (lhs.isEmpty()) throw new IllegalArgumentException("Bad subst vary: " + spec);
        char glyph = lhs.charAt(0);
        List<Option> opts = parseOptions(rhs);
        return new Variant(Variant.Kind.SUBST, glyph, 0, opts, "");
    }

    private static List<Option> parseOptions(String rhs) {
        List<Option> out = new ArrayList<>();
        for (String part : rhs.split(",")) {
            String t = part.trim();
            if (t.isEmpty()) continue;
            String[] tok = t.split("\\s+");
            char ch = tok[0].charAt(0);
            int w = tok.length >= 2 ? Math.max(1, Integer.parseInt(tok[1])) : 1;
            out.add(new Option(ch, w));
        }
        if (out.isEmpty()) throw new IllegalArgumentException("Empty vary options: " + rhs);
        return out;
    }
}
