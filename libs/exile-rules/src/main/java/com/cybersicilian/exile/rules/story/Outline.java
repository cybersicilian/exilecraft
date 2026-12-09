package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Beast;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * A questline as plain text with every reference named from the ledger: what a test prints and a developer reads.
 * Not player text; that is the template keys, or the writer's checked text (#1656).
 */
public final class Outline {
    private Outline() {
    }

    public static String render(Questline q, StoryWorld w) {
        StringBuilder b = new StringBuilder();
        b.append(q.archetype()).append(q.wraps().map(a -> " of " + a).orElse("")).append(" · ").append(q.shape())
                .append(" · acts ").append(q.band().low()).append('-').append(q.band().high())
                .append(" · hook ").append(q.hook().kind()).append(" in year ")
                .append(q.hook().turn() / StoryWorld.TURNS_A_YEAR).append(" · ").append(telling(q.telling())).append('\n');
        for (Cast c : q.cast()) {
            b.append("    ").append(c.role().name().toLowerCase(Locale.ROOT)).append(": ").append(name(c.ref(), w))
                    .append('\n');
        }
        for (Undertaking u : q.undertakings()) {
            b.append("  ").append(u.beat().name().toLowerCase(Locale.ROOT))
                    .append(u.beat() == Beat.ORDER ? " " + u.key() : "").append(": ")
                    .append(u.stages().stream().flatMap(s -> s.objectives().stream()).map(o -> objective(o, w))
                            .collect(Collectors.joining(", then ")))
                    .append(rewards(u.rewards(), w)).append('\n');
            u.choice().forEach(e -> ending(b, "    or (", e, w));
        }
        q.endings().forEach(e -> ending(b, "  ending (", e, w));
        return b.toString();
    }

    private static void ending(StringBuilder b, String lead, Ending e, StoryWorld w) {
        b.append(lead).append(e.verb().approach().name().toLowerCase(Locale.ROOT)).append("): ")
                .append(e.objectives().stream().map(o -> objective(o, w)).collect(Collectors.joining(", then ")))
                .append(" => ").append(e.deeds().stream().map(d -> d.kind().name().toLowerCase(Locale.ROOT))
                        .collect(Collectors.joining(", ")))
                .append(rewards(e.rewards(), w)).append('\n');
    }

    /** An event the same way: its facts, its cast, and each reply with its price. */
    public static String render(Happening h, Circle c) {
        StoryWorld w = c.w();
        StringBuilder b = new StringBuilder();
        b.append(h.kind()).append(" (").append(h.kind().tone().name().toLowerCase(Locale.ROOT)).append(") ");
        h.scheme().ifPresent(s -> b.append(s.method().name().toLowerCase(Locale.ROOT)).append(", by ")
                .append(s.sign().name().toLowerCase(Locale.ROOT).replace('_', ' ')).append(' '));
        b.append(h.cast().stream().map(k -> k.role().name().toLowerCase(Locale.ROOT) + " " + name(k.ref(), w))
                .collect(Collectors.joining("; "))).append('\n');
        for (Reply r : h.replies()) {
            b.append("    ").append(r.does().name().toLowerCase(Locale.ROOT).replace('_', ' '))
                    .append(r.road().map(o -> ": " + objective(o, w)).orElse(""))
                    .append(rewards(r.terms(), w))
                    .append(r.prices().stream().map(p -> price(p, w)).collect(Collectors.joining(", ", " {", "}")))
                    .append(r.opens().map(o -> " opens " + o.archetype()).orElse("")).append('\n');
        }
        return b.toString();
    }

    private static String price(Reply.Price p, StoryWorld w) {
        return switch (p) {
            case Reply.Price.Wrongs x -> "wrongs " + name(x.house(), w);
            case Reply.Price.Slights x -> "slights a townsperson";
            case Reply.Price.Gives x -> "costs " + x.what().name().toLowerCase(Locale.ROOT);
            case Reply.Price.Risks x -> "risks " + name(x.from(), w);
        };
    }

    private static String telling(Telling t) {
        String s = t.tenor() + ", " + t.mood() + (t.moves() ? " to " + t.close() : "");
        return s.toLowerCase(Locale.ROOT);
    }

