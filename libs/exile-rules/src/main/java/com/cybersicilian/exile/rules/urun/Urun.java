package com.cybersicilian.exile.rules.urun;

import com.cybersicilian.exile.rules.judge.Json;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Urun's words and endings (docs/urun.md): the lexicon, the affixes and their joins, numbers in twelves, and coined
 * words for anything the lexicon lacks. A port of {@code tools/urun/lang.py}, held to it word for word by
 * {@code UrunTest}'s vectors (#3462), so the game can write Urun from a world's own names. It reads the tongue file
 * the game ships ({@code data/exile_core/exile/tongues/urun.json}) as text; the grammar that orders words is
 * {@link UrunTranslator}.
 */
public final class Urun {
    static final Map<String, String> IRREGULAR_PAST = pairs(
            "went", "go", "came", "come", "took", "take", "gave", "give", "left", "leave", "kept", "keep",
            "made", "make", "built", "build", "found", "find", "lost", "lose", "saw", "see", "heard", "hear",
            "knew", "know", "said", "say", "told", "tell", "wrote", "write", "fell", "fall", "rose", "rise",
            "ate", "eat", "drank", "drink", "ran", "run", "stood", "stand", "sat", "sit", "slept", "sleep",
            "woke", "wake", "grew", "grow", "burnt", "burn", "dug", "dig", "rang", "ring", "sang", "sing",
            "taught", "teach", "learnt", "learn", "fought", "fight", "hid", "hide", "led", "lead", "held", "hold",
            "brought", "bring", "thought", "think", "felt", "feel", "began", "begin", "became", "become",
            "put", "put", "set", "set", "let", "let", "met", "meet", "sent", "send", "spoke", "speak",
            "lay", "lie", "laid", "lay", "had", "have", "did", "do", "cut", "cut", "cast", "cast", "read", "read",
            "sank", "sink", "hung", "hang", "hanged", "hang", "slew", "kill", "swore", "swear", "shut", "shut",
            "felled", "fell", "bore", "bear");
    static final Map<String, String> IRREGULAR_PART = pairs(
            "gone", "go", "taken", "take", "given", "give", "done", "do", "seen", "see", "known", "know",
            "written", "write", "fallen", "fall", "risen", "rise", "eaten", "eat", "drunk", "drink", "grown", "grow",
            "sung", "sing", "rung", "ring", "forgotten", "forget", "hidden", "hide", "spoken", "speak",
            "become", "become", "begun", "begin", "born", "bear", "borne", "bear", "sunk", "sink", "woken", "wake",
            "slain", "kill", "sworn", "swear");
    static final Map<String, Integer> NUMBER_WORDS = numbers(
            "zero", 0, "one", 1, "two", 2, "three", 3, "four", 4, "five", 5, "six", 6, "seven", 7, "eight", 8,
            "nine", 9, "ten", 10, "eleven", 11, "twelve", 12, "thirteen", 13, "fourteen", 14, "fifteen", 15,
            "sixteen", 16, "seventeen", 17, "eighteen", 18, "nineteen", 19, "twenty", 20, "thirty", 30, "forty", 40,
            "fifty", 50, "sixty", 60, "seventy", 70, "eighty", 80, "ninety", 90, "hundred", 100, "thousand", 1000,
            "dozen", 12, "score", 20);
    static final Set<String> MULTIPLIERS = Set.of("hundred", "thousand", "dozen", "score");
    static final Map<String, Integer> ORDINAL_WORDS = numbers(
            "second", 2, "third", 3, "fourth", 4, "fifth", 5, "sixth", 6, "seventh", 7, "eighth", 8, "ninth", 9,
            "tenth", 10, "eleventh", 11, "twelfth", 12, "thirteenth", 13, "fourteenth", 14, "fifteenth", 15,
            "sixteenth", 16, "seventeenth", 17, "eighteenth", 18, "nineteenth", 19, "twentieth", 20,
            "thirtieth", 30, "fortieth", 40, "fiftieth", 50, "sixtieth", 60, "hundredth", 100);
    private static final String VOWELS = "aeiou";

    private final Map<String, Object> data;
    private final Map<String, Object> grammar;
    private final Map<String, Map<String, String>> lexicon = new LinkedHashMap<>();
    private final Map<String, String> names = new LinkedHashMap<>();
    /** Words coined for lemmas the lexicon lacks: the tongue file's, and those this instance has coined since. */
    private final Map<String, String> coined = new LinkedHashMap<>();

