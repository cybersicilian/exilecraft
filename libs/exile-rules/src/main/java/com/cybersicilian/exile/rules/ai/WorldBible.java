package com.cybersicilian.exile.rules.ai;

import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.RankNames;
import com.cybersicilian.exile.rules.realm.people.SuccessionLaw;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.Saga;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeMap;

/**
 * A world's bible (docs/exile-ai.md § Cost and budgets, #3464): the standing facts of one world (its peoples, realms,
 * lands, living houses and saga, and the house voice, which opens it so a cut never drops it), sent after {@link WriterPrompt#RULES} as the cached head of
 * every writer request, so the writer knows the world it writes for and repeated calls read it from the prompt cache.
 *
 * <p>Facts the ledger holds, by the names it gives them, nothing invented (rule 3). Byte-identical for the same ledger:
 * every section is sorted, nothing is timed, and each list is capped, so a large world stays well inside one prefix
 * (and inside a save string). It is background only: a piece still says only what its own sheet says and names only
 * what its sheet lists, which the header tells the writer, so {@link FactCheck} holds the same line as before.
 *
 * <p>A world keeps the bible it was first given (Exile Core stores it with the answers), so it never changes under a
 * world and the cache stays warm for its life. It is not part of {@link Requests#hash}: an answer is written once and
 * kept (rule 5), whatever background it was written against.
 */
public final class WorldBible {
    /** Lines a section lists at most; the rest are counted, not named. */
    static final int MOST = 48;
    /** The whole text at most, in characters: inside a save string (64 KiB, at three bytes a character) and one prefix. */
    static final int LONGEST = 20_000;

    static final String HEAD = String.join("\n",
            "World bible: the standing facts of this world, the same for every piece written in it.",
            "They are background. A piece still says only what its own sheet says, and uses only the names its sheet",
            "lists, even when a name below would fit.");

    /** The house voice: how this world's chronicle is told, whoever tells it. */
    static final String VOICE = String.join("\n",
            "Voice:",
            "- Dates are told in the Reckoning of the Fall, by season and year, as the sheet gives them.",
            "- The chronicle is sober and plain: what happened, to whom, where. It does not judge or foretell.",
            "- Houses are named as houses, realms by their titles, people by name and ordinal as the sheet has them.",
            "- A teller speaks as one who lives in this world and knows only what is told; never of games or players.");

    private WorldBible() {
    }

    /**
     * The bible of a world as its ledger stands.
     *
     * @param saga the world's saga, if it has one ({@link Saga#of})
     * @param told the Chronicle's words for events by id, as the Chronicle dates them; a saga beat without words names
     *             only whom it concerns
     */
    public static String of(StoryWorld w, LedgerNames n, Optional<Saga> saga, Map<Long, String> told) {
        StringBuilder b = new StringBuilder(HEAD).append("\n\n").append(VOICE).append("\n\n");
        section(b, "Peoples", peoples(w));
        section(b, "Realms", realms(w, n));
        section(b, "Lands, by ring (ring 0 is the heart of the world)", lands(w));
        section(b, "Living houses", houses(w, n));
        saga.ifPresent(s -> saga(b, s, n, told));
        return cap(b.toString().stripTrailing() + "\n");
    }

    private static List<String> peoples(StoryWorld w) {
        List<String> out = new ArrayList<>();
        for (Culture c : w.c.cultures().values()) {
            StringBuilder l = new StringBuilder("The ").append(people(c.id())).append(" people: ");
            if (c.landed()) {
                RankNames r = c.names();
                l.append("titles pass ").append(law(c.law())).append("; its titles, rank by rank, are ")
                        .append(r.barony()).append(" under its ").append(r.baron()).append(", ")
                        .append(r.duchy()).append(" under its ").append(r.duke()).append(" and ")
                        .append(r.kingdom()).append(" under its ").append(r.king());
            } else {
                l.append("holds no titles");
            }
            others(l, "; marries into ", c.marriesWith());
            others(l, "; always at odds with ", c.alwaysHostile());
            out.add(l.append('.').toString());
        }
        return out;
    }

