package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.model.DeJure;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.*;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.Land;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Renders realm events as plain dated chronicle lines, the way a test (or a debug command) reads history. It learns
 * names as it goes: people from genesis and births, houses from genesis and raisings, holdings from their lands.
 */
final class Annals {
    private static final String[] SEASONS = {"spring", "summer", "autumn", "winter"};
    private final TurnConfig c;
    private final Map<Integer, Person> people = new HashMap<>();
    private final Map<Integer, House> houses = new HashMap<>();
    private final Map<Integer, String> holdings = new HashMap<>();
    private final Map<Integer, String> lands = new HashMap<>();
    private final DeJure dj;
    private final int yearZero;

    Annals(RealmState genesis, List<Land> landList, TurnConfig c, int yearZero) {
        this.c = c;
        this.dj = genesis.deJure();
        this.yearZero = yearZero;
        genesis.people().forEach(p -> people.put(p.id().v(), p));
        genesis.houses().forEach(h -> houses.put(h.id().v(), h));
        landList.forEach(l -> lands.put(l.id().v(), l.regionKey().replace("region_", "Vale ")));
        genesis.holdings().forEach(h -> holdings.put(h.id().v(), "the " + culture(h.culture()).names().barony()
                + " of " + lands.get(h.lands().get(0).v())));
        dj.duchies().forEach((id, ls) -> holdings.put(id.v(), "the Duchy of " + lands.get(ls.get(0).v())));
        dj.kingdoms().forEach((id, ds) -> holdings.put(id.v(), "the Kingdom of "
                + lands.get(dj.duchies().get(ds.get(0)).get(0).v())));
    }

    private Culture culture(CultureId id) {
        return c.culture(id);
    }

    String date(int turn) {
        return String.format("Year %4d, %-6s", yearZero + turn / 4, SEASONS[Math.floorMod(turn, 4)]);
    }

    String who(PersonId id) {
        Person p = people.get(id.v());
        if (p == null) return "someone";
        String name = p.given().isEmpty() ? "someone" : p.given();
        return name + " of " + house(p.house()) + p.epithetKey().map(e -> " " + e.replace("epithet.", "")
                .replace('_', ' ')).orElse("");
    }

    String house(HouseId id) {
        String[] key = houses.get(id.v()).nameKey().replace("house.", "").split("\\.");
        return key.length == 1 ? key[0] : key[0] + " the " + ordinal(Integer.parseInt(key[1]));
    }

    private static String ordinal(int n) {
        return n + (n % 100 / 10 == 1 ? "th" : switch (n % 10) {
            case 1 -> "st";
            case 2 -> "nd";
            case 3 -> "rd";
            default -> "th";
        });
    }

    String holding(HoldingId id) {
        return holdings.getOrDefault(id.v(), "a holding");
    }

    /** Learns from the event, then renders it, or returns empty for quiet events. */
    Optional<String> line(RealmEvent e) {
        learn(e);
        if (e.salience() < 30) return Optional.empty();
        String text = switch (e) {
            case PersonDied d -> who(d.person()) + " died (" + d.death().name().toLowerCase() + ")";
            case Married m -> who(m.a()) + " wed " + who(m.b());
            case HeirSucceeded h -> who(h.heir()) + " succeeded to " + holding(h.holding())
                    + (h.viaMarriage() ? ", by marriage" : "") + (h.legitimacy() < 100 ? ", doubted" : "");
            case TitleSplit t -> holding(t.holding()) + " was split off to " + who(t.heir());
            case Contested ct -> "House " + house(ct.claimant()) + " contested " + who(ct.heir()) + "'s right to "
                    + holding(ct.holding());
            case FactionFormed f -> f.members().size() + " vassals of " + holding(f.liege()) + " banded together";
            case DemandGranted d -> holding(d.liege()) + " lowered its tithe";
            case DemandRefused d -> holding(d.liege()) + " refused its vassals' demand";
            case Revolted r -> holding(r.rebel()) + " rose against " + holding(r.oldLiege())
                    + r.newLiege().map(n -> " and swore to " + holding(n)).orElse(" and went free");
            case SworeFealty f -> holding(f.vassal()) + " swore fealty to " + holding(f.liege());
            case PactBroken p -> "House " + house(p.breaker()) + " broke faith with House " + house(p.other());
            case WarDeclared w -> "House " + house(w.war().attacker()) + " made war on House "
                    + house(w.war().defender()) + " over " + holding(w.war().goal()) + " ("
                    + w.war().casus().name().toLowerCase() + ")";
            case SiegeSettled s -> "the siege at " + lands.get(e.where().v()) + " ended: "
                    + s.outcome().name().toLowerCase() + (s.dead() > 0 ? ", " + s.dead() + " dead" : "");
            case PeaceMade p -> "peace (" + p.winner().name().toLowerCase() + "): " + p.terms();
            case Witnessed w -> "House " + house(w.witness()) + " of the Starwatch witnessed the peace";
            case HoldingChangedHands h -> holding(h.holding()) + " passed to "
                    + h.holder().map(this::who).orElse("no one") + " (" + h.why().name().toLowerCase() + ")";
            case Usurped u -> who(u.title().holder().get()) + (u.from().isPresent() ? " usurped " : " raised ")
                    + holding(u.title().id());
            case Elevated el -> holding(el.holding()) + " rose to independence"
                    + el.created().map(t -> " as " + holding(t.id())).orElse("");
            case Dissolved d -> holding(d.holding()) + " dissolved";
            case HamletFounded f -> who(f.barony().holder().get()) + " founded a hamlet at " + lands.get(f.land().v());
            case ArtifactMade a -> who(a.artifact().maker()) + " had a " + a.artifact().form().name().toLowerCase()
                    + " made of " + a.artifact().materialTag();
            case ArtifactMoved m -> "an heirloom " + m.to().map(h -> "passed to House " + house(h)).orElse("was lost");
            case EpithetEarned ep -> who(ep.person()) + " was named " + ep.epithet().replace("epithet.", "")
                    .replace('_', ' ');
            case HouseEnded h -> "House " + house(h.house()) + " ended";
            case HouseRaised r -> "House " + house(r.house().id()) + " rose from a reeve's family";
            case GrudgeSworn g -> "House " + house(g.grudge().holder()) + " swore a grudge ("
                    + g.grudge().tag().name().toLowerCase() + ") against House " + house(g.grudge().against());
            case GrudgeSettled g -> "an old grudge was settled";
            case PactMade p -> "Houses " + house(p.pact().a()) + " and " + house(p.pact().b()) + " allied";
            default -> e.key().value();
        };
        return Optional.of(date(e.turn()) + " | " + text);
    }

    private void learn(RealmEvent e) {
        switch (e) {
            case PersonBorn b -> people.put(b.person().id().v(), b.person());
            case HouseRaised r -> {
                houses.put(r.house().id().v(), r.house());
                people.put(r.founder().id().v(), r.founder());
            }
            case HamletFounded f -> holdings.put(f.barony().id().v(), "the " + culture(f.barony().culture()).names()
                    .barony() + " of " + lands.get(f.land().v()));
            case EpithetEarned ep -> people.computeIfPresent(ep.person().v(), (k, p) -> p.withEpithet(ep.epithet()));
            default -> { }
        }
    }
}
