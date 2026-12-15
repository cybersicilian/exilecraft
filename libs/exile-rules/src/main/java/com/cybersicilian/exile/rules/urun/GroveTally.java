package com.cybersicilian.exile.rules.urun;

import com.cybersicilian.exile.rules.story.facts.SiteAccount;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Grove of Einhar's tally of the road, in Urun, from a world's own ledger (#3462): the last woodward set down the
 * names of the places those on the road told him of, and what became of each. Every line is plain English first, made
 * only of the ledger's {@link SiteAccount}s (a place's name, how it fell, how many years before the Starfall), then
 * written in Urun by {@link UrunTranslator}, so the tally differs by seed and says only what happened
 * (docs/lore-generation.md rule 4). The same places, in the same order, as The Grove Record tells in our words.
 */
public final class GroveTally {
    /** How many places the tally names: The Grove Record's six. */
    public static final int SITES = 6;
    /** The tally's title, "the names of the road" in Urun; the Grove's barrel holds a copy under it. */
    public static final String TITLE = "Terun Shayim";
    private static final Pattern YEARS = Pattern.compile("(\\d+) years? before the Fall");
    private static final Pattern WHOLE = Pattern.compile("[\\p{L}\\p{N}](?:[\\p{L}\\p{N}' -]*[\\p{L}\\p{N}])?");

    private GroveTally() {
    }

    /** One line of the tally: what it says in our words, and the Urun page that holds it. */
    public record Line(String english, String urun, String page) {
    }

    /**
     * The tally's lines for these accounts, or none when the ledger holds no place with a fall or a Chronicle line (a
     * world with nothing to tell has no tally). A place whose name the translator could not keep whole is left out.
     */
    public static List<Line> lines(List<SiteAccount> accounts, Urun tongue) {
        List<SiteAccount> told = new ArrayList<>();
        for (SiteAccount a : accounts) {
            if ((a.fell().isPresent() || !a.lines().isEmpty()) && WHOLE.matcher(a.name()).matches()) told.add(a);
        }
        if (told.isEmpty()) return List.of();
        // Places that fell first, then by ledger id, so the same world always tells the same six.
        told.sort(Comparator.<SiteAccount>comparingInt(a -> a.fell().isPresent() ? 0 : 1)
                .thenComparingInt(SiteAccount::site));
        UrunTranslator t = new UrunTranslator(tongue);
        List<Line> out = new ArrayList<>();
        out.add(line(t, "Einhar wrote the names of the road.", List.of()));
        for (SiteAccount a : told.subList(0, Math.min(SITES, told.size()))) {
            out.add(line(t, english(a), List.of(a.name())));
        }
        out.add(line(t, "Remember them.", List.of()));
        return out;
    }

    /** What became of a place, in our words: "Bellmere Watch was burned 12 years before the Starfall." */
    static String english(SiteAccount a) {
        if (a.fell().isEmpty()) return a.name() + " stands.";
        SiteAccount.Fall f = a.fell().get();
        Matcher m = YEARS.matcher(f.when());
        String when = "";
        if (m.find()) {
            int years = Integer.parseInt(m.group(1));
            when = " " + years + (years == 1 ? " year" : " years") + " before the Starfall";
        } else if (f.when().contains("the year before the Fall")) {   // as Reckoning words the last year
            when = " 1 year before the Starfall";
        }
        return switch (f.how()) {
            case RAZED -> a.name() + " was burned" + when + ".";
            case ABANDONED -> a.name() + " was left" + when + ".";
            case RAVAGED -> a.name() + " was taken by a beast" + when + ".";
            case CLEARED -> "The beast of " + a.name() + " was killed" + when + ".";
        };
    }

    private static Line line(UrunTranslator t, String english, List<String> proper) {
        List<UrunTranslator.Tok> toks = t.translate(english, proper);
        return new Line(english, UrunTranslator.render(toks), UrunTranslator.inline(toks));
    }
}
