package com.cybersicilian.exile.rules.realm.court;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.step.Forecast;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a ruling house's court hears before the season turns (docs/realms.md R8: court days; #1441): its vassals'
 * demands and discontent, matches for its heirs, the claims it may press, and the signs of plots against it, read from
 * the records the turn will start from ({@link Forecast}). In play the Council advises and a player signs.
 * Pure and seeded by the records alone. The same records give the same docket.
 */
public record Docket(HouseId house, int turn, List<Ask> asks) {
    /** Matches each heir is offered at once, best first. */
    public static final int MATCHES = 3;

    public Docket {
        asks = List.copyOf(asks);
    }

    /** The docket of {@code house}, asks in a fixed order: demands, discontent, matches (best first), claims, signs. */
    public static Docket of(Index ix, HouseId house) {
        return of(ix, house, MATCHES);
    }

    /** The table can page through every eligible match. A councillor need only consider the best few. */
    public static Docket of(Index ix, HouseId house, int matches) {
        List<Ask> demands = new ArrayList<>();
        List<Ask> discontent = new ArrayList<>();
        int low = ix.c.tuning().lowOpinion();
        for (Holding l : ix.s.holdings()) {
            if (!ix.houseOf(l).equals(Optional.of(house))) continue;
            Forecast.faction(ix, l).ifPresent(f -> demands.add(new Ask.Demand(f)));
            for (Holding v : ix.vassals(l)) {
                Forecast.mood(ix, v).filter(m -> m.opinion() <= low).ifPresent(m -> discontent.add(new Ask.Discontent(m)));
            }
        }
        List<Ask> asks = new ArrayList<>(demands);
        asks.addAll(discontent);
        Forecast.matches(ix, house, matches).forEach(m -> asks.add(new Ask.Match(m)));
        Forecast.pressable(ix, house).forEach(p -> asks.add(new Ask.Press(p)));
        for (Plot p : ix.s.plots()) {
            if (!p.against().equals(house) || p.struck() || p.sign().isEmpty()) continue;
            asks.add(new Ask.Warning(p.id(), p.sign().get(), p.signTurn(), Math.max(p.ripeTurn(), p.signTurn() + 1)));
        }
        return new Docket(house, ix.turn(), asks);
    }

    /** The asks an office answers, in docket order. */
    public List<Ask> by(Office o) {
        return asks.stream().filter(a -> a.office() == o).toList();
    }

    public Optional<Ask> ask(String key) {
        return asks.stream().filter(a -> a.key().equals(key)).findFirst();
    }
}
