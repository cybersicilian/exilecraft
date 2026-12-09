package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.story.Objective.Carry;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * What every planned questline must satisfy before anyone sees it (docs/exile-ai.md § Checks): one to seven
 * undertakings, besides an order line's authored beats (one per act band, #2111); a step's choice two or more endings
 * by different verbs; two or more endings, each by a different verb and between them two approaches; every reference in
 * the ledger; every objective one the server can test (a living person to talk to, a town to defend, an heirloom to
 * recover); a living patron; titles of a house, or Reeve of a town.
 */
public final class Checks {
    private Checks() {
    }

    public static List<String> check(Questline q, StoryWorld w) {
        List<String> bad = new ArrayList<>();
        int beats = (int) q.undertakings().stream().filter(u -> u.beat() == Beat.ORDER).count();
        int n = q.undertakings().size() - beats;
        if (n < 1 || n > 7) bad.add(n + " undertakings");
        if (beats > OrderBeats.BANDS.size()) bad.add(beats + " order beats");
        for (Undertaking u : q.undertakings()) {
            if (u.choice().isEmpty()) continue;
            if (u.choice().size() < 2) bad.add(u.key() + ": a choice of one");
            if (u.choice().stream().map(Ending::verb).distinct().count() != u.choice().size()) {
                bad.add(u.key() + ": two choices share a verb");
            }
        }
        if (q.endings().size() < 2) bad.add(q.endings().size() + " endings");
        if (q.endings().stream().map(Ending::verb).distinct().count() != q.endings().size()) {
            bad.add("two endings share a verb");
        }
        if (q.endings().stream().map(e -> e.verb().approach()).distinct().count() < 2) {
            bad.add("every ending by one approach");
        }
        for (Ref r : q.refs()) if (!w.resolves(r)) bad.add("not in the ledger: " + r);
        if (!q.role(Role.PATRON).map(w::alive).orElse(false)) bad.add("no living patron");
        objectives(q).forEach(o -> {
            if (!fits(o, w)) bad.add(o.verb() + " cannot act on " + o.target() + " carrying " + o.carry());
            if (q.role(Role.FALLEN).filter(o.target()::equals).isPresent()) bad.add("the fallen as a target");
        });
        Stream.concat(q.undertakings().stream().flatMap(u -> u.rewards().stream()),
                q.allEndings().stream().flatMap(e -> e.rewards().stream())).forEach(r -> {
            if (r instanceof Reward.Title t && !(t.rank() == Reward.Title.Rank.REEVE
                    ? t.of() instanceof Ref.TownRef : t.of() instanceof Ref.HouseRef)) {
                bad.add(t.rank() + " of " + t.of());
            }
        });
        return bad;
    }

    /**
     * What every event must satisfy before anyone sees it (docs/exile-ai.md § Events, #1698): it cites a fact and every
     * one is there; every reference is in the ledger and whoever writes it lives; two or three replies, each doing a
     * different thing; every road one the server can test; every reply names each wrong it does; and silence, which is
     * the last reply of all but a scheme's, sends no one anywhere.
     */
    public static List<String> check(Happening h, Circle c) {
        List<String> bad = new ArrayList<>();
        StoryWorld w = c.w();
        if (h.facts().isEmpty()) bad.add("no fact");
        for (Fact f : h.facts()) if (!c.holds(f)) bad.add("not there to cite: " + f);
        for (Cast k : h.cast()) if (!w.resolves(k.ref())) bad.add("not in the ledger: " + k);
        h.role(Role.PATRON).filter(r -> !w.alive(r)).ifPresent(r -> bad.add("the dead write: " + r));
        int n = h.replies().size();
        if (n < 2 || n > 3) bad.add(n + " replies");
        if (h.replies().stream().map(Reply::does).distinct().count() != n) bad.add("two replies do one thing");
        for (Reply r : h.replies()) {
            r.road().filter(o -> !fits(o, w)).ifPresent(o -> bad.add(o.verb() + " cannot act on " + o.target()));
            r.deeds().forEach(d -> {
                if (!w.resolves(d.subject())) bad.add("not in the ledger: " + d);
                d.object().filter(x -> !w.resolves(x)).ifPresent(x -> bad.add("not in the ledger: " + d));
            });
            for (Reward t : r.terms()) {
                if (t instanceof Reward.Standing s && !s.gained()
                        && !r.prices().contains(new Reply.Price.Wrongs(s.with()))) bad.add(r.key() + " hides its price");
            }
        }
        h.silence().filter(r -> r.road().isPresent()).ifPresent(r -> bad.add("silence takes a road"));
        return bad;
    }

    private static Stream<Objective> objectives(Questline q) {
        return Stream.concat(
                q.undertakings().stream().flatMap(u -> u.stages().stream()).flatMap(s -> s.objectives().stream()),
                q.allEndings().stream().flatMap(e -> e.objectives().stream()));
    }

    static boolean fits(Objective o, StoryWorld w) {
        Ref t = o.target();
        boolean target = switch (o.verb().target()) {
            case LAND -> t instanceof Ref.LandRef || t instanceof Ref.SiteRef;
            case LIVING -> (t instanceof Ref.PersonRef
                    || (t instanceof Ref.BeastRef && (o.verb() == Verb.SLAY || o.verb() == Verb.FIND))) && w.alive(t);
            case ARTIFACT -> t instanceof Ref.ArtifactRef;
            case TOWN -> t instanceof Ref.TownRef;
            case ARTIFACT_OR_PROOF -> t instanceof Ref.ArtifactRef
                    || (o.carry() == Carry.PROOF && t instanceof Ref.LandRef);
        };
        boolean moved = switch (o.carry()) {
            case NONE -> o.verb() != Verb.DELIVER && o.verb() != Verb.ESCORT && o.with().isEmpty();
            case HEIRLOOM -> o.verb() == Verb.DELIVER && o.with().filter(x -> x instanceof Ref.ArtifactRef).isPresent();
            case PERSON -> o.verb() == Verb.ESCORT && o.with().filter(x -> x instanceof Ref.PersonRef && w.alive(x))
                    .isPresent();
            case PROOF -> o.verb() == Verb.TAKE || o.verb() == Verb.DELIVER;
            case RELIEF, LEVY -> o.verb() == Verb.ESCORT;
            case PETITION, ENVOY_OFFER, WEREGILD, WARNING -> o.verb() == Verb.DELIVER;
        };
        return target && moved;
    }
}