    private Urun(Map<String, Object> data) {
        this.data = data;
        this.grammar = map(data.get("grammar"));
        map(data.get("lexicon")).forEach((sec, words) -> {
            Map<String, String> m = new LinkedHashMap<>();
            map(words).forEach((k, v) -> m.put(k, (String) v));
            lexicon.put(sec, m);
        });
        if (data.get("names") != null) map(data.get("names")).forEach((k, v) -> names.put(k, (String) v));
        if (data.get("coined") != null) map(data.get("coined")).forEach((k, v) -> coined.put(k, (String) v));
    }

    /** The tongue from its file's text. */
    public static Urun parse(String json) {
        return new Urun(map(Json.parse(json)));
    }

    /** A grammar word or ending: {@code past}, {@code plural}, {@code link}. */
    String g(String key) {
        return (String) grammar.get(key);
    }

    String g(String key, String otherwise) {
        Object v = grammar.get(key);
        return v == null ? otherwise : (String) v;
    }

    /** A case ending by its tag: acc, gen, loc, abl, all, ins. */
    String caseEnding(String tag) {
        return (String) map(grammar.get("cases")).get(tag);
    }

    /** One section of the lexicon (nouns, verbs, cases), English to Urun; empty when the tongue has none. */
    public Map<String, String> lex(String section) {
        return lexicon.getOrDefault(section, Map.of());
    }

    Map<String, String> names() {
        return names;
    }

    /** The coined words so far, English to Urun. */
    public Map<String, String> coined() {
        return coined;
    }

    // --- endings ---

    /**
     * Joins an ending: a lone-consonant ending after a consonant takes the link vowel, a vowel ending after a vowel
     * takes the glide.
     */
    public String affix(String stem, String suffix) {
        if (suffix.isEmpty()) return stem;
        if (stem.isEmpty()) return suffix;
        boolean endV = VOWELS.indexOf(Character.toLowerCase(stem.charAt(stem.length() - 1))) >= 0;
        boolean startV = VOWELS.indexOf(suffix.charAt(0)) >= 0;
        if (stem.length() > suffix.length() && stem.toLowerCase(Locale.ROOT).endsWith(suffix)) {
            return stem + g("link") + suffix;   // danim, plural danimuim
        }
        if (suffix.length() == 1 && !startV && !endV) return stem + g("link") + suffix;
        if (startV && endV) return stem + g("glide") + suffix;
        return stem + suffix;
    }

    public String suffixes(String stem, String... ends) {
        for (String e : ends) stem = affix(stem, e);
        return stem;
    }

    public String negate(String stem) {
        return g("negative") + stem;
    }

    // --- numbers ---

    /** A count in twelves, as one word: gross, dozens, ones (59 = kavgurlom, four dozen and eleven). */
    public String number(int n) {
        if (n == 0) return g("zero");
        List<Object> digits = list(grammar.get("digits"));
        StringBuilder out = new StringBuilder();
        int grossOfGross = 144 * 144;
        if (n >= grossOfGross) {   // a gross of gross and more: say the gross count as a number of its own
            out.append(number(n / grossOfGross)).append(g("gross")).append(g("gross"));
            n %= grossOfGross;
        }
        int[] sizes = {144, 12};
        String[] words = {g("gross"), g("dozen")};
        for (int i = 0; i < sizes.length; i++) {
            int k = n / sizes[i];
            n %= sizes[i];
            if (k != 0) out.append(k == 1 ? "" : number(k)).append(words[i]);
        }
        if (n != 0) out.append((String) digits.get(n));
        return out.toString();
    }

    public String ordinal(int n) {
        return affix(number(n), g("ordinal", "ta"));
    }

    /** 'two hundred', 'fifty nine', '59' to a figure; null if they aren't a number. */
    static Integer englishNumber(List<String> words) {
        if (words.size() == 1 && isDigits(words.get(0))) return Integer.parseInt(words.get(0));
        int total = 0;
        int cur = 0;
        for (String word : words) {
            String w = word.toLowerCase(Locale.ROOT);
            if (w.equals("and") || w.equals("a")) continue;
            Integer v = NUMBER_WORDS.get(w);
            if (v == null) return null;
            if (w.equals("dozen") || w.equals("score")) {   // two dozen is 24: a count of them
                cur = Math.max(cur, 1) * v;
            } else if (v == 100 || v == 1000) {
                cur = Math.max(cur, 1) * v;
                if (v == 1000) {
                    total += cur;
                    cur = 0;
                }
            } else {
                cur += v;
            }
        }
        return total + cur;
    }

