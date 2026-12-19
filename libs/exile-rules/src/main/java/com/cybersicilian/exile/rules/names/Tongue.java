package com.cybersicilian.exile.rules.names;

import com.cybersicilian.exile.rules.judge.Json;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A language (docs/languages.md): every word of a line has one word in it, coined from the tongue's own sounds and
 * always the same one, so a tongue can be learned. A listener knows a share of its words, the commonest first: those
 * come through as they were said and the rest in the tongue. Names and figures are the same in every tongue.
 *
 * @param people   who speaks it, as the prejudice between peoples names them (a faction id), or ""
 * @param kin      tongues of the same family: learning one teaches some of the others
 * @param species  the playable species born to it
 * @param cultures the naming cultures (docs/naming.md) born to it
 * @param speakers entity ids that speak it
 * @param mutters  lang keys of what its speakers say among themselves
 * @param script   the generated script its books are written in ({@code data/exile_core/scripts/<script>.json},
 *                 tools/conlang/font), or "" for our letters
 * @param numerals the script its people's figures are written in ("" for ours): the tongue's own unless the file names
 *                 another, for a people who write our letters and count in their own way
 * @param towns    true for a regional tongue a town may have as its home tongue ({@link TownTongue#regional}); the
 *                 rest are heard only from their own peoples and read on their own pages
 */
public record Tongue(String id, String name, String people, Phonetic sounds, Spelling spelling, List<String> kin,
                     Set<String> species, Set<String> cultures, Set<String> speakers, List<String> mutters,
                     String script, String numerals, boolean towns) {
    /** A tongue no town speaks as its own. */
    public Tongue(String id, String name, String people, Phonetic sounds, Spelling spelling, List<String> kin,
                  Set<String> species, Set<String> cultures, Set<String> speakers, List<String> mutters,
                  String script, String numerals) {
        this(id, name, people, sounds, spelling, kin, species, cultures, speakers, mutters, script, numerals, false);
    }

    /** How a stretch of a heard line came through. */
    public enum Sense {
        /** Understood, or the same in every tongue. */
        PLAIN,
        /** Nearly known: an educated guess at it. */
        GUESS,
        /** Not understood: in the tongue itself. */
        FOREIGN
    }

    /** A stretch of a heard line, all come through the same way. */
    public record Span(String text, Sense sense) {}

    private static final Pattern WORD = Pattern.compile("\\p{L}+(?:['’]\\p{L}+)*");
    /**
     * A word already in the tongue, with the word of ours it stands for: {@code rukut|oak}. Written by a translator
     * that knows the tongue's grammar (tools/urun), so its order and endings are the tongue's own; an underscore is a
     * space inside one name ({@code Dunla_Hosash|Sunken_Foundry}). A form that starts with {@code ~} is the tongue's own
     * coined word for the gloss, with any letters after the {@code ~} as an ending ({@code ~|oak}, {@code ~im|oak}): the
     * line files a tongue's grammar writes (tools/conlang/tongue_lines.py) use it, so a line read from one has the
     * same words as the same line heard said.
     */
    private static final Pattern GLOSSED = Pattern.compile("([\\p{L}_~]+)\\|([\\p{L}\\p{N}_'’-]+)");
    /** The forms of "I" that are no name however they stand in a line. */
    private static final Set<String> I = Set.of("i", "i'll", "i'm", "i've", "i'd");
    private static final int TRIES = 8;
    /** How much of a tongue teaches its figures: they come before most of its common words. */
    public static final double FIGURES = 0.1;
    /** The commonest words hold the lowest ranks, below this; any other word's rank lies between it and 1. */
    static final double COMMON = 0.2;
    private static final Set<String> COMMON_WORDS = Set.of("i", "me", "my", "we", "us", "our", "you", "your", "he", "she",
            "it", "his", "her", "they", "them", "their", "who", "what", "where", "when", "why", "how", "the", "a", "an",
            "this", "that", "here", "there", "now", "then", "and", "or", "but", "not", "no", "yes", "is", "are", "was",
            "were", "be", "been", "do", "did", "have", "has", "had", "will", "can", "must", "in", "on", "at", "to", "of",
            "for", "from", "with", "by", "out", "up", "down", "under", "over", "before", "after", "if", "so", "all", "one",
            "two", "many", "good", "bad", "big", "small", "come", "go", "take", "give", "want", "like", "see", "know",
            "eat", "food", "water", "fire", "stone", "day", "night", "friend", "kill", "dead", "run", "stop", "home");

    public Tongue {
        sounds = sounds.speech();
        kin = List.copyOf(kin);
        species = Set.copyOf(species);
        cultures = Set.copyOf(cultures);
        speakers = Set.copyOf(speakers);
        mutters = List.copyOf(mutters);
        script = script == null ? "" : script;
        numerals = numerals == null || numerals.isEmpty() ? script : numerals;
    }

    /** Reads {@code exile/tongues/<id>.json}; a tongue may take its sounds from a naming culture. */
    public static Tongue parse(String id, String json, Peoples peoples) {
        Map<String, Object> o = NamesJson.object(Json.parse(json), id);
        Object own = o.get("sounds");
        Phonetic sounds = own != null && NamesJson.gen(own, Map.of(), id + " sounds") instanceof Phonetic p ? p
                : peoples.culture(String.valueOf(o.get("culture"))).flatMap(Culture::sounds)
                        .orElseThrow(() -> new IllegalArgumentException(id + ": no phonetic sounds, and no culture that has them"));
        return new Tongue(id, o.get("name") instanceof String s ? s : id, o.get("people") instanceof String s ? s : "", sounds,
                peoples.spelling(), words(o, "kin", id), Set.copyOf(words(o, "species", id)), Set.copyOf(words(o, "cultures", id)),
                Set.copyOf(words(o, "speakers", id)), words(o, "mutters", id),
                o.get("script") instanceof String s ? s : "", o.get("numerals") instanceof String s ? s : "",
                Boolean.TRUE.equals(o.get("towns")));
    }

    private static List<String> words(Map<String, Object> o, String key, String id) {
        return o.containsKey(key) ? NamesJson.strings(o.get(key), id + " " + key) : List.of();
    }

    /** The tongue's word for a word of ours, in small letters: always the same. */
    public String word(String ours) {
        String root = root(ours);
        SplittableRandom r = new SplittableRandom(seed("word", root));
        int n = root.length() <= 3 ? 1 : root.length() <= 6 ? 2 : 3;
        String w = "";
        for (int i = 0; i < TRIES; i++) {
            w = sounds.word(r, n);
            if (spelling.ok(w)) return w;
        }
        return w;
    }

    /** Where a word comes in learning the tongue, 0 (the first learned) to 1. */
    public double rank(String ours) {
        String root = root(ours);
        double at = new SplittableRandom(seed("rank", root)).nextDouble();
        return COMMON_WORDS.contains(root) ? at * COMMON : COMMON + at * (1 - COMMON);
    }

    /**
     * A line as someone who knows {@code known} of the tongue (0 to 1) hears it: words they know as they were said,
     * the next {@code guess} of them guessed at, the rest in the tongue. Names (a capital inside a sentence) and
     * figures come through whole.
     */
    public List<Span> hear(String line, double known, double guess) {
        return line.indexOf('|') >= 0 ? read(line, known, guess) : hear(line, known, guess, false);
    }

    /**
     * A line in common as a speaker of the tongue's dialect says it (2026-12-19): {@link #hear}, but of the words the
     * listener does not know only the {@code most} rarest stay in the tongue (or are guessed at); the rest come
     * through. A dialect is a loanword or two in a sentence that still reads, never half a sentence in each language.
     * With {@code most} 0 the line comes through whole.
     */
    public List<Span> lace(String line, double known, double guess, int most) {
        if (line.indexOf('|') >= 0) return read(line, known, guess);
        List<Double> unknown = new ArrayList<>();
        Matcher m = WORD.matcher(line);
        while (m.find()) {
            String w = m.group();
            boolean name = Character.isUpperCase(w.charAt(0)) && !first(line, m.start()) && !I.contains(root(w));
            double rank = rank(w);
            if (!name && rank >= known) unknown.add(rank);
        }
        if (unknown.size() <= most) return hear(line, known, guess, false);
        if (most <= 0) return hear(line, 1.0, 0, false);
        unknown.sort(Comparator.reverseOrder());
        double cut = Math.max(known, unknown.get(most - 1));
        return hear(line, cut, Math.max(0, known + guess - cut), false);   // a word guessed at before is guessed at still
    }

    /** {@link #hear} for a title or the name of a thing ("Skeleton Archer"): every word is a word, none a person's name. */
    public List<Span> title(String line, double known) {
        return hear(line, known, 0, true);
    }

    private List<Span> hear(String line, double known, double guess, boolean title) {
        List<Span> out = new ArrayList<>();
        Matcher m = WORD.matcher(line);
        int at = 0;
        while (m.find()) {
            if (m.start() > at) add(out, line.substring(at, m.start()), Sense.PLAIN);
            String w = m.group();
            boolean capital = Character.isUpperCase(w.charAt(0)), opens = title || first(line, m.start());
            boolean name = capital && !opens && !I.contains(root(w));
            double rank = rank(w);
            if (name || rank < known) add(out, w, Sense.PLAIN);
            else if (rank < known + guess) add(out, w, Sense.GUESS);
            else {
                String foreign = word(w);
                add(out, capital && opens ? Spelling.capitalise(foreign) : foreign, Sense.FOREIGN);
            }
            at = m.end();
        }
        if (at < line.length()) add(out, line.substring(at), Sense.PLAIN);
        return out;
    }

    /**
     * A line written in the tongue ({@link #GLOSSED} words): each word known comes through as the word of ours it
     * stands for, in the tongue's order; the rest stay as written. Words with no gloss (names) are the same in every
     * tongue.
     */
    private List<Span> read(String line, double known, double guess) {
        List<Span> out = new ArrayList<>();
        Matcher m = GLOSSED.matcher(line);
        int at = 0;
        while (m.find()) {
            if (m.start() > at) add(out, line.substring(at, m.start()).replace('_', ' '), Sense.PLAIN);
            String form = m.group(1).replace('_', ' '), ours = m.group(2).replace('_', ' ');
            if (form.startsWith("~")) {
                form = word(ours) + form.substring(1);
                if (first(line, m.start())) form = Spelling.capitalise(form);
            }
            double rank = rank(ours);
            if (rank < known + guess) {
                String said = Character.isUpperCase(form.charAt(0)) ? Spelling.capitalise(ours) : ours;
                add(out, said, rank < known ? Sense.PLAIN : Sense.GUESS);
            } else add(out, form, Sense.FOREIGN);
            at = m.end();
        }
        if (at < line.length()) add(out, line.substring(at).replace('_', ' '), Sense.PLAIN);
        return out;
    }

    /** {@link #hear} as one string, without marking which words were guessed. */
    public String heard(String line, double known) {
        StringBuilder out = new StringBuilder();
        for (Span s : hear(line, known, 0)) out.append(s.text());
        return out.toString();
    }

    /** Adds a stretch, joined to the last when both came through the same way. */
    private static void add(List<Span> out, String text, Sense sense) {
        Span last = out.isEmpty() ? null : out.getLast();
        if (last != null && (last.sense() == sense || text.isBlank())) out.set(out.size() - 1, new Span(last.text() + text, last.sense()));
        else out.add(new Span(text, sense));
    }

    /** Whether the word at {@code start} opens a sentence: only spaces, quotes or a sentence's end before it. */
    private static boolean first(String line, int start) {
        for (int i = start - 1; i >= 0; i--) {
            char c = line.charAt(i);
            if (Character.isWhitespace(c) || c == '"' || c == '“' || c == '(' || c == '\'') continue;
            return c == '.' || c == '!' || c == '?' || c == ':' || c == '…';
        }
        return true;
    }

    /** One root for a word's forms: raid, raids, Raid's. */
    static String root(String word) {
        String w = word.toLowerCase(Locale.ROOT).replace('’', '\'');
        if (w.endsWith("'s")) w = w.substring(0, w.length() - 2);
        return w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") ? w.substring(0, w.length() - 1) : w;
    }

    private long seed(String what, String root) {
        long h = 0xcbf29ce484222325L;
        String s = id + '/' + what + '/' + root;
        for (int i = 0; i < s.length(); i++) h = (h ^ s.charAt(i)) * 0x100000001b3L;
        return h;
    }
}
