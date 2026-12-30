package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Evidence in the returned season, never a prediction that a submitted order must have succeeded. */
public final class CouncilResults {
    private final Map<HoldingId, Holding> holdings;
    private final Map<PersonId, HouseId> people;
    private final List<RealmEvent> events;

    public CouncilResults(RealmState after, List<RealmEvent> events) {
        holdings = after.holdings().stream().collect(Collectors.toMap(Holding::id, h -> h));
        people = after.people().stream().collect(Collectors.toMap(Person::id, Person::house));
        this.events = List.copyOf(events);
    }

    private Optional<HouseId> owner(HoldingId id) {
        return Optional.ofNullable(holdings.get(id)).flatMap(Holding::holder).map(people::get);
    }

    private boolean hasLiege(HoldingId id, int target) {
        Holding g = holdings.get(id);
        for (int d = 0; g != null && g.liege().isPresent() && d < holdings.size(); d++) {
            if (g.liege().get().v() == target) return true;
            g = holdings.get(g.liege().get());
        }
        return false;
    }

    public boolean recorded(PlayerOrder o) {
        HouseId h = o.house();
        int t = o.target();
        if (o.kind() == PlayerOrder.Kind.HOLD_PEACE) {
            return events.stream().noneMatch(e -> e instanceof RealmEvent.WarDeclared w
                    && w.war().attacker().equals(h));
        }
        return events.stream().anyMatch(e -> switch (o.kind()) {
            case SWEAR -> e instanceof RealmEvent.SworeFealty sw && sw.liege().v() == t
                    && owner(sw.vassal()).filter(h::equals).isPresent()
                    || e instanceof RealmEvent.HoldingChangedHands g && g.why() == RealmEvent.Why.GRANTED
                    && g.holder().map(people::get).filter(h::equals).isPresent() && hasLiege(g.holding(), t);
            case TREAT -> e instanceof RealmEvent.PactMade p && p.pact().kind() == Pact.Kind.TRADE
                    && owner(new HoldingId(t)).filter(other -> (p.pact().a().equals(h) && p.pact().b().equals(other))
                    || (p.pact().b().equals(h) && p.pact().a().equals(other))).isPresent();
            case DECLARE -> e instanceof RealmEvent.WarDeclared w && w.war().attacker().equals(h) && w.war().goal().v() == t;
            case FABRICATE -> e instanceof RealmEvent.ClaimGained g && g.claim().house().equals(h)
                    && g.claim().kind() == Claim.Kind.FORGED && g.claim().on().v() == t;
            case GRANT -> e instanceof RealmEvent.DemandGranted g && owner(g.liege()).filter(h::equals).isPresent();
            case REFUSE -> e instanceof RealmEvent.DemandRefused r && owner(r.liege()).filter(h::equals).isPresent();
            case MARRY, ACCEPT -> e instanceof RealmEvent.Married m && h.equals(people.get(m.a()))
                    && (o.kind() == PlayerOrder.Kind.MARRY ? m.b() : m.a()).v() == t;
            case EXPOSE -> e instanceof RealmEvent.PlotFound f && f.plot().v() == t;
            case SCHEME, ABDUCT, STEAL -> e instanceof RealmEvent.PlotHatched p && p.plot().house().equals(h)
                    && (o.kind() == PlayerOrder.Kind.STEAL ? p.plot().prize().filter(id -> id.v() == t).isPresent()
                    : p.plot().victim().filter(id -> id.v() == t).isPresent()
                    && p.plot().kind() == (o.kind() == PlayerOrder.Kind.SCHEME
                    ? com.cybersicilian.exile.rules.realm.model.Plot.Kind.MURDER
                    : com.cybersicilian.exile.rules.realm.model.Plot.Kind.ABDUCT));
            case HOLD_PEACE -> false;
        });
    }
}
