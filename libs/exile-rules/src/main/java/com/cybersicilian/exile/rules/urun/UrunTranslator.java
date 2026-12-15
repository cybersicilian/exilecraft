package com.cybersicilian.exile.rules.urun;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * English into Urun (docs/urun.md): each sentence is cut into clauses, each clause into its subject, verb and the
 * phrases round them, and set down in Urun's order: subject, places, object, verb (SOV), case endings on the last
 * word of each phrase, adjectives after their noun, numbers in twelves before it.
 *
 * <p>A port of {@code tools/urun/grammar.py}, kept to it line for line so both write the same Urun (#3462);
 * {@code UrunTest} holds it to the Python's own vectors. The parser is made for plain written sentences, the pack's
 * voice. Every word out carries its gloss ({@code oak-PL-ACC}) and its English lemma, which the game uses to show the
 * words a reader knows.
 */
public final class UrunTranslator {
    private static final Set<String> BE = Set.of("am", "is", "are", "was", "were", "be", "been", "being");
    private static final Set<String> HAVE = Set.of("has", "have", "had");
    private static final Set<String> DO = Set.of("do", "does", "did");
    private static final Set<String> FUTURE = Set.of("will", "shall", "would");
    private static final Map<String, String> MODAL = Map.of("can", "pa", "could", "pa", "must", "tel",
            "should", "tel", "may", "pa", "might", "pa");
    private static final Set<String> NEG = Set.of("not", "never", "n't");
    private static final Set<String> ARTICLES = Set.of("the", "a", "an");
    private static final Set<String> REPORT = Set.of("say", "tell", "know", "think", "hope", "fear", "remember",
            "forget", "hear", "learn", "write", "dream");
    private static final Set<String> TIME = Set.of("year", "day", "night", "spring", "summer", "autumn", "winter",
            "morning", "evening", "dawn", "dusk", "season", "month", "time");
    private static final Set<String> OWNERS = Set.of("my", "his", "her", "their", "our", "your", "its");
    private static final Set<String> LEADS = Set.of("if", "when", "because", "while", "until", "before", "after",
            "since", "though", "although", "so", "then");
    private static final Pattern TOKEN = Pattern.compile(
            "\u0001\\d+\u0001|[A-Za-z]+(?:'[A-Za-z]+)?|\\d+|[^\\sA-Za-z\\d]", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern SENTENCES = Pattern.compile("(?<=[.!?;:])\\s+|\\n+",
            Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern WORDLIKE = Pattern.compile("[A-Za-z\\d]", Pattern.UNICODE_CHARACTER_CLASS);

    /** One word of Urun: how it is written, its gloss, and the English word it stands for ("" for punctuation). */
    public static final class Tok {
        private String urun;
        private String gloss;
        private final String lemma;

        Tok(String urun, String gloss, String lemma) {
            this.urun = urun;
            this.gloss = gloss;
            this.lemma = lemma;
        }

        Tok(String urun) {
            this(urun, "", "");
        }

        public String urun() {
            return urun;
        }

        public String gloss() {
            return gloss;
        }

        public String lemma() {
            return lemma;
        }
    }

    /** An English word as the parser sees it. */
    private static final class Word {
        final String text;          // as written
        final String low;
        String lemma;
        Set<String> pos = new HashSet<>();     // noun verb adj adv pron det num name prep conj aux art punct
        Set<String> feats = new HashSet<>();   // past part ing pl gen cmp sup 3s ord ly
        Integer value;
        String name;                // an Urun name standing for a phrase

        Word(String text, String low, String lemma, String... pos) {
            this.text = text;
            this.low = low;
            this.lemma = lemma;
            this.pos.addAll(List.of(pos));
        }

        boolean is(String... tags) {
            for (String t : tags) if (pos.contains(t)) return true;
            return false;
        }

        boolean has(String... fs) {
            for (String f : fs) if (feats.contains(f)) return true;
            return false;
        }
    }

    private record Chunk(String kind, String prep, List<Word> phrase) {
    }

    private record Part(Word conj, List<Word> words) {
    }

    private record Name(String urun, String english) {
    }

    private final Urun u;
    private final Set<String> unknown = new HashSet<>();

    public UrunTranslator(Urun urun) {
        this.u = urun;
    }

    /** The lemmas met so far that the lexicon lacks (their words were coined). */
    public Set<String> unknown() {
        return unknown;
    }

    // --- rendering ---

    /** The Urun as a line of text. */
    public static String render(List<Tok> toks) {
        StringBuilder out = new StringBuilder();
        for (Tok t : toks) {
            String text = t.urun;
            if (out.length() > 0 && !text.isEmpty() && !closes(text)) out.append(' ');
            out.append(text);
        }
        return out.toString();
    }

    /**
     * The form lore pages hold: each word with the word of ours it stands for ({@code rukut|oak}), names bare, spaces
     * inside one word as underscores. The game's Tongue shows a reader the words they know.
     */
    public static String inline(List<Tok> toks) {
        StringBuilder out = new StringBuilder();
        for (Tok t : toks) {
            String text = t.urun.replace(' ', '_') + (t.lemma.isEmpty() ? "" : "|" + t.lemma.replace(' ', '_'));
            if (out.length() > 0 && !closes(t.urun)) out.append(' ');
            out.append(text);
        }
        return out.toString();
    }

    private static boolean closes(String text) {
        return text.length() == 1 && ".,;:!?)”'".indexOf(text.charAt(0)) >= 0;
    }

    // --- words ---

    private Word classify(String text, boolean first) {
        String low = text.toLowerCase(Locale.ROOT);
        Word w = new Word(text, low, low);
        if (Urun.isDigits(low)) {
            w.pos.add("num");
            w.value = Integer.parseInt(low);
            return w;
        }
        if (Urun.NUMBER_WORDS.containsKey(low)) {
            w.pos = new HashSet<>(Set.of("num"));
            w.value = Urun.NUMBER_WORDS.get(low);
        }
        if (Urun.ORDINAL_WORDS.containsKey(low)) {
            w.pos.add("adj");
            w.feats.add("ord");
            w.value = Urun.ORDINAL_WORDS.get(low);
        }
        if (ARTICLES.contains(low)) w.pos.add("art");
        String[][] closed = {{"pronouns", "pron"}, {"determiners", "det"}, {"conjunctions", "conj"},
                {"postpositions", "prep"}, {"cases", "prep"}, {"adverbs", "adv"}};
        for (String[] c : closed) if (u.lex(c[0]).containsKey(low)) w.pos.add(c[1]);
        if (auxiliary(low) || NEG.contains(low)) w.pos.add("aux");
        if (Urun.IRREGULAR_PAST.containsKey(low)) {
            w.pos.add("verb");
            w.lemma = Urun.IRREGULAR_PAST.get(low);
            w.feats.add("past");
            w.feats.add("part");
        }
        if (Urun.IRREGULAR_PART.containsKey(low)) {
            w.pos.add("verb");
            w.lemma = Urun.IRREGULAR_PART.get(low);
            w.feats.add("part");
        }
        String[][] open = {{"nouns", "noun"}, {"verbs", "verb"}, {"adjectives", "adj"}};
        for (String[] c : open) if (u.lex(c[0]).containsKey(low)) w.pos.add(c[1]);
        Set<String> besidesAux = new HashSet<>(w.pos);
        besidesAux.remove("aux");
        if (besidesAux.isEmpty() || (Set.of("noun", "verb", "adj").containsAll(w.pos) && !w.pos.contains("verb"))) {
            inflected(w);
        }
        boolean upper = Character.isUpperCase(text.charAt(0));
        if (w.pos.isEmpty()) {
            if (upper && !(first && u.coined().containsKey(low))) {   // a coined word may open a sentence
                w.pos.add("name");
                if (low.endsWith("'s") || low.endsWith("s'")) w.feats.add("gen");   // "Einhar's oak": Einharun ruk
                unknown.remove(low);
                return w;
            } else if (low.endsWith("ly")) {
                w.pos.add("adv");
                w.lemma = low.substring(0, low.length() - 2);
            } else if (low.endsWith("ed")) {
                w.pos.add("verb");
                w.feats.add("past");
                w.feats.add("part");
                w.lemma = stripDoubled(low.substring(0, low.length() - 2));
            } else if (low.endsWith("ing")) {
                w.pos.add("verb");
                w.feats.add("ing");
                w.lemma = stripDoubled(low.substring(0, low.length() - 3));
            } else {
                w.pos.add("noun");
                if (low.endsWith("s") && !low.endsWith("ss") && low.length() > 3) {
                    w.lemma = low.substring(0, low.length() - 1);
                    w.feats.add("pl");
                }
            }
            unknown.add(w.lemma);
        }
        if (upper && !first && !w.pos.contains("name") && !w.pos.contains("pron") && !low.equals("i")) {
            boolean listed = u.lex("nouns").containsKey(low) || u.lex("verbs").containsKey(low)
                    || u.lex("adjectives").containsKey(low);
            if (!listed && w.lemma.equals(low)) {
                w.pos = new HashSet<>(Set.of("name"));
                w.feats = new HashSet<>();
                unknown.remove(low);
            }
        }
        return w;
    }

    private static boolean auxiliary(String low) {
        return BE.contains(low) || HAVE.contains(low) || DO.contains(low) || FUTURE.contains(low)
                || MODAL.containsKey(low);
    }

    /** be, have, will or a modal: what {@code _has_verb} and the end of a noun phrase look for (no "do"). */
    private static boolean helper(String low) {
        return BE.contains(low) || HAVE.contains(low) || FUTURE.contains(low) || MODAL.containsKey(low);
    }

    private record Try(String base, Set<String> feats, String tag) {
    }

    private void inflected(Word w) {
        String low = w.low;
        int n = low.length();
        List<Try> tries = new ArrayList<>();
        if (low.endsWith("'s")) tries.add(new Try(cut(low, 2), Set.of("gen"), "noun"));
        if (low.endsWith("ies")) {
            tries.add(new Try(cut(low, 3) + "y", Set.of("pl"), "noun"));
            tries.add(new Try(cut(low, 3) + "y", Set.of("3s"), "verb"));
        }
        if (low.endsWith("es")) {
            tries.add(new Try(cut(low, 2), Set.of("pl"), "noun"));
            tries.add(new Try(cut(low, 2), Set.of("3s"), "verb"));
        }
        if (low.endsWith("s") && !low.endsWith("ss")) {
            tries.add(new Try(cut(low, 1), Set.of("pl"), "noun"));
            tries.add(new Try(cut(low, 1), Set.of("3s"), "verb"));
        }
        if (low.endsWith("ied")) tries.add(new Try(cut(low, 3) + "y", Set.of("past", "part"), "verb"));
        if (low.endsWith("ed")) {
            for (int k : new int[]{2, 1, 3}) tries.add(new Try(cut(low, k), Set.of("past", "part"), "verb"));
            tries.add(new Try(cut(low, 1), Set.of("part"), "adj"));
        }
        if (low.endsWith("ing")) {
            tries.add(new Try(cut(low, 3), Set.of("ing"), "verb"));
            tries.add(new Try(cut(low, 3) + "e", Set.of("ing"), "verb"));
            tries.add(new Try(cut(low, 4), Set.of("ing"), "verb"));
        }
        if (low.endsWith("er")) {
            for (int k : new int[]{2, 1, 3}) tries.add(new Try(cut(low, k), Set.of("cmp"), "adj"));
        }
        if (low.endsWith("est")) {
            for (int k : new int[]{3, 2, 4}) tries.add(new Try(cut(low, k), Set.of("sup"), "adj"));
        }
        if (low.endsWith("ly")) {
            tries.add(new Try(cut(low, 2), Set.of("ly"), "adj"));
            tries.add(new Try(cut(low, 3) + "y", Set.of("ly"), "adj"));
        }
        for (Try t : tries) {
            String sec = t.tag.equals("noun") ? "nouns" : t.tag.equals("verb") ? "verbs" : "adjectives";
            boolean found = u.lex(sec).containsKey(t.base)
                    || (t.tag.equals("verb") && Urun.IRREGULAR_PAST.containsValue(t.base));
            if (!found) continue;
            if (t.tag.equals("adj") && t.feats.contains("ly")) {
                w.pos.add("adv");
            } else {
                w.pos.add(t.tag);
            }
            w.lemma = t.base;
            w.feats.addAll(t.feats);
            if (t.tag.equals("noun") && t.feats.contains("pl") && u.lex("verbs").containsKey(t.base)) {
                w.pos.add("verb");
                w.feats.add("3s");
            }
            return;
        }
    }

    /** {@code s} without its last {@code k} letters, as a Python slice gives it (empty when it is shorter). */
    private static String cut(String s, int k) {
        return s.length() <= k ? "" : s.substring(0, s.length() - k);
    }

    private static String stripDoubled(String base) {
        int n = base.length();
        return n > 2 && base.charAt(n - 1) == base.charAt(n - 2) ? base.substring(0, n - 1) : base;
    }

    private String root(Word w, String tag) {
        String sec = switch (tag) {
            case "noun" -> "nouns";
            case "verb" -> "verbs";
            case "adj" -> "adjectives";
            case "adv" -> "adverbs";
            case "pron" -> "pronouns";
            case "det" -> "determiners";
            default -> "postpositions";
        };
        String own = u.lex(sec).get(w.lemma);
        if (own != null) return own;
        for (String other : new String[]{"nouns", "verbs", "adjectives", "adverbs"}) {
            String v = u.lex(other).get(w.lemma);
            if (v != null) return v;
        }
        unknown.add(w.lemma);
        return u.coin(w.lemma);
    }

    // --- sentences ---

    /** English into Urun, word by word. */
    public List<Tok> translate(String text) {
        return translate(text, List.of());
    }

    /**
     * English into Urun. {@code proper} are names of the text's own (a place, a house) that stay as written, whole,
     * whatever words they are made of: "Bellmere Watch" is one name, not a watch.
     */
    public List<Tok> translate(String text, List<String> proper) {
        List<Name> names = new ArrayList<>();
        Map<String, String> table = new java.util.LinkedHashMap<>();
        for (String p : proper) table.put(p, p);
        table.putAll(u.names());
        List<String> keys = new ArrayList<>(table.keySet());
        keys.sort(Comparator.comparingInt(String::length).reversed());
        if (!keys.isEmpty()) {
            StringBuilder alt = new StringBuilder();
            for (String k : keys) {
                if (alt.length() > 0) alt.append('|');
                alt.append("\\b").append(Pattern.quote(k)).append("\\b");
            }
            Matcher m = Pattern.compile(alt.toString(), Pattern.UNICODE_CHARACTER_CLASS).matcher(text);
            StringBuilder held = new StringBuilder();
            while (m.find()) {
                String english = m.group();
                if (proper.contains(english) && !u.names().containsKey(english)) {
                    names.add(new Name(english, english));   // its own name, whole
                } else {
                    if (english.startsWith("the ")) english = english.substring(4);
                    if (english.startsWith("The ")) english = english.substring(4);
                    names.add(new Name(table.get(m.group()), english));
                }
                m.appendReplacement(held, Matcher.quoteReplacement("\u0001" + (names.size() - 1) + "\u0001"));
            }
            m.appendTail(held);
            text = held.toString();
        }
        List<Tok> out = new ArrayList<>();
        for (String sentence : SENTENCES.split(text.strip())) {
            if (!sentence.strip().isEmpty()) out.addAll(sentence(sentence.strip(), names));
        }
        return out;
    }

    private List<Tok> sentence(String s, List<Name> names) {
        List<String> raw = new ArrayList<>();
        Matcher m = TOKEN.matcher(s);
        while (m.find()) raw.add(m.group());
        String end = !raw.isEmpty() && raw.get(raw.size() - 1).length() == 1
                && ".!?;:".contains(raw.get(raw.size() - 1)) ? raw.get(raw.size() - 1) : "";
        if (!end.isEmpty()) raw = raw.subList(0, raw.size() - 1);
        List<Word> words = new ArrayList<>();
        for (int i = 0; i < raw.size(); i++) {
            String t = raw.get(i);
            if (t.startsWith("\u0001")) {
                Name name = names.get(Integer.parseInt(t.replace("\u0001", "")));
                Word w = new Word(name.english, t, name.english, "name");
                w.name = name.urun;
                words.add(w);
            } else if (WORDLIKE.matcher(t).lookingAt()) {
                String prev = i > 0 ? raw.get(i - 1) : "";
                words.add(classify(t, i == 0 || "\"“(—-".contains(prev)));
            } else {
                words.add(new Word(t, t, "", "punct"));
            }
        }
        words = joinNumbers(words);
        List<Word> kept = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) {
            Word w = words.get(i);
            if (w.low.equals(",") && i + 1 < words.size() && words.get(i + 1).is("conj")) continue;
            kept.add(w);
        }
        List<Word> called = new ArrayList<>();
        words = vocative(kept, called);
        List<Tok> out = new ArrayList<>();
        for (Part p : clauses(words)) {
            if (p.conj != null) {
                out.add(new Tok(u.lex("conjunctions").get(p.conj.low), p.conj.low.toUpperCase(Locale.ROOT),
                        p.conj.low));
            }
            out.addAll(clause(p.words, end.equals("?")));
        }
        out.addAll(np(called, null));
        if (!out.isEmpty() && !out.get(0).urun.isEmpty()) {
            Tok head = out.get(0);
            head.urun = head.urun.substring(0, 1).toUpperCase(Locale.ROOT) + head.urun.substring(1);
        }
        if (!end.isEmpty()) out.add(new Tok(end));
        return out;
    }

    /**
     * The one spoken to ("Keep safe, daddy." / "Daddy, keep safe."): set off by a comma, nouns or a name with no verb
     * or preposition, beside a clause that has one. Urun says it bare, with no comma, after the verb, last. Returns
     * the clause and fills {@code called}.
     */
    private List<Word> vocative(List<Word> words, List<Word> called) {
        List<Integer> commas = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) if (words.get(i).low.equals(",")) commas.add(i);
        if (commas.isEmpty()) return words;
        int last = commas.get(commas.size() - 1);
        int firstComma = commas.get(0);
        List<Word> after = words.subList(last + 1, words.size());
        if (isCalled(after) && hasVerb(words.subList(0, last))) {
            called.addAll(after);
            return new ArrayList<>(words.subList(0, last));
        }
        List<Word> before = words.subList(0, firstComma);
        List<Word> rest = words.subList(firstComma + 1, words.size());
        if (isCalled(before) && verbIndex(rest) == 0) {
            called.addAll(before);
            return new ArrayList<>(rest);
        }
        return words;
    }

    private boolean isCalled(List<Word> ws) {
        if (ws.isEmpty() || ws.size() > 3 || hasVerb(ws)) return false;
        boolean any = false;
        for (Word w : ws) {
            if (w.is("noun", "name")) any = true;
            boolean fits = w.is("noun", "name", "adj") || w.has("gen") || w.low.equals("my") || w.low.equals("our");
            if (!fits) return false;
        }
        return any;
    }

    /** A number spelled in several words ("one hundred and forty-four", "two dozen") becomes one figure. */
    private List<Word> joinNumbers(List<Word> words) {
        List<Word> out = new ArrayList<>();
        int i = 0;
        while (i < words.size()) {
            Word w = words.get(i);
            if (!w.is("num") || !Urun.NUMBER_WORDS.containsKey(w.low)) {
                out.add(w);
                i++;
                continue;
            }
            List<String> run = new ArrayList<>(List.of(w.low));
            int j = i + 1;
            while (j < words.size()) {
                String nxt = words.get(j).low;
                if ((nxt.equals("and") || nxt.equals("-")) && j + 1 < words.size()
                        && continues(run, words.get(j + 1).low)) {
                    j++;   // the joining word: "hundred and four", "forty-four"
                    continue;
                }
                if (!continues(run, nxt)) break;
                run.add(nxt);
                j++;
            }
            String joined = String.join(" ", run);
            Word num = new Word(joined, joined, joined, "num");
            num.value = Urun.englishNumber(run);
            out.add(num);
            i = j;
        }
        return out;
    }

    /**
     * Whether {@code word} goes on with the number spelled so far: ones after a tens word, anything smaller after a
     * multiplier, a multiplier after a count (and thousand after hundred).
     */
    private static boolean continues(List<String> run, String word) {
        Integer v = Urun.NUMBER_WORDS.get(word);
        if (v == null) return false;
        String last = run.get(run.size() - 1);
        if (Urun.MULTIPLIERS.contains(word)) {
            return !Urun.MULTIPLIERS.contains(last) || (last.equals("hundred") && word.equals("thousand"));
        }
        int lastValue = Urun.NUMBER_WORDS.get(last);
        if (Urun.MULTIPLIERS.contains(last)) return v < lastValue;
        return lastValue >= 20 && lastValue < 100 && lastValue % 10 == 0 && v >= 1 && v <= 9;
    }

    /**
     * Cuts at a conjunction or comma when both sides have a verb of their own; otherwise the 'and' joins nouns in one
     * phrase.
     */
    private List<Part> clauses(List<Word> words) {
        List<Integer> cuts = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < words.size(); i++) {
            Word w = words.get(i);
            boolean joins = w.is("conj") && !Set.of("that", "who", "which", "where").contains(w.low);
            if ((joins || w.low.equals(",")) && hasVerb(words.subList(start, i))
                    && hasVerb(words.subList(i + 1, words.size()))) {
                cuts.add(i);
                start = i + 1;
            }
        }
        List<Part> out = new ArrayList<>();
        List<Integer> ends = new ArrayList<>(cuts);
        ends.add(words.size());
        start = 0;
        Word conj = null;
        for (int c : ends) {
            List<Word> part = new ArrayList<>();
            boolean strip = c != words.size() || !cuts.isEmpty();
            for (Word w : words.subList(Math.min(start, c), c)) if (!strip || !w.low.equals(",")) part.add(w);
            while (!part.isEmpty() && part.get(0).low.equals(",")) part.remove(0);
            while (!part.isEmpty() && part.get(part.size() - 1).low.equals(",")) part.remove(part.size() - 1);
            if (!part.isEmpty()) out.add(new Part(conj, part));
            if (c < words.size()) {
                conj = words.get(c).low.equals(",") ? null : words.get(c);
                if (conj != null && !u.lex("conjunctions").containsKey(conj.low)) conj = null;
            }
            start = c + 1;
        }
        return out;
    }

    private boolean hasVerb(List<Word> ws) {
        for (Word w : ws) {
            if (w.is("verb") && !w.is("noun")) return true;
            if (w.is("verb") && w.has("past", "3s")) return true;
            if (helper(w.low)) return true;
        }
        return false;
    }

    // --- one clause ---

    private List<Tok> clause(List<Word> ws, boolean question) {
        if (!ws.isEmpty() && ws.get(0).is("conj") && LEADS.contains(ws.get(0).low)) {
            String low = ws.get(0).low;
            List<Tok> lead = new ArrayList<>();
            lead.add(new Tok(u.lex("conjunctions").get(low), low.toUpperCase(Locale.ROOT), low));
            lead.addAll(clause(ws.subList(1, ws.size()), question));
            return lead;
        }
        int vi = verbIndex(ws);
        if (vi < 0) return phrases(ws);   // no verb: a heading, a name, a line on a stone
        List<Word> head = ws.subList(0, vi);
        List<Word> rest = ws.subList(vi, ws.size());
        List<Word> group = new ArrayList<>();
        int k = 0;
        while (k < rest.size()) {
            Word r = rest.get(k);
            boolean aux = auxiliary(r.low) || NEG.contains(r.low);
            boolean between = r.is("adv") && k + 1 < rest.size() && rest.get(k + 1).is("verb") && !group.isEmpty();
            if (!aux && !between) break;
            group.add(r);
            k++;
        }
        Word main = null;
        if (k < rest.size() && rest.get(k).is("verb")) {
            Word cand = rest.get(k);
            boolean adjective = !group.isEmpty() && BE.contains(group.get(group.size() - 1).low) && cand.is("adj")
                    && !cand.has("part");
            if (!adjective) {
                main = cand;
                k++;
            }
        }
        List<Word> tail = rest.subList(k, rest.size());
        // questions put the auxiliary before the subject: "did he plant it?"
        if (question && head.isEmpty() && !group.isEmpty() && !tail.isEmpty()) {
            int subEnd = verbIndex(tail);
            if (subEnd > 0) {
                head = tail.subList(0, subEnd);
                main = tail.get(subEnd);
                tail = tail.subList(subEnd + 1, tail.size());
            }
        }
        Set<String> lows = new HashSet<>();
        for (Word w : group) lows.add(w.low);
        boolean anyBe = meets(lows, BE);
        boolean anyHave = meets(lows, HAVE);
        boolean future = meets(lows, FUTURE);
        boolean past = meets(lows, Set.of("was", "were", "had", "did"))
                || (main != null && main.has("past") && !anyBe && !anyHave && !future
                && !(head.isEmpty() && main.low.equals(main.lemma)));
        if (anyHave && main != null && main.has("part")) past = true;
        boolean neg = meets(lows, NEG);
        String modal = null;
        for (Word w : group) {
            if (MODAL.containsKey(w.low)) {
                modal = MODAL.get(w.low);
                break;
            }
        }
        boolean passive = anyBe && main != null && main.has("part") && !main.has("ing");
        boolean copula = main == null && anyBe;
        boolean onlyDoOrNot = true;
        for (String l : lows) if (!DO.contains(l) && !NEG.contains(l)) onlyDoOrNot = false;
        boolean imperative = head.isEmpty() && main != null && onlyDoOrNot && !question && !main.has("ing")
                && !main.has("3s") && (!main.has("past") || main.low.equals(main.lemma));

        int split = splitLead(head);
        List<Word> lead = head.subList(0, split);
        List<Word> subject = head.subList(split, head.size());
        if (subject.isEmpty() && !lead.isEmpty() && allHereOrThere(lead) && main != null && !tail.isEmpty()) {
            int end = npEnd(tail, 0);
            subject = tail.subList(0, end);
            tail = tail.subList(end, tail.size());
            imperative = false;
        }
        List<Tok> out = new ArrayList<>(phrases(lead));
        if (copula && subject.isEmpty() && lead.size() == 1 && lead.get(0).low.equals("there")) {
            out = new ArrayList<>();   // there was a hearth: no "there" in Urun
        }
        if (!subject.isEmpty() && !(subject.size() == 1 && subject.get(0).low.equals("there"))) {
            out.addAll(np(subject, null));
        }
        List<Chunk> chunks = chunks(tail, main != null && REPORT.contains(main.lemma));
        List<Chunk> objects = new ArrayList<>();
        for (Chunk c : chunks) {
            if (c.kind.equals("np")) {
                objects.add(c);
            } else {
                out.addAll(pp(c.kind, c.prep, c.phrase));
            }
        }
        if (copula) {
            for (Chunk c : objects) out.addAll(np(c.phrase, null));
            String marker = future ? u.g("future_copula") : past ? u.g("past_copula") : "";
            if (neg) {
                out.add(new Tok(u.negate(marker), "NEG-BE" + (past ? "-PAST" : future ? "-FUT" : ""), "not"));
            } else if (!marker.isEmpty()) {
                out.add(new Tok(marker, past ? "BE-PAST" : "BE-FUT", past ? "was" : "will"));
            }
        } else {
            if (objects.size() >= 2) {
                List<Word> to = objects.get(0).phrase;
                if (to.get(to.size() - 1).is("pron", "name")) {
                    out.addAll(np(to, "all"));
                    objects = objects.subList(1, objects.size());
                }
            }
            for (Chunk c : objects) {
                List<Word> phrase = c.phrase;
                Word headWord = phrase.get(phrase.size() - 1);
                for (int i = 1; i < phrase.size(); i++) {
                    if (phrase.get(i).low.equals("of")) {
                        headWord = phrase.get(i - 1);
                        break;
                    }
                }
                boolean when = TIME.contains(headWord.lemma);
                boolean state = true;   // went cold, grew tall
                for (Word w : phrase) if (!w.is("adj", "art")) state = false;
                out.addAll(np(phrase, when ? "loc" : passive || state ? null : "acc"));
            }
            if (main != null) out.addAll(verb(main, past, future, neg, passive, imperative));
            if (passive && (past || future)) {
                out.add(new Tok(past ? u.g("past_copula") : u.g("future_copula"), past ? "BE-PAST" : "BE-FUT",
                        past ? "was" : "will"));
            }
        }
        if (modal != null) {
            boolean can = modal.equals("pa");
            out.add(new Tok(modal, can ? "CAN" : "MUST", can ? "can" : "must"));
        }
        if (question) out.add(new Tok(u.g("question"), "Q", "ask"));
        return out;
    }

    private static boolean meets(Set<String> a, Set<String> b) {
        for (String x : a) if (b.contains(x)) return true;
        return false;
    }

    private static boolean allHereOrThere(List<Word> ws) {
        for (Word w : ws) if (!w.low.equals("here") && !w.low.equals("there")) return false;
        return true;
    }

    /** Where the clause's verb group starts, or -1 for a clause with no verb. */
    private int verbIndex(List<Word> ws) {
        for (int i = 0; i < ws.size(); i++) {
            Word w = ws.get(i);
            Word prev = i > 0 ? ws.get(i - 1) : null;
            if (auxiliary(w.low)) return i;
            if (!w.is("verb")) continue;
            if (prev != null && (prev.is("art", "det", "adj", "num") || prev.has("gen")
                    || (u.lex("pronouns").containsKey(prev.low) && OWNERS.contains(prev.low)))) {
                continue;
            }
            if (prev != null && prev.is("prep") && !prev.low.equals("to")) continue;
            if (w.is("noun") && !w.has("past", "3s") && i > 0 && !(prev != null && prev.is("pron", "name"))) continue;
            if (w.has("ing") && i == 0) continue;
            return i;
        }
        return -1;
    }

    /** Leading phrases ('In year 59,' 'Then') stay in front; the subject is what follows them. Returns the cut. */
    private int splitLead(List<Word> head) {
        int i = 0;
        while (i < head.size()) {
            Word w = head.get(i);
            if (w.is("prep") && !w.is("pron")) {
                int j = i + 1;
                while (j < head.size()) {
                    Word h = head.get(j);
                    if (h.low.equals(",")) break;
                    if (h.is("prep") && !h.low.equals("of")) break;
                    if (j > i + 1 && h.is("pron", "name", "art") && head.get(j - 1).is("noun", "num", "name")) break;
                    j++;
                }
                i = j;
            } else if (w.low.equals(",")) {
                i++;
            } else if (w.is("adv") && !w.is("noun", "pron", "name", "det")) {
                i++;
            } else {
                break;
            }
        }
        return i;
    }

    /** After the verb: noun phrases, preposition phrases, adverbs and 'to' + verb, in order. */
    private List<Chunk> chunks(List<Word> ws, boolean report) {
        List<Chunk> chunks = new ArrayList<>();
        int i = 0;
        while (i < ws.size()) {
            Word w = ws.get(i);
            if (w.low.equals(",")) {
                i++;
                continue;
            }
            if (w.low.equals("that") && hasVerb(ws.subList(i + 1, ws.size()))) {
                chunks.add(new Chunk("sub", null, ws.subList(i + 1, ws.size())));
                break;
            }
            if (w.low.equals("to") && i + 1 < ws.size() && ws.get(i + 1).is("verb") && !ws.get(i + 1).is("noun")) {
                chunks.add(new Chunk("inf", null, ws.subList(i + 1, ws.size())));
                break;
            }
            boolean afterArt = i > 0 && ws.get(i - 1).is("art", "det");
            boolean bareAdverb = w.is("adv") && (i + 1 >= ws.size() || ws.get(i + 1).is("prep", "punct"));
            if (w.is("prep") && !afterArt && !w.is("pron") && !w.low.equals("of") && !bareAdverb) {
                String prep = w.low;
                if (w.low.equals("out") && i + 1 < ws.size() && ws.get(i + 1).low.equals("of")) i++;
                int j = npEnd(ws, i + 1);
                chunks.add(new Chunk("pp", prep, ws.subList(Math.min(i + 1, j), j)));
                i = j;
            } else if (w.is("adv") && !w.is("noun", "adj", "pron", "det")) {
                chunks.add(new Chunk("adv", null, List.of(w)));
                i++;
            } else if (w.is("verb") && w.has("ing")) {
                chunks.add(new Chunk("inf", null, ws.subList(i, ws.size())));
                break;
            } else {
                int j = Math.max(npEnd(ws, i), i + 1);
                if (report && j < ws.size()) {
                    Word next = ws.get(j);
                    if (helper(next.low) || (next.is("verb") && next.has("past", "3s") && !next.is("noun"))) {
                        chunks.add(new Chunk("sub", null, ws.subList(i, ws.size())));   // what was said, without "that"
                        break;
                    }
                }
                chunks.add(new Chunk("np", null, ws.subList(i, j)));
                i = j;
            }
        }
        return chunks;
    }

    private int npEnd(List<Word> ws, int i) {
        int j = i;
        boolean seenHead = false;
        while (j < ws.size()) {
            Word w = ws.get(j);
            Word prev = j > 0 ? ws.get(j - 1) : null;
            Word next = j + 1 < ws.size() ? ws.get(j + 1) : null;
            if (w.low.equals("of") && seenHead) {
                j++;
                seenHead = false;
                continue;
            }
            if (w.low.equals("and") && seenHead && next != null && !hasVerb(List.of(next))) {
                j++;
                seenHead = false;
                continue;
            }
            boolean leads = next != null && next.is("art", "det", "noun", "name", "num");
            if (w.is("prep") && !w.is("pron") && (!w.is("adv") || leads) && !(prev != null && prev.is("art", "det"))) {
                break;
            }
            if (w.low.equals(",") && seenHead && next != null && !hasVerb(List.of(next)) && !next.is("prep", "conj")) {
                j++;
                seenHead = false;
                continue;
            }
            if (w.is("conj", "punct") && !w.low.equals("that") && !w.low.equals("this")) break;
            if (seenHead && helper(w.low)) break;
            if (seenHead && w.is("num") && TIME.contains(prev.lemma)) {   // year 59
                j++;
                continue;
            }
            if (seenHead && w.is("art", "det", "num") && !w.low.equals("all") && !w.low.equals("both")) break;
            if (seenHead && w.is("adv") && !w.is("noun", "adj", "pron", "det", "prep")) break;
            if (seenHead && w.is("noun", "name", "pron") && !prev.is("adj", "num", "art", "det") && !prev.has("gen")
                    && !OWNERS.contains(prev.low)) {
                if (!(w.is("noun") && prev.is("noun"))) break;   // a compound stays whole: oak frame
            }
            if (seenHead && w.is("verb") && !w.is("noun", "adj")) break;
            if (w.is("noun", "name", "pron") || w.has("part")) seenHead = true;
            j++;
        }
        return j;
    }

    private List<Tok> pp(String kind, String prep, List<Word> phrase) {
        if (kind.equals("adv")) {
            List<Tok> out = new ArrayList<>();
            for (Word w : phrase) out.addAll(word(w, null, false));
            return out;
        }
        if (kind.equals("inf")) return infinitive(phrase);
        if (kind.equals("sub")) {   // what was said or known: the clause, then ya
            List<Tok> out = new ArrayList<>(clause(phrase, false));
            out.add(new Tok(u.lex("conjunctions").get("that"), "THAT", "that"));
            return out;
        }
        String c = u.lex("cases").get(prep);
        if ("by".equals(prep) && !phrase.isEmpty()) c = "ins";
        if (c != null && !c.isEmpty()) return np(phrase, c);
        String post = u.lex("postpositions").get(prep);
        List<Tok> out = new ArrayList<>(np(phrase, null));
        if (post != null && !post.isEmpty()) out.add(new Tok(post, prep.toUpperCase(Locale.ROOT), prep));
        return out;
    }

    private List<Tok> infinitive(List<Word> ws) {
        Word verb = ws.get(0);
        List<Tok> out = new ArrayList<>();
        for (Chunk c : chunks(ws.subList(1, ws.size()), false)) {
            out.addAll(c.kind.equals("np") ? np(c.phrase, "acc") : pp(c.kind, c.prep, c.phrase));
        }
        String stem = root(verb, "verb");
        out.add(new Tok(u.affix(stem, u.g("gerund")), verb.lemma + "-GER", verb.lemma));
        return out;
    }

    private List<Tok> verb(Word w, boolean past, boolean future, boolean neg, boolean passive, boolean imperative) {
        String stem = root(w, "verb");
        String gloss = w.lemma;
        if (neg) {
            stem = u.negate(stem);
            gloss = "NEG-" + gloss;
        }
        if (passive) return List.of(new Tok(u.affix(stem, u.g("participle")), gloss + "-PTCP", w.lemma));
        String end = imperative ? u.g("imperative") : past ? u.g("past") : future ? u.g("future") : "";
        String tag = imperative ? "IMP" : past ? "PAST" : future ? "FUT" : "";
        return List.of(new Tok(u.affix(stem, end), gloss + (tag.isEmpty() ? "" : "-" + tag), w.lemma));
    }

    // --- phrases ---

    private List<Tok> phrases(List<Word> ws) {
        List<Tok> out = new ArrayList<>();
        for (Chunk c : chunks(ws, false)) {
            out.addAll(c.kind.equals("np") ? np(c.phrase, null) : pp(c.kind, c.prep, c.phrase));
        }
        return out;
    }

    /**
     * A noun phrase in Urun order: owners (in the genitive), count, noun, adjectives, then this/that/all; the case
     * ending goes on the phrase's last word.
     */
    private List<Tok> np(List<Word> in, String c) {
        List<Word> noArticles = new ArrayList<>();
        for (Word w : in) if (!w.is("art")) noArticles.add(w);
        if (noArticles.isEmpty()) return new ArrayList<>();
        List<Word> ws = new ArrayList<>();
        for (int i = 0; i < noArticles.size(); i++) {
            Word w = noArticles.get(i);
            if (w.low.equals(",") && (i == 0 || i == noArticles.size() - 1)) continue;
            ws.add(w);
        }
        int n = ws.size();
        if (n == 0) return new ArrayList<>();
        for (int i = 0; i < n; i++) {   // apposition: each part takes the same case
            if (ws.get(i).low.equals(",")) return joined(np(ws.subList(0, i), c), null, np(ws.subList(i + 1, n), c));
        }
        // "X and Y" inside a phrase: each part, joined by e, the case on the last
        for (int i = 0; i < n; i++) {
            if (ws.get(i).low.equals("and") && i > 0 && i < n - 1) {
                return joined(np(ws.subList(0, i), null), new Tok(u.lex("conjunctions").get("and"), "AND", "and"),
                        np(ws.subList(i + 1, n), c));
            }
        }
        // "the frames of bells": the owner comes first, in the genitive
        for (int i = 0; i < n; i++) {
            if (ws.get(i).low.equals("of") && i > 0 && i < n - 1) {
                return joined(np(ws.subList(i + 1, n), "gen"), null, np(ws.subList(0, i), c));
            }
        }
        if (n >= 2 && ws.get(n - 1).is("num") && ws.get(n - 1).value != null && ws.get(n - 2).is("noun")) {
            Word num = ws.get(n - 1);
            List<Tok> out = new ArrayList<>();
            out.add(new Tok(u.ordinal(num.value), num.value + "-ORD", num.low));
            out.addAll(np(ws.subList(0, n - 1), c));
            return out;
        }
        List<Word> owners = new ArrayList<>();
        List<Word> count = new ArrayList<>();
        List<Word> nouns = new ArrayList<>();
        List<Word> adjs = new ArrayList<>();
        List<Word> after = new ArrayList<>();
        boolean plural = false;
        Map<String, String> pronouns = u.lex("pronouns");
        Word lastWord = ws.get(n - 1);
        for (Word w : ws) {
            boolean owner = pronouns.containsKey(w.low) && (OWNERS.contains(w.low) || w.low.equals("whose")) && n > 1;
            if (w.has("gen") || owner) {
                owners.add(w);
            } else if (w.is("num") && w.value != null) {
                count.add(w);
            } else if (w.is("det") || (Set.of("this", "that", "these", "those").contains(w.low) && n > 1)) {
                after.add(w);
                plural |= Set.of("these", "those", "many", "all", "few", "some").contains(w.low);
            } else if (w.is("adj") && w != lastWord && !w.is("pron")) {
                adjs.add(w);
            } else {
                nouns.add(w);
            }
        }
        List<Tok> toks = new ArrayList<>();
        for (Word o : owners) {
            if (pronouns.containsKey(o.low)) {
                toks.add(new Tok(pronouns.get(o.low), o.low.toUpperCase(Locale.ROOT), o.low));
            } else {
                toks.addAll(word(o, "gen", false));
            }
        }
        for (Word k : count) toks.add(new Tok(u.number(k.value), String.valueOf(k.value), k.low));
        for (int idx = 0; idx < nouns.size(); idx++) {
            Word noun = nouns.get(idx);
            boolean pl = (noun.has("pl") || plural) && count.isEmpty() && idx == nouns.size() - 1;
            toks.addAll(word(noun, null, pl));
        }
        for (Word a : adjs) toks.addAll(word(a, null, false));
        for (Word d : after) {
            toks.add(new Tok(d.is("det") ? root(d, "det") : pronouns.get(d.low), d.low.toUpperCase(Locale.ROOT),
                    d.low));
        }
        if (c != null && !toks.isEmpty()) {
            Tok last = toks.get(toks.size() - 1);
            last.urun = u.affix(last.urun, u.caseEnding(c));
            last.gloss += "-" + c.toUpperCase(Locale.ROOT);
        }
        return toks;
    }

    private static List<Tok> joined(List<Tok> a, Tok between, List<Tok> b) {
        List<Tok> out = new ArrayList<>(a);
        if (between != null) out.add(between);
        out.addAll(b);
        return out;
    }

    private List<Tok> word(Word w, String c, boolean plural) {
        String text;
        String gloss;
        String lemma = "";
        Map<String, String> adverbs = u.lex("adverbs");
        if (w.name != null && !w.name.isEmpty()) {
            text = w.name;
            gloss = w.name;
            lemma = w.name.equals(w.lemma) ? "" : w.lemma;
        } else if (w.is("name")) {
            text = w.text.endsWith("'s") ? w.text.substring(0, w.text.length() - 2) : w.text;
            gloss = text;
        } else if (w.is("pron")) {
            text = u.lex("pronouns").get(w.low);
            gloss = w.low.toUpperCase(Locale.ROOT);
        } else if (w.is("num") && w.value != null) {
            text = u.number(w.value);
            gloss = String.valueOf(w.value);
        } else if (w.has("ord")) {
            text = u.ordinal(w.value);
            gloss = w.value + "-ORD";
        } else if (w.is("adj") && (!w.has("part") || !w.is("noun"))
                && !(w.is("noun") && u.lex("nouns").containsKey(w.lemma))) {
            text = root(w, "adj");
            gloss = w.lemma;
            if (w.has("cmp")) {
                text = u.affix(text, u.g("comparative"));
                gloss += "-CMP";
            }
            if (w.has("sup")) {
                text = u.affix(text, u.g("superlative"));
                gloss += "-SUP";
            }
        } else if (w.is("adv") && !w.is("noun")) {
            boolean listed = adverbs.containsKey(w.lemma);
            text = listed ? adverbs.get(w.lemma) : u.affix(root(w, "adj"), u.g("adverb"));
            gloss = w.lemma + (listed ? "" : "-ADV");
        } else if (w.is("verb") && w.has("part") && !w.is("noun")) {
            text = u.affix(root(w, "verb"), u.g("participle"));
            gloss = w.lemma + "-PTCP";
        } else if (w.is("verb") && w.has("ing") && !w.is("noun")) {
            text = u.affix(root(w, "verb"), u.g("gerund"));
            gloss = w.lemma + "-GER";
        } else {
            text = root(w, "noun");
            gloss = w.lemma;
        }
        if (plural) {
            text = u.affix(text, u.g("plural"));
            gloss += "-PL";
        }
        if (c != null) {
            text = u.affix(text, u.caseEnding(c));
            gloss += "-" + c.toUpperCase(Locale.ROOT);
        }
        if (w.name == null || w.name.isEmpty()) lemma = w.is("name") ? "" : w.lemma;
        return new ArrayList<>(List.of(new Tok(text, gloss, lemma)));
    }
}
