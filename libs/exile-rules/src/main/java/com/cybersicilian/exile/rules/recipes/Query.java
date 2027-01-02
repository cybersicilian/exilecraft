package com.cybersicilian.exile.rules.recipes;

import com.cybersicilian.exile.rules.text.Search;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * What a player typed over the Catalogue. Words narrow (every one must be found), {@code |} offers another choice,
 * {@code -word} leaves things out, {@code "two words"} keep together and {@code /…/} is a pattern. A word looks in a
 * thing's name and tooltip; {@code @word} looks in its mod, {@code #word} in its tags, {@code $word} in its tooltip
 * alone, and {@code &word} in the resource id. A pattern that cannot be read is taken as plain words,
 * so a half-typed one still finds things.
 */
public final class Query {
    /**
     * What a thing can be found by, as plain words ({@link Search#plain}). Asked only when the query needs it, since a
     * tooltip is slow to read.
     */
    public interface Words {
        String name();

        default String identifier() { return ""; }

        /** The mod's id and its name. */
        String mod();

        /** The thing's tags, one after another. */
        String tags();

        String tooltip();
    }

    private enum Where { ANY, MOD, TAG, TOOLTIP, ID }

    private record Term(Where where, boolean not, String text, Pattern pattern) {
        boolean finds(Words w) {
            boolean in = switch (where) {
                case ANY -> in(w.name()) || in(w.tooltip());
                case ID -> in(w.identifier());
                case MOD -> in(w.mod());
                case TAG -> in(w.tags());
                case TOOLTIP -> in(w.tooltip());
            };
            return in != not;
        }

        private boolean in(String words) {
            return pattern != null ? pattern.matcher(words).find() : words.contains(text);
        }
    }

    private final String typed;
    private final List<List<Term>> choices;

    private Query(String typed, List<List<Term>> choices) {
        this.typed = typed;
        this.choices = choices;
    }

    public static Query of(String typed) {
        List<List<Term>> choices = new ArrayList<>();
        List<Term> terms = new ArrayList<>();
        for (String word : words(typed)) {
            if (word.equals("|")) {
                choices.add(terms);
                terms = new ArrayList<>();
                continue;
            }
            Term t = term(word);
            if (t != null) terms.add(t);
        }
        choices.add(terms);
        choices.removeIf(List::isEmpty);
        return new Query(typed, choices);
    }

    /** Nothing to look for: everything is found. */
    public boolean empty() { return choices.isEmpty(); }

    public boolean finds(Words w) {
        return choices.isEmpty() || choices.stream().anyMatch(c -> c.stream().allMatch(t -> t.finds(w)));
    }

    @Override
    public boolean equals(Object o) { return o instanceof Query q && q.typed.equals(typed); }

    @Override
    public int hashCode() { return Objects.hash(typed); }

    /** Splits on spaces and bars, keeping what is in quotes or between slashes together. */
    private static List<String> words(String typed) {
        List<String> out = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        char until = 0;
        for (int i = 0; i < typed.length(); i++) {
            char ch = typed.charAt(i);
            if (until != 0) {
                word.append(ch);
                if (ch == until && (ch != '/' || typed.charAt(i - 1) != '\\')) until = 0;
            } else if ((ch == '"' || ch == '/') && prefix(word)) {
                word.append(ch);
                until = ch;
            } else if (Character.isWhitespace(ch) || ch == '|') {
                flush(out, word);
                if (ch == '|') out.add("|");
            } else {
                word.append(ch);
            }
        }
        flush(out, word);
        return out;
    }

    /** Only marks so far, so a quote or a slash here opens one rather than being part of a word. */
    private static boolean prefix(CharSequence word) { return word.chars().allMatch(c -> "-@#$&".indexOf(c) >= 0); }

    private static void flush(List<String> out, StringBuilder word) {
        if (!word.isEmpty()) out.add(word.toString());
        word.setLength(0);
    }

    private static Term term(String word) {
        boolean not = word.startsWith("-");
        String rest = not ? word.substring(1) : word;
        Where where = rest.isEmpty() ? Where.ANY : switch (rest.charAt(0)) {
            case '&' -> Where.ID;
            case '@' -> Where.MOD;
            case '#' -> Where.TAG;
            case '$' -> Where.TOOLTIP;
            default -> Where.ANY;
        };
        if (where != Where.ANY) rest = rest.substring(1);
        if (rest.length() > 1 && rest.startsWith("/") && rest.endsWith("/")) {
            String body = rest.substring(1, rest.length() - 1);
            try {
                return body.isEmpty() ? null : new Term(where, not, body, Pattern.compile(body, Pattern.CASE_INSENSITIVE));
            } catch (PatternSyntaxException e) {
                rest = body;
            }
        }
        String text = Search.plain(rest.replace("\"", ""));
        return text.isEmpty() ? null : new Term(where, not, text, null);
    }

    @Override
    public String toString() { return typed + " " + Arrays.toString(choices.toArray()); }
}
