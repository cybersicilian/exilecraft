package com.cybersicilian.exile.rules.names;

import com.cybersicilian.exile.rules.judge.Json;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A script the conlang tool generated (tools/conlang/font), read from its {@code script.json}: each unit's
 * {@code key} (what it writes) and {@code char}, the digraphs, affix signs, vowels, inherent vowel, kind, base,
 * figures and direction, whether an abjad is pointed, and for a logographic kind its {@link Logo}. {@link #spell} is a line-for-line port of
 * {@code structures.Script.spell}; the parity test holds the two to the same output on every example language.
 */
final class GeneratedScript implements Script {
    private final String font;
    private final String lineFont;
    private final String kind;
    private final List<String> digraphs;
    private final Map<String, String> table;
    private final List<String> affixes;
    private final Set<String> vowels;
    private final String inherent;
    private final String figures;
    private final boolean rtl;
    private final boolean points;   // a pointed abjad: every vowel a point ("k|a", or "·|a" on the carrier)
    private final Logo logo;   // null for the phonetic kinds

    private GeneratedScript(String font, String lineFont, String kind, List<String> digraphs, Map<String, String> table,
                            List<String> affixes, Set<String> vowels, String inherent, String figures, boolean rtl,
                            boolean points, Logo logo) {
        this.font = font;
        this.lineFont = lineFont;
        this.kind = kind;
        this.digraphs = digraphs;
        this.table = table;
        this.affixes = affixes;
        this.vowels = vowels;
        this.inherent = inherent;
        this.figures = figures;
        this.rtl = rtl;
        this.points = points;
        this.logo = logo;
    }

    static GeneratedScript parse(String text) {
        Map<String, Object> o = map(Json.parse(text), "script.json");
        Map<String, String> table = new HashMap<>();
        for (Object u : list(o.get("units"), "units")) {
            Map<String, Object> m = map(u, "a unit");
            table.put(str(m.get("key"), "a unit's key"), chr(m.get("char")));
        }
        List<String> affixes = new ArrayList<>(map(o.getOrDefault("affixes", Map.of()), "affixes").keySet());
        StringBuilder figures = new StringBuilder();
        for (Object f : list(o.get("figures"), "figures")) {
            figures.append(chr(f));
        }
        String font = str(o.get("font"), "font");
        String lineFont = font;
        for (Object f : list(o.getOrDefault("minecraft", List.of()), "minecraft")) {
            String id = str(map(f, "a Minecraft font").get("font"), "a Minecraft font's id");
            if (id.endsWith("_line")) lineFont = id;
        }
        List<String> digraphs = list(o.getOrDefault("digraphs", List.of()), "digraphs").stream()
                .map(d -> str(d, "a digraph")).toList();
        Set<String> vowels = Set.copyOf(list(o.get("vowels"), "vowels").stream().map(v -> str(v, "a vowel")).toList());
        Logo logo = o.containsKey("logo") ? Logo.parse(map(o.get("logo"), "logo")) : null;
        return new GeneratedScript(font, lineFont, str(o.get("kind"), "kind"), digraphs, Map.copyOf(table),
                List.copyOf(affixes), vowels, o.get("inherent_vowel") instanceof String s ? s : "", figures.toString(),
                "rtl".equals(o.get("direction")), Boolean.TRUE.equals(o.get("points")), logo);
    }

    @Override
    public String font() {
        return font;
    }

    @Override
    public String lineFont() {
        return lineFont;
    }

    @Override
    public String figure(long n) {
        return figure(BigInteger.valueOf(n));
    }

    private String figure(BigInteger n) {
        if (n.signum() < 0) return "-" + figure(n.negate());
        BigInteger b = BigInteger.valueOf(figures.length());
        StringBuilder digits = new StringBuilder();
        do {
            BigInteger[] qr = n.divideAndRemainder(b);
            digits.insert(0, figures.charAt(qr[1].intValue()));
            n = qr[0];
        } while (n.signum() > 0);
        return digits.toString();
    }

    /** Text in the language's romanisation to the font's characters (structures.Script.spell). */
    @Override
    public String spell(String text) {
        String s = text.toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            int j = i + 1;
            if (Character.isDigit(c)) {
                while (j < s.length() && Character.isDigit(s.charAt(j))) j++;
                StringBuilder ascii = new StringBuilder();
                for (int k = i; k < j; k++) ascii.append(Character.digit(s.charAt(k), 10));
                out.append(figure(new BigInteger(ascii.toString())));
            } else if (Character.isLetter(c)) {
                while (j < s.length() && Character.isLetter(s.charAt(j))) j++;
                out.append(word(s.substring(i, j)));
            } else {
                out.append(c);
            }
            i = j;
        }
        if (!rtl) return out.toString();
        String[] lines = out.toString().split("\n", -1);
        for (int k = 0; k < lines.length; k++) lines[k] = new StringBuilder(lines[k]).reverse().toString();
        return String.join("\n", lines);
    }

    private String word(String w) {
        String whole = table.containsKey("+" + w) ? table.get("+" + w) : table.get(w + "+");
        if (whole != null) return whole;
        return logo != null ? logo.write(this, w) : spelled(w);
    }

    String kind() {
        return kind;
    }

    /** The character of a unit, by what it writes ({@code =word}, {@code ~open}); null if the script has none. */
    String unit(String key) {
        return table.get(key);
    }

    /** An affix's sign ({@code -en}, {@code ma-}); null if it has none. */
    String sign(String affix) {
        return affixes.contains(affix) ? table.get(affix) : null;
    }

    /** A word by sound: its affixes' signs around its stem's letters (structures.Script._spelled). */
    String spelled(String w) {
        StringBuilder pre = new StringBuilder();
        List<String> post = new ArrayList<>();
        for (int n = 0; n < 3; n++) {
            String hit = null;
            for (String a : affixes) {
                String body = a.substring(0, a.length() - 1);
                if (a.endsWith("-") && w.startsWith(body) && w.length() - a.length() + 1 >= 2 && cuts(w).contains(body.length())) {
                    hit = a;
                    break;
                }
            }
            if (hit == null) break;
            pre.append(table.get(hit));
            w = w.substring(hit.length() - 1);
        }
        for (int n = 0; n < 3; n++) {
            String hit = null;
            for (String a : affixes) {
                String body = a.substring(1);
                if (a.startsWith("-") && w.endsWith(body) && w.length() - a.length() + 1 >= 2
                        && cuts(w).contains(w.length() - body.length())) {
                    hit = a;
                    break;
                }
            }
            if (hit == null) break;
            post.add(0, table.get(hit));
            w = w.substring(0, w.length() - (hit.length() - 1));
        }
        return pre + stem(w) + String.join("", post);
    }

    Set<Integer> cuts(String w) {
        Set<Integer> out = new HashSet<>();
        out.add(0);
        int i = 0;
        for (String seg : segments(w)) {
            i += seg.length();
            out.add(i);
        }
        return out;
    }

    List<String> segments(String w) {
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < w.length()) {
            String hit = null;
            for (String d : digraphs) {
                if (w.startsWith(d, i)) {
                    hit = d;
                    break;
                }
            }
            String seg = hit != null ? hit : w.substring(i, i + 1);
            out.add(seg);
            i += seg.length();
        }
        return out;
    }

    private String letter(String s) {
        return table.getOrDefault(s, s);
    }

    private boolean isVowel(String s) {
        return vowels.contains(s);
    }

    /** A stem's letters, in the kind its letters spell sounds in: a logographic script's phonetic kind. */
    String stem(String w) {
        List<String> segs = segments(w);
        StringBuilder out = new StringBuilder();
        String kind = logo != null ? logo.phonetic() : this.kind;
        if (kind.equals("block")) {
            Syllables sy = syllabify(segs);
            for (Syllable x : sy.syllables) {
                List<String> on = x.onset, co = x.coda;
                for (int k = 0; k < on.size() - 1; k++) out.append(letter(on.get(k)));
                String key = (on.isEmpty() ? "" : on.get(on.size() - 1)) + "|" + x.nucleus + "|" + (co.isEmpty() ? "" : co.get(0));
                if (table.containsKey(key)) {
                    out.append(table.get(key));
                    for (int k = 1; k < co.size(); k++) out.append(letter(co.get(k)));
                } else {
                    if (!on.isEmpty()) out.append(letter(on.get(on.size() - 1)));
                    out.append(letter(x.nucleus));
                    for (String c : co) out.append(letter(c));
                }
            }
            for (String r : sy.rest) out.append(letter(r));
            return out.toString();
        }
        for (int i = 0; i < segs.size(); i++) {
            String s = segs.get(i), nxt = i + 1 < segs.size() ? segs.get(i + 1) : "";
            switch (kind) {
                case "alphabet" -> out.append(letter(s));
                case "abjad" -> {
                    if (points) {   // a vowel's point on the consonant before it, else on a carrier (#2205)
                        if (isVowel(s)) {
                            out.append(table.getOrDefault("·|" + s, letter(s)));
                        } else if (!nxt.isEmpty() && isVowel(nxt) && table.containsKey(s + "|" + nxt)) {
                            out.append(table.get(s + "|" + nxt));
                            i++;
                        } else {
                            out.append(letter(s));
                        }
                    } else if (!isVowel(s)) out.append(letter(s));
                    else if (i == 0 || i == segs.size() - 1) out.append(table.get("·"));
                }
                default -> {
                    boolean abugida = kind.equals("abugida");
                    if (isVowel(s)) {
                        out.append(abugida ? letter(s) : table.getOrDefault("|" + s, s));
                    } else if (!nxt.isEmpty() && isVowel(nxt) && (abugida ? table.containsKey(s) : table.containsKey(s + "|" + nxt))) {
                        out.append(abugida && nxt.equals(inherent) ? letter(s) : table.get(s + "|" + nxt));
                        i++;
                    } else {
                        out.append(table.getOrDefault(s + "|", s));
                    }
                }
            }
        }
        return out.toString();
    }

    record Syllable(List<String> onset, String nucleus, List<String> coda) {}

    record Syllables(List<Syllable> syllables, List<String> rest) {}

    /** phonotactics.syllabify: a consonant between vowels starts the next syllable; the rest of a cluster closes. */
    Syllables syllabify(List<String> segs) {
        List<Integer> nuclei = new ArrayList<>();
        for (int i = 0; i < segs.size(); i++) if (isVowel(segs.get(i))) nuclei.add(i);
        if (nuclei.isEmpty()) return new Syllables(List.of(), segs);
        List<Syllable> out = new ArrayList<>();
        int start = 0;
        for (int k = 0; k < nuclei.size(); k++) {
            int n = nuclei.get(k);
            List<String> onset = segs.subList(start, n);
            int nxt = k + 1 < nuclei.size() ? nuclei.get(k + 1) : segs.size();
            List<String> between = segs.subList(n + 1, nxt);
            List<String> coda;
            if (k + 1 == nuclei.size()) {
                coda = between;
                start = nxt;
            } else {
                coda = between.isEmpty() ? List.of() : between.subList(0, between.size() - 1);
                start = nxt - (between.isEmpty() ? 0 : 1);
            }
            out.add(new Syllable(onset, segs.get(n), coda));
        }
        return new Syllables(out, List.of());
    }

    // --- reading script.json ------------------------------------------------------------------------------------
    static String chr(Object o) {
        String s = str(o, "a character");
        if (!s.startsWith("U+")) throw new IllegalArgumentException("script.json: " + s + " is not U+XXXX");
        return new String(Character.toChars(Integer.parseInt(s.substring(2), 16)));
    }

    static String str(Object o, String what) {
        if (o instanceof String s) return s;
        throw new IllegalArgumentException("script.json: " + what + " is not a string");
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Object o, String what) {
        if (o instanceof Map<?, ?> m) return (Map<String, Object>) m;
        throw new IllegalArgumentException("script.json: " + what + " is not an object");
    }

    static List<?> list(Object o, String what) {
        if (o instanceof List<?> l) return l;
        throw new IllegalArgumentException("script.json: " + what + " is not a list");
    }
}
