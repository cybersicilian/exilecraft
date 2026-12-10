package com.cybersicilian.exile.rules.names;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What a logographic or logosyllabic script adds to its {@link GeneratedScript}, read from script.json's {@code logo}:
 * the kind its letters spell sounds in, the names, the grammar's affix bodies in the order they are tried, and the
 * words spelled by sound that a determinative follows. {@link #write} is a line-for-line port of
 * {@code logograms.write} (tools/conlang/font/logograms.py). Its signs are units of the script: logograms keyed
 * {@code =word}, name marks {@code ~open}, {@code ~close} (logographic) and {@code ~name} (logosyllabic).
 */
record Logo(String phonetic, Set<String> names, List<String> prefixes, List<String> suffixes,
            Map<String, String> determined) {

    static Logo parse(Map<String, Object> o) {
        Map<String, String> determined = new HashMap<>();
        GeneratedScript.map(o.getOrDefault("determined", Map.of()), "logo.determined")
                .forEach((w, c) -> determined.put(w, GeneratedScript.chr(c)));
        return new Logo(GeneratedScript.str(o.get("phonetic"), "logo.phonetic"),
                Set.copyOf(strings(o.get("names"), "logo.names")), strings(o.get("prefixes"), "logo.prefixes"),
                strings(o.get("suffixes"), "logo.suffixes"), Map.copyOf(determined));
    }

    private static List<String> strings(Object o, String what) {
        return GeneratedScript.list(o == null ? List.of() : o, what).stream().map(x -> GeneratedScript.str(x, what)).toList();
    }

    /** One word: its logogram, a logogram with its endings, or spelled by sound (logograms.write). */
    String write(GeneratedScript s, String w) {
        if (names.contains(w)) return named(s, s.spelled(w));
        String whole = s.unit("=" + w);
        if (whole != null) return whole;
        Split split = split(s, w, r -> s.unit("=" + r) != null);
        if (split != null) {
            return affixes(s, split.pre, true) + s.unit("=" + split.root) + affixes(s, split.post, false);
        }
        String out = s.spelled(w);
        if (s.kind().equals("logographic")) return s.unit("~open") + out + s.unit("~close");
        String root = w;
        if (!determined.containsKey(w)) {
            Split d = split(s, w, determined::containsKey);
            root = d == null ? "" : d.root;
        }
        return out + determined.getOrDefault(root, "");
    }

    private static String named(GeneratedScript s, String out) {
        return s.kind().equals("logographic") ? s.unit("~open") + out + s.unit("~close") : out + s.unit("~name");
    }

    private record Split(List<String> pre, String root, List<String> post) {}

    /** w as grammar prefixes + a word {@code has} accepts + grammar suffixes, the longest such word first. */
    private Split split(GeneratedScript s, String w, Predicate<String> has) {
        List<Integer> cuts = new ArrayList<>(s.cuts(w));
        Collections.sort(cuts);
        Split best = null;
        for (int i : cuts) {
            List<String> pre = cover(w.substring(0, i), prefixes);
            if (pre == null) continue;
            for (int k = cuts.size() - 1; k >= 0; k--) {
                int j = cuts.get(k);
                if (j <= i || (best != null && j - i <= best.root.length())) continue;
                String root = w.substring(i, j);
                if (has.test(root)) {
                    List<String> post = cover(w.substring(j), suffixes);
                    if (post != null) best = new Split(pre, root, post);
                }
            }
        }
        return best;
    }

    /** rest as a run of affix bodies, tried in their order (longest first); null if it is not one. */
    static List<String> cover(String rest, List<String> bodies) {
        List<String> out = new ArrayList<>();
        return cover(rest, 0, bodies, out, new boolean[rest.length() + 1]) ? out : null;
    }

    /** Depth first in the bodies' order, as the Python; {@code dead[at]} marks a position no run can finish from. */
    private static boolean cover(String rest, int at, List<String> bodies, List<String> out, boolean[] dead) {
        if (at == rest.length()) return true;
        if (dead[at]) return false;
        for (String b : bodies) {
            if (rest.startsWith(b, at)) {
                out.add(b);
                if (cover(rest, at + b.length(), bodies, out, dead)) return true;
                out.remove(out.size() - 1);
            }
        }
        dead[at] = true;
        return false;
    }

    /** Endings beside a logogram: a signed one as its sign, a run of the rest spelled by sound. */
    private static String affixes(GeneratedScript s, List<String> parts, boolean prefix) {
        StringBuilder out = new StringBuilder();
        StringBuilder run = new StringBuilder();
        for (String p : parts) {
            String sign = s.sign(prefix ? p + "-" : "-" + p);
            if (sign != null) {
                out.append(s.stem(run.toString())).append(sign);
                run.setLength(0);
            } else {
                run.append(p);
            }
        }
        return out.append(s.stem(run.toString())).toString();
    }
}
