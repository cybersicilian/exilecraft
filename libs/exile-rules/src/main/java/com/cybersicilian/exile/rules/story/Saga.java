package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * A world's saga (docs/exile-ai.md § Skyrim's part, the saga; #1664): one central conflict picked from that world's own
 * history (a house's old claim, a usurper's line, a beast that still raids) and threaded across the acts. The Starfall
 * spine and the act tabs stay authored; the saga gates nothing (README rule 12). Its beats are the conflict's own
 * ledger events, oldest to newest, one to each ring's act band as it opens, so the Wake hears how it began and the
 * Outlands meet how it stands. Each beat cites an event the history told ({@link Fact.Told}) and the part it is about.
 * Pure: the same history gives the same saga.
 *
 * @param lead  the conflict as the director's hooks found it: its hook, cast and weight
 * @param beats three to five, in band order
 */
public record Saga(Kind kind, Lead lead, List<Beat> beats) {
    /** The conflicts a saga is made of. */
    public enum Kind { CLAIM, USURPER, BEAST }

    /** One beat: the act band it opens in, its text key, who or what it is about, and the fact it tells. */
    public record Beat(ActBand band, String key, Ref about, Fact.Told fact) {
    }

    /** Beats a saga has at least; a conflict with a thinner history is passed over. */
    public static final int FEWEST = 3;
    /** Below this an event is a household's (a birth, a match) and no beat of a saga. */
    private static final int SALIENT = 20;

    public Saga {
        beats = List.copyOf(beats);
    }

    public String key() {
        return "story.saga." + kind.name().toLowerCase(Locale.ROOT);
    }

    /** The world's saga: the weightiest conflict, older ones first among equals, with a thread long enough to tell. */
    public static Optional<Saga> of(StoryWorld w, Director.Config cfg) {
        return among(Hooks.find(w, cfg), w, cfg);
    }

    /** The saga among leads the hooks already found, in the order they found them. */
    static Optional<Saga> among(List<Lead> leads, StoryWorld w, Director.Config cfg) {
        List<Lead> found = new ArrayList<>();
        for (Lead l : leads) if (kind(l).isPresent()) found.add(l);
        found.sort(Comparator.comparingInt((Lead l) -> -score(l, w)).thenComparing(Lead::subject));
        for (Lead l : found) {
            Optional<Saga> s = thread(l, kind(l).orElseThrow(), w, cfg);
            if (s.isPresent()) return s;
        }
        return Optional.empty();
    }

    /**
     * The tenor the saga leads with (docs/quest-script.md § Variety, V5): the first its conflict's first shape can be
     * told in. Empty when its facts allow no tenor at all.
     */
    public Optional<Tenor> tenor(StoryWorld w) {
        return lead.shapes().stream().findFirst().flatMap(sh -> Tellings.tenors(lead, sh, w).stream().findFirst());
    }

    private static Optional<Kind> kind(Lead l) {
        return switch (l.hook().kind()) {
            case CLAIM, HEIR_DISPUTED -> Optional.of(Kind.CLAIM);
            case USURPED -> Optional.of(Kind.USURPER);
            case BEAST_RAIDED -> Optional.of(Kind.BEAST);
            default -> Optional.empty();
        };
    }

    /** The history's weight, and a year for every year the conflict has stood, up to a century. */
    private static int score(Lead l, StoryWorld w) {
        int years = Math.max(0, w.turn() - l.hook().turn()) / StoryWorld.TURNS_A_YEAR;
        return l.weight() + Math.min(100, years);
    }

    /** The conflict's thread: the salient events its cast figures in, plus its hook, spread over the ring bands. */
    private static Optional<Saga> thread(Lead l, Kind kind, StoryWorld w, Director.Config cfg) {
        Set<Long> ids = new HashSet<>();
        l.cast().stream().map(Cast::ref).filter(Saga::figure).forEach(r -> ids.add((long) r.v()));
        List<RealmEvent> thread = w.history().stream()
                .filter(e -> e.id() == l.hook().event()
                        || e.salience() >= SALIENT && e.figures().stream().anyMatch(ids::contains))
                .sorted(Comparator.comparingInt(RealmEvent::turn).thenComparingLong(RealmEvent::id)).toList();
        int bands = cfg.ringActs().size();
        int n = Math.min(bands, thread.size());
        if (n < FEWEST) return Optional.empty();
        List<Beat> beats = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            RealmEvent e = thread.get(Math.round((float) i * (thread.size() - 1) / (n - 1)));
            int ring = Math.round((float) i * (bands - 1) / (n - 1));
            beats.add(new Beat(cfg.band(ring), "story.saga." + kind.name().toLowerCase(Locale.ROOT) + "." + i,
                    about(l, e), new Fact.Told(e.id())));
        }
        return Optional.of(new Saga(kind, l, beats));
    }

    /** The first of the cast the event names, else who asks. */
    private static Ref about(Lead l, RealmEvent e) {
        return l.cast().stream().filter(c -> c.role() != Role.PLACE && c.role() != Role.HOME)
                .filter(c -> figure(c.ref()) && e.figures().contains((long) c.ref().v())).map(Cast::ref).findFirst()
                .or(() -> l.role(Role.PATRON)).orElse(l.cast().get(0).ref());
    }

    /**
     * Whether an event's figures can name this ref: realm ids share one counter with the events' figures, but lands and
     * towns are numbered by the world, so a town 5 would match house 5.
     */
    private static boolean figure(Ref r) {
        return !(r instanceof Ref.LandRef || r instanceof Ref.TownRef);
    }
}
