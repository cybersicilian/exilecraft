package com.cybersicilian.exile.rules.names;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One people's way of naming (the "racial" layer): its parts, each a generator ({@code given_female},
 * {@code given_male}, {@code family}, {@code place}, {@code epithet}...), and its forms, weighted patterns of
 * {@code {part}} tokens ({@code "{given} {family}"}, {@code "{given} of {place}"}, {@code "{given} the {epithet}"}).
 * A form's first token is always the given name, so the first word of anyone's name is what they're called.
 */
public record Culture(String id, String title, Map<String, NameGen> parts, Map<String, Weighted<String>> forms) {
    /** Parts a mixed heritage takes from the kin culture rather than the own one. */
    public static final Set<String> KIN_PARTS = Set.of("family");
    static final String DEFAULT_FORM = "{given} {family}";
    private static final Pattern TOKEN = Pattern.compile("\\{([a-z_]+)}");
    private static final int TRIES = 12;

    public Culture {
        parts = Map.copyOf(parts);
        forms = Map.copyOf(forms);
    }

    /** True when the culture can draw the part, for anyone or for one sex. */
    public boolean has(String part) {
        return parts.containsKey(part) || parts.containsKey(part + Sex.FEMALE.suffix) || parts.containsKey(part + Sex.MALE.suffix);
    }

    /** The sounds this people speaks in: the first phonetic generator among its parts, without name endings. */
    public Optional<Phonetic> sounds() {
        return parts.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e -> phonetic(e.getValue()))
                .filter(Objects::nonNull).findFirst().map(Phonetic::speech);
    }

    private static Phonetic phonetic(NameGen g) {
        if (g instanceof Phonetic p) return p;
        if (g instanceof NameGen.Mix m) {
            for (NameGen one : m.of().items()) {
                Phonetic p = phonetic(one);
                if (p != null) return p;
            }
        }
        return null;
    }

    /** The generator for a part: the sex's own first ({@code given_female}), then the shared one. */
    NameGen gen(String part, Sex sex, RandomGenerator r) {
        if (sex != Sex.ANY && parts.containsKey(part + sex.suffix)) return parts.get(part + sex.suffix);
        if (parts.containsKey(part)) return parts.get(part);
        NameGen f = parts.get(part + Sex.FEMALE.suffix), m = parts.get(part + Sex.MALE.suffix);
        if (f != null && m != null) return r.nextBoolean() ? f : m;
        return f != null ? f : m;
    }

    /** A word of the part that reads as a name, or the last try when none did; empty when the culture lacks the part. */
    String word(String part, Draw d) {
        NameGen g = gen(part, d.sex(), d.rng());
        if (g == null) return "";
        String w = "";
        // Only the outermost word retries: a nested part (the given name in a patronym) is redrawn with its parent.
        for (int i = 0, tries = d.depth() <= 1 ? TRIES : 1; i < tries; i++) {
            w = g.draw(d).trim();
            if (d.spelling().ok(w)) return w;
        }
        return w;
    }

    /** A whole name in one of the named forms (the default form when the culture has none by that name). */
    String compose(String form, Draw d) {
        return fill(pattern(form, d.rng()), d);
    }

    /** One pattern of the named form, picked by weight (the default form when the culture has none by that name). */
    String pattern(String form, RandomGenerator r) {
        Weighted<String> patterns = forms.get(form);
        return patterns == null || patterns.isEmpty() ? DEFAULT_FORM : patterns.pick(r);
    }

    /** Fills each {part} token; a token used twice ({given} {given}) gets two different words. */
    static String fill(String pattern, Draw d) {
        Map<String, List<String>> used = new HashMap<>();
        Matcher m = TOKEN.matcher(pattern);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String token = m.group(1);
            List<String> before = used.computeIfAbsent(token, k -> new java.util.ArrayList<>());
            String w = d.part(token);
            for (int i = 0; i < 4 && before.contains(w) && !d.fixed().containsKey(token); i++) w = d.part(token);
            before.add(w);
            m.appendReplacement(out, Matcher.quoteReplacement(w));
        }
        m.appendTail(out);
        return out.toString().trim().replaceAll(" {2,}", " ");
    }
}