    private static String objective(Objective o, StoryWorld w) {
        String s = o.verb().name().toLowerCase(Locale.ROOT) + " " + name(o.target(), w);
        if (o.carry() != Objective.Carry.NONE) {
            s += " (" + o.carry().name().toLowerCase(Locale.ROOT).replace('_', ' ')
                    + o.with().map(x -> ": " + name(x, w)).orElse("") + ")";
        }
        return s;
    }

    private static String rewards(List<Reward> rs, StoryWorld w) {
        if (rs.isEmpty()) return "";
        return " [" + rs.stream().map(r -> switch (r) {
            case Reward.Standing s -> (s.gained() ? "+" : "-") + "standing " + name(s.with(), w);
            case Reward.Title t -> t.rank().name().toLowerCase(Locale.ROOT) + " of " + name(t.of(), w);
            case Reward.Heirloom h -> "keeps " + name(h.artifact(), w);
            case Reward.Coin c -> "coin from " + name(c.paidBy(), w);
            case Reward.Place p -> "a plot in " + name(p.land(), w);
        }).collect(Collectors.joining("; ")) + "]";
    }

    public static String name(Ref r, StoryWorld w) {
        return switch (r) {
            case Ref.PersonRef p -> w.person(p.id()).map(x -> person(x, w))
                    .or(() -> w.lineage(p.id()).map(l -> l.given() + " of " + house(l.house(), w) + " (long dead)"))
                    .orElse("someone forgotten");
            case Ref.HouseRef h -> house(h.id(), w);
            case Ref.HoldingRef h -> holding(w.ix.holding(h.id()), w);
            case Ref.LandRef l -> land(l.id(), w);
            case Ref.TownRef t -> w.town(t.id()).map(x -> town(x, w)).orElse("a town gone");
            case Ref.ArtifactRef a -> w.artifact(a.id()).map(x -> artifact(x, w)).orElse("a lost thing");
            case Ref.WarRef x -> w.war(x.v()).map(v -> war(v, w)).orElse("a war ended");
            case Ref.SiteRef x -> w.site(x.id()).map(s -> site(s, w)).orElse("a place forgotten");
            case Ref.BeastRef x -> w.beast(x.id()).map(b -> beast(b, w)).orElse("a beast forgotten");
        };
    }

    private static String person(Person p, StoryWorld w) {
        String given = p.given().isEmpty() ? "#" + p.id().v() : p.given();
        return given + (p.ordinal() > 1 ? " " + roman(p.ordinal()) : "") + " of " + house(p.house(), w)
                + p.epithetKey().map(k -> " " + k.replace("epithet.", "").replace('_', ' ')).orElse("")
                + (p.alive() ? "" : " (dead)");
    }

    private static String house(HouseId h, StoryWorld w) {
        House x = w.ix.house(h);
        return "House " + x.nameKey().replace("house.", "") + (x.living() ? "" : " (fallen)");
    }

    private static String holding(Holding h, StoryWorld w) {
        return "the " + w.ix.culture(h.culture()).names().title(h.rank()) + " of " + land(w.ix.seat(h), w);
    }

    private static String land(LandId l, StoryWorld w) {
        return w.land(l).map(x -> x.name() + " (ring " + x.ring() + ")").orElse("nowhere");
    }

    private static String town(TownView t, StoryWorld w) {
        return "the " + t.rank().name().toLowerCase(Locale.ROOT) + " in " + land(t.land(), w);
    }

    private static String artifact(Artifact a, StoryWorld w) {
        String m = a.materialTag().substring(Math.max(a.materialTag().lastIndexOf('/'),
                a.materialTag().lastIndexOf(':')) + 1);
        return "the " + m + " " + a.form().name().toLowerCase(Locale.ROOT) + " #" + a.id().v();
    }

    private static String war(War x, StoryWorld w) {
        return "the war of " + house(x.attacker(), w) + " on " + house(x.defender(), w);
    }

    private static String site(Site s, StoryWorld w) {
        String kind = s.settlement() ? "town" : s.kind().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return (s.standing() ? "the " + kind : "the ruin of the " + kind) + " in " + land(s.land(), w);
    }

    private static String beast(Beast b, StoryWorld w) {
        return "the " + b.kind().replace('_', ' ') + " of " + land(b.land(), w) + (b.alive() ? "" : " (slain)");
    }

    private static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n < r.length ? r[n] : Integer.toString(n);
    }
}
