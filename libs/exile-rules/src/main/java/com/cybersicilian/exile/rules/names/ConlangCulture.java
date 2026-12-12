package com.cybersicilian.exile.rules.names;

import com.cybersicilian.exile.rules.judge.Json;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Pure Java reader for the conlang tool's culture registers ({@code tools/conlang/culture/model.py},
 * {@code tools/conlang/sections/culture.py}, {@code docs/conlang-culture.md}, #3418).
 *
 * <p>Reads either a resolved {@code culture.json} file directly or the {@code culture/culture.json} entry inside a
 * {@code .conlang} v2 zip bundle, so in-game tongues share the tool's exact social classes, register levels,
 * address terms, and sayings without running Python.
 */
public record ConlangCulture(
        Map<String, List<String>> seeds,
        List<Klass> classes,
        List<Level> levels,
        Map<String, String> pairs,
        List<Saying> address,
        List<Saying> sayings) {

    public static final ConlangCulture EMPTY =
            new ConlangCulture(Map.of(), List.of(), List.of(), Map.of(), List.of(), List.of());

    private static final String BUNDLE_ENTRY = "culture/culture.json";
    private static final Pattern WORD = Pattern.compile("\\b\\p{L}+(?:['’]\\p{L}+)*\\b");

    /** One social class in the tongue's hierarchy. */
    public record Klass(String name, int rank, List<String> domains) {
        public Klass {
            name = name == null ? "" : name.toLowerCase(Locale.ROOT);
            domains = List.copyOf(domains);
        }
    }

    /** One register level: when it applies by rank gap and how it dresses a line. */
    public record Level(
            String name,
            String when,
            Map<String, String> pronouns,
            Map<String, String> words,
            String verb,
            String honorific,
            String humble,
            String particle,
            boolean vocative,
            String title,
            boolean generated) {

        public Level {
            name = name == null ? "" : name;
            when = when == null || when.isBlank() ? "any" : when.trim();
            pronouns = Map.copyOf(pronouns);
            words = Map.copyOf(words);
            verb = verb == null ? "" : verb;
            honorific = honorific == null ? "" : honorific;
            humble = humble == null ? "" : humble;
            particle = particle == null ? "" : particle;
            title = title == null ? "" : title;
        }

        /** True when this register holds for {@code gap = listener.rank - speaker.rank}. */
        public boolean holds(int gap) {
            String[] parts = when.split("\\s+");
            int n = 1;
            if (parts.length > 1) {
                try {
                    n = Integer.parseInt(parts[1]);
                } catch (NumberFormatException ignored) {
                    n = 1;
                }
            }
            return switch (parts[0].toLowerCase(Locale.ROOT)) {
                case "above" -> gap >= n;
                case "below" -> gap <= -n;
                case "equal" -> gap == 0;
                default -> true;
            };
        }

        /** Returns a copy of this level with the listener's address {@code title} filled in. */
        public Level withTitle(String listenerTitle) {
            return new Level(name, when, pronouns, words, verb, honorific, humble, particle, vocative,
                    listenerTitle == null ? "" : listenerTitle, generated);
        }

        /**
         * Applies this register level's lexical swaps, particle, and vocative title onto a line.
         * Keeps punctuation intact and preserves initial capitalisation on swapped words.
         */
        public String dress(String line) {
            if (line == null || line.isBlank()) return line == null ? "" : line;
            String out = line;
            if (!pronouns.isEmpty() || !words.isEmpty()) {
                Map<String, String> swaps = new LinkedHashMap<>(words);
                swaps.putAll(pronouns);
                Matcher m = WORD.matcher(out);
                StringBuilder sb = new StringBuilder();
                while (m.find()) {
                    String token = m.group();
                    String replacement = swaps.get(token.toLowerCase(Locale.ROOT));
                    if (replacement != null && !replacement.isEmpty()) {
                        if (Character.isUpperCase(token.charAt(0))) {
                            replacement = Spelling.capitalise(replacement);
                        }
                        m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
                    }
                }
                m.appendTail(sb);
                out = sb.toString();
            }
            String cleanParticle = stripAffixMarks(particle);
            if (!cleanParticle.isEmpty()) {
                out = appendBeforePunct(out, cleanParticle);
            }
            if (vocative && !title.isEmpty()) {
                out = Spelling.capitalise(title) + ", " + out;
            }
            return out;
        }
    }

    /** An idiom, aphorism, oath, curse, insult, euphemism, or address term. */
    public record Saying(
            String kind,
            String nativeText,
            String literal,
            String meaning,
            List<String> classes,
            List<String> english,
            String key,
            boolean generated) {

        public Saying {
            kind = kind == null ? "" : kind;
            nativeText = nativeText == null ? "" : nativeText;
            literal = literal == null ? "" : literal;
            meaning = meaning == null ? "" : meaning;
            classes = classes.isEmpty() ? List.of("all") : List.copyOf(classes);
            english = List.copyOf(english);
            key = key == null ? "" : key;
        }

        public boolean saidBy(String klass) {
            if (classes.contains("all")) return true;
            if (klass == null || klass.isEmpty()) return false;
            return classes.contains(klass.toLowerCase(Locale.ROOT));
        }
    }

    public ConlangCulture {
        Map<String, List<String>> sCopy = new LinkedHashMap<>();
        seeds.forEach((k, v) -> sCopy.put(k, List.copyOf(v)));
        seeds = Map.copyOf(sCopy);
        classes = List.copyOf(classes);
        levels = List.copyOf(levels);
        pairs = Map.copyOf(pairs);
        address = List.copyOf(address);
        sayings = List.copyOf(sayings);
    }

    public boolean isEmpty() {
        return seeds.isEmpty() && classes.isEmpty() && levels.isEmpty() && address.isEmpty() && sayings.isEmpty();
    }

    public Optional<Klass> klass(String name) {
        if (name == null || name.isEmpty()) return Optional.empty();
        String want = name.toLowerCase(Locale.ROOT);
        for (Klass k : classes) {
            if (k.name().equals(want)) return Optional.of(k);
        }
        return Optional.empty();
    }

    public Optional<Saying> term(String key) {
        if (key == null || key.isEmpty()) return Optional.empty();
        for (Saying a : address) {
            if (a.key().equals(key)) return Optional.of(a);
        }
        return Optional.empty();
    }

    /**
     * Resolves the register level a speaker of {@code speakerClass} uses to a listener of {@code listenerClass},
     * matching {@code tools/conlang/culture/model.py#Culture.level}.
     */
    public Optional<Level> level(String speakerClass, String listenerClass) {
        if (levels.isEmpty()) return Optional.empty();
        Optional<Klass> sp = klass(speakerClass);
        Optional<Klass> li = klass(listenerClass);
        if (sp.isEmpty() || li.isEmpty()) return Optional.empty();
        String explicit = pairs.get(pairKey(sp.get().name(), li.get().name()));
        Level chosen = null;
        if (explicit != null) {
            for (Level lv : levels) {
                if (lv.name().equals(explicit)) {
                    chosen = lv;
                    break;
                }
            }
        }
        if (chosen == null) {
            int gap = li.get().rank() - sp.get().rank();
            for (Level lv : levels) {
                if (lv.holds(gap)) {
                    chosen = lv;
                    break;
                }
            }
        }
        if (chosen == null) chosen = levels.get(levels.size() - 1);
        String title = term("title." + li.get().name()).map(Saying::nativeText).orElse("");
        return Optional.of(chosen.withTitle(title));
    }

    /**
     * Maps Exilecraft's five {@link TownVoice.Register} values onto this culture's register levels by rank gap
     * ({@code COURTLY=+2, POLITE=+1, PLAIN=0, FAMILIAR=-1, CURT=-2}), falling back to a matching level name.
     */
    public Optional<Level> forRegister(TownVoice.Register register) {
        if (levels.isEmpty() || register == null) return Optional.empty();
        int gap = switch (register) {
            case COURTLY -> 2;
            case POLITE -> 1;
            case PLAIN -> 0;
            case FAMILIAR -> -1;
            case CURT -> -2;
        };
        for (Level lv : levels) {
            if (lv.holds(gap)) return Optional.of(lv);
        }
        return Optional.of(levels.get(levels.size() - 1));
    }

    /** Returns sayings of {@code kind} (e.g. {@code "idiom"}, {@code "oath"}, {@code "aphorism"}) usable by {@code klass}. */
    public List<Saying> sayingsOf(String kind, String klass) {
        List<Saying> out = new ArrayList<>();
        for (Saying s : sayings) {
            if ((kind == null || kind.isEmpty() || s.kind().equals(kind)) && s.saidBy(klass)) {
                out.add(s);
            }
        }
        return out;
    }

    /** Parses a {@code culture.json} document written by {@code tools/conlang/sections/culture.py}. */
    @SuppressWarnings("unchecked")
    public static ConlangCulture parse(String json) {
        Object raw = Json.parse(json);
        if (!(raw instanceof Map<?, ?> mapObj)) {
            throw new IllegalArgumentException("conlang culture JSON must be an object");
        }
        Map<String, Object> root = (Map<String, Object>) mapObj;

        Map<String, List<String>> seeds = new LinkedHashMap<>();
        if (root.get("seeds") instanceof Map<?, ?> sm) {
            sm.forEach((k, v) -> seeds.put(String.valueOf(k), stringList(v)));
        }

        List<Klass> classes = new ArrayList<>();
        if (root.get("classes") instanceof List<?> cl) {
            for (Object item : cl) {
                if (item instanceof Map<?, ?> cm) {
                    classes.add(new Klass(str(cm, "name"), num(cm, "rank"), stringList(cm.get("domains"))));
                }
            }
        }

        List<Level> levels = new ArrayList<>();
        if (root.get("levels") instanceof List<?> ll) {
            for (Object item : ll) {
                if (item instanceof Map<?, ?> lm) {
                    levels.add(new Level(
                            str(lm, "name"),
                            str(lm, "when"),
                            stringMap(lm.get("pronouns")),
                            stringMap(lm.get("words")),
                            str(lm, "verb"),
                            str(lm, "honorific"),
                            str(lm, "humble"),
                            str(lm, "particle"),
                            bool(lm, "vocative"),
                            str(lm, "title"),
                            bool(lm, "generated")));
                }
            }
        }

        Map<String, String> pairs = new LinkedHashMap<>();
        if (root.get("pairs") instanceof List<?> pl) {
            for (Object item : pl) {
                if (item instanceof Map<?, ?> pm) {
                    String sp = str(pm, "speaker").toLowerCase(Locale.ROOT);
                    String li = str(pm, "listener").toLowerCase(Locale.ROOT);
                    String lv = str(pm, "level");
                    if (!sp.isEmpty() && !li.isEmpty() && !lv.isEmpty()) {
                        pairs.put(pairKey(sp, li), lv);
                    }
                }
            }
        }

        List<Saying> address = parseSayings(root.get("address"));
        List<Saying> sayings = parseSayings(root.get("sayings"));
        return new ConlangCulture(seeds, classes, levels, pairs, address, sayings);
    }

    /**
     * Reads {@code culture/culture.json} directly from a {@code .conlang} v2 zip bundle stream.
     * Returns empty if the bundle contains no culture section.
     */
    public static Optional<ConlangCulture> fromBundle(InputStream in) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(in, StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.isDirectory() && BUNDLE_ENTRY.equals(entry.getName())) {
                    String text = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                    return Optional.of(parse(text));
                }
            }
        }
        return Optional.empty();
    }

    private static List<Saying> parseSayings(Object raw) {
        List<Saying> out = new ArrayList<>();
        if (!(raw instanceof List<?> list)) return out;
        for (Object item : list) {
            if (item instanceof Map<?, ?> m) {
                out.add(new Saying(
                        str(m, "kind"),
                        str(m, "native"),
                        str(m, "literal"),
                        str(m, "meaning"),
                        stringList(m.get("classes")),
                        stringList(m.get("english")),
                        str(m, "key"),
                        bool(m, "generated")));
            }
        }
        return out;
    }

    private static String pairKey(String speaker, String listener) {
        return speaker + "->" + listener;
    }

    private static String stripAffixMarks(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String s = raw.trim();
        while (!s.isEmpty() && (s.charAt(0) == '+' || s.charAt(0) == '-')) s = s.substring(1);
        while (!s.isEmpty() && (s.charAt(s.length() - 1) == '+' || s.charAt(s.length() - 1) == '-')) {
            s = s.substring(0, s.length() - 1);
        }
        return s.trim();
    }

    private static String appendBeforePunct(String line, String token) {
        int end = line.length();
        while (end > 0 && ".!?;:".indexOf(line.charAt(end - 1)) >= 0) end--;
        return line.substring(0, end) + " " + token + line.substring(end);
    }

    private static String str(Map<?, ?> m, String key) {
        Object v = m.get(key);
        return v instanceof String s ? s : "";
    }

    private static int num(Map<?, ?> m, String key) {
        Object v = m.get(key);
        return v instanceof Number n ? n.intValue() : 0;
    }

    private static boolean bool(Map<?, ?> m, String key) {
        Object v = m.get(key);
        return v instanceof Boolean b && b;
    }

    private static List<String> stringList(Object raw) {
        if (!(raw instanceof List<?> list)) return List.of();
        List<String> out = new ArrayList<>(list.size());
        for (Object o : list) if (o != null) out.add(String.valueOf(o));
        return out;
    }

    private static Map<String, String> stringMap(Object raw) {
        if (!(raw instanceof Map<?, ?> m)) return Map.of();
        Map<String, String> out = new LinkedHashMap<>();
        m.forEach((k, v) -> {
            if (k != null && v != null) out.put(String.valueOf(k).toLowerCase(Locale.ROOT), String.valueOf(v));
        });
        return out;
    }
}
