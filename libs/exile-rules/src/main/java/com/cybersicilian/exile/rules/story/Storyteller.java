package com.cybersicilian.exile.rules.story;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Brings one player their events (docs/exile-ai.md § Events, #1698): from what a season offers ({@link Happenings}), at
 * most one a day near them, a quiet day after a loud one, and one move a season per rival. Each asks the town's
 * {@link Tension} by its tone: in a rest only kindness and news come, and while a place is hurt a kindness comes first.
 * A strike never asks, as its sign did, a season before. Pure and deterministic.
 */
public final class Storyteller {
    /**
     * @param quiet      days after a loud event on which nothing comes
     * @param answerDays days an event waits for its answer: a season
     */
    public record Config(int quiet, int answerDays) {
        public static Config defaults() {
            return new Config(1, 8);
        }
    }

    /** What a day brings. */
    public record Today(Diary diary, Optional<Happening> event) {
    }

    /** What a reply does once carried out: its deeds and terms (as an ending's), the ties after, the questline it
     * opens. */
    public record Outcome(Diary diary, Happening event, Reply reply, List<Deed> deeds, List<Reward> terms,
                          List<Bond> ties, Optional<Reply.Opens> opens) {
    }

    private final Config config;
    private final Pacing pacing;

    public Storyteller(Config config, Pacing pacing) {
        this.config = config;
        this.pacing = pacing;
    }

    public static Storyteller defaults() {
        return new Storyteller(Config.defaults(), Pacing.defaults());
    }

    /**
     * The day's event, if any.
     *
     * @param offered the season's ({@link Happenings#find}), heaviest first
     * @param where   the town the player is in, if any
     * @param here    the tension of that town, or of their party on the road
     */
    public Today day(Diary d, List<Happening> offered, int turn, long day, Optional<Ref.TownRef> where, Tension here) {
        if (d.lastDay() >= day || day - d.loudDay() <= config.quiet()) return new Today(d, Optional.empty());
        List<Happening> may = offered.stream().filter(h -> may(d, h, turn, where, here)).toList();
        Optional<Happening> next = pacing.kindnessFirst(here)
                ? may.stream().filter(h -> h.kind().tone() == Tone.KINDNESS).findFirst() : Optional.empty();
        if (next.isEmpty()) next = may.stream().findFirst();
        return next.map(h -> new Today(d.with(h, turn, day, day + config.answerDays()), Optional.of(h)))
                .orElse(new Today(d, Optional.empty()));
    }

    private boolean may(Diary d, Happening h, int turn, Optional<Ref.TownRef> where, Tension here) {
        if (d.told(h.id())) return false;
        if (h.town().isPresent() && !h.town().equals(where)) return false;
        if (h.kind() == Happening.Kind.STRIKE) return true;
        if (h.kind().from() == Happening.From.RIVAL
                && h.role(Role.TARGET).filter(r -> d.moved(((Ref.PersonRef) r).id(), turn)).isPresent()) {
            return false;
        }
        return pacing.may(here, h.kind().tone());
    }

    /** The player picks a reply. One without a road lands at once ({@link #land}); one with a road, once it is done. */
    public Diary pick(Diary d, Happening h, Reply r) {
        return d.picked(h, Optional.of(r));
    }

    /** A reply is carried out. */
    public Outcome land(Diary d, Happening h, Reply r, Circle c) {
        Bonds.Result after = Bonds.after(c.player(), c.ties(), h.id(), r.key(), r.deeds(), r.terms(), c.w());
        return new Outcome(d.landed(h, r), h, r, after.deeds(), r.terms(), after.ties(), r.opens());
    }

    /** What no one answered in time, and the diary after. */
    public record Lapsed(Diary diary, List<Outcome> outcomes) {
        public Lapsed {
            outcomes = List.copyOf(outcomes);
        }
    }

    /** Closes what no one answered in time: silence is an answer, but to a sign or a strike, which come as they will. */
    public Lapsed lapsed(Diary d, Circle c, long day) {
        List<Outcome> out = new ArrayList<>();
        Diary at = d;
        Circle now = c;
        for (Diary.Open o : d.open()) {
            if (day <= o.by()) continue;
            Optional<Reply> s = o.event().silence();
            at = at.picked(o.event(), s);
            if (s.isEmpty()) continue;
            Outcome x = land(at, o.event(), s.get(), now);
            out.add(x);
            at = x.diary();
            now = now.knowing(x.ties());
        }
        return new Lapsed(at, out);
    }

    /**
     * After a world turn: an open event loses the replies its dead can no longer answer and closes when fewer than two
     * are left, and a scheme dies with its plotter, with the grudge behind it, or of age (§ When the cast dies).
     */
    public Diary season(Diary d, Circle c) {
        List<Diary.Open> open = new ArrayList<>();
        for (Diary.Open o : d.open()) {
            Happening h = o.event();
            List<Reply> left = h.replies().stream()
                    .filter(r -> r.road().map(x -> Checks.fits(x, c.w())).orElse(true)).toList();
            if (left.size() == h.replies().size()) open.add(o);
            else if (left.size() >= 2) {
                open.add(new Diary.Open(new Happening(h.id(), h.kind(), h.facts(), h.cast(), h.folk(), h.town(),
                        h.scheme(), h.weight(), left), o.by()));
            }
        }
        List<Diary.Signed> signed = d.signed().stream().filter(s -> Rivalries.stands(s, c)).toList();
        return d.keeping(signed, open);
    }

    /** Heaviest first, then by id, so the same season is always told in the same order. */
    static final Comparator<Happening> ORDER =
            Comparator.comparingInt(Happening::weight).reversed().thenComparing(Happening::id);
}