    static boolean isDigits(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) if (!Character.isDigit(s.charAt(i))) return false;
        return true;
    }

    // --- words ---

    /** Every word the tongue uses: the lexicon's (case endings apart) and the coined ones. */
    public Set<String> allWords() {
        Set<String> out = new HashSet<>(coined.values());
        Set<String> cases = new HashSet<>(lex("cases").values());
        for (Map<String, String> section : lexicon.values()) {
            for (String v : section.values()) if (!cases.contains(v)) out.add(v);
        }
        return out;
    }

    /**
     * A word for one the lexicon lacks, from Urun's sounds: always the same for the same word, never one the lexicon
     * already uses.
     */
    public String coin(String lemma) {
        lemma = lemma.toLowerCase(Locale.ROOT);
        String known = coined.get(lemma);
        if (known != null) return known;
        Set<String> taken = allWords();
        Map<String, Object> s = map(data.get("sounds"));
        Map<String, Object> onsets = map(s.get("onsets"));
        Map<String, Object> nuclei = map(s.get("nuclei"));
        Map<String, Object> codas = map(s.get("codas"));
        double onset = ((Number) s.get("onset_chance")).doubleValue();
        double coda = ((Number) s.get("coda_chance")).doubleValue();
        double finalCoda = ((Number) s.get("final_coda_chance")).doubleValue();
        int syll = lemma.length() <= 3 ? 1 : lemma.length() <= 7 ? 2 : 3;
        for (int attempt = 0; attempt < 32; attempt++) {
            Rng rng = new Rng("urun/" + lemma + "/" + attempt);
            StringBuilder w = new StringBuilder();
            for (int i = 0; i < syll; i++) {
                boolean last = i == syll - 1;
                boolean takes;
                if (i == 0) {
                    takes = rng.chance(onset);
                } else {
                    takes = w.length() == 0 || VOWELS.indexOf(w.charAt(w.length() - 1)) >= 0 || rng.chance(onset);
                }
                if (takes) w.append(rng.pick(onsets));
                w.append(rng.pick(nuclei));
                if (rng.chance(last ? finalCoda : coda)) w.append(rng.pick(codas));
            }
            String word = w.toString().replaceAll("(.)\\1\\1+", "$1$1");
            if (word.length() >= 2 && !taken.contains(word)) {
                coined.put(lemma, word);
                return word;
            }
        }
        throw new IllegalArgumentException("could not coin a word for '" + lemma + "'");
    }

    /** A small seeded generator (FNV-1a then xorshift), so a coined word is the same on every machine. */
    private static final class Rng {
        private long s;

        Rng(String seed) {
            long h = 0xcbf29ce484222325L;
            for (byte c : seed.getBytes(StandardCharsets.UTF_8)) h = (h ^ (c & 0xFF)) * 0x100000001b3L;
            s = h == 0 ? 1 : h;
        }

        double next() {
            long x = s;
            x ^= x << 13;
            x ^= x >>> 7;
            x ^= x << 17;
            s = x;
            return (x >>> 11) / (double) (1L << 53);
        }

        boolean chance(double p) {
            return next() < p;
        }

        String pick(Map<String, Object> weights) {
            double total = 0;
            for (Object v : weights.values()) total += ((Number) v).doubleValue();
            double r = next() * total;
            String lastKey = null;
            for (Map.Entry<String, Object> e : weights.entrySet()) {
                r -= ((Number) e.getValue()).doubleValue();
                if (r < 0) return e.getKey();
                lastKey = e.getKey();
            }
            return lastKey;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) {
        return (Map<String, Object>) o;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object o) {
        return (List<Object>) o;
    }

    private static Map<String, String> pairs(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return Map.copyOf(m);
    }

    private static Map<String, Integer> numbers(Object... kv) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (Integer) kv[i + 1]);
        return Map.copyOf(m);
    }
}