    private static List<String> realms(StoryWorld w, LedgerNames n) {
        List<String> out = new ArrayList<>();
        for (Holding top : w.ix.tops()) {
            StringBuilder l = new StringBuilder(n.name(new Ref.HoldingRef(top.id())))
                    .append(" (").append(words(top.rank().name())).append(", of the ").append(people(top.culture()))
                    .append(" people)");
            top.holder().flatMap(w::person).ifPresent(p -> l.append(": held by ").append(n.name(new Ref.PersonRef(p.id()))));
            List<String> lands = w.ix.lands(top).stream().map(id -> n.name(new Ref.LandRef(id))).sorted().toList();
            if (!lands.isEmpty()) l.append("; lands: ").append(listed(lands, 12));
            out.add(l.append('.').toString());
        }
        return out;
    }

    private static List<String> lands(StoryWorld w) {
        TreeMap<Integer, List<String>> rings = new TreeMap<>();
        for (Land l : w.w.lands()) rings.computeIfAbsent(l.ring(), k -> new ArrayList<>()).add(l.name());
        List<String> out = new ArrayList<>();
        rings.forEach((ring, names) -> out.add("Ring " + ring + ": " + listed(names.stream().sorted().toList(), MOST) + "."));
        return out;
    }

    private static List<String> houses(StoryWorld w, LedgerNames n) {
        List<String> out = new ArrayList<>();
        for (House h : w.s.houses()) {
            if (!h.living()) continue;
            out.add(n.name(new Ref.HouseRef(h.id())) + ", of the " + people(h.culture()) + " people, founded "
                    + n.when(h.foundedTurn()) + ".");
        }
        return out;
    }

    private static void saga(StringBuilder b, Saga s, LedgerNames n, Map<Long, String> told) {
        String kind = switch (s.kind()) {
            case CLAIM -> "an old claim to a title";
            case USURPER -> "a usurper's line";
            case BEAST -> "a beast that still raids";
        };
        b.append("The saga of this world, ").append(kind).append(", told across the acts:\n");
        for (Saga.Beat beat : s.beats()) {
            String said = told.get(beat.fact().event());
            b.append("- Acts ").append(beat.band().low()).append(" to ").append(beat.band().high()).append(": ")
                    .append(said != null ? said : "it concerns " + n.name(beat.about()) + ".").append('\n');
        }
        b.append('\n');
    }

    /** A titled section of sorted lines, capped at {@link #MOST} with the rest counted. */
    private static void section(StringBuilder b, String title, List<String> lines) {
        if (lines.isEmpty()) return;
        List<String> sorted = lines.stream().sorted().toList();
        b.append(title).append(":\n");
        sorted.stream().limit(MOST).forEach(l -> b.append("- ").append(l).append('\n'));
        if (sorted.size() > MOST) b.append("- and ").append(sorted.size() - MOST).append(" more.\n");
        b.append('\n');
    }

    private static String listed(List<String> names, int most) {
        String head = String.join(", ", names.subList(0, Math.min(most, names.size())));
        return names.size() > most ? head + " and " + (names.size() - most) + " more" : head;
    }

    private static void others(StringBuilder l, String lead, SortedSet<CultureId> ids) {
        if (ids.isEmpty()) return;
        l.append(lead).append(String.join(", ", ids.stream().map(WorldBible::people).toList()));
    }

    /** A people as the ledger keys it ({@code settler}); the data gives no other name. */
    private static String people(CultureId id) {
        return id.v().replace('_', ' ');
    }

    private static String law(SuccessionLaw law) {
        return switch (law) {
            case ELDEST_CHILD -> "to the eldest child";
            case ELDEST_KIN -> "to the eldest of the kin";
            case PARTITION -> "split among the children";
            case ELECTIVE -> "by election";
            case APPOINTED -> "by appointment";
            case LANDLESS -> "to no one";
        };
    }

    private static String words(String constant) {
        return constant.toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    /** Cut at the last whole line inside {@link #LONGEST}, so a cut bible is still the same bytes every time. */
    static String cap(String text) {
        if (text.length() <= LONGEST) return text;
        int end = text.lastIndexOf('\n', LONGEST - 1);
        return text.substring(0, end + 1);
    }
}
