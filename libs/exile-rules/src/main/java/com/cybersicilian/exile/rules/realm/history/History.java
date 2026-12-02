package com.cybersicilian.exile.rules.realm.history;

import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.TurnResult;
import com.cybersicilian.exile.rules.realm.WorldTurn;
import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.WorldView;

/**
 * Deep history: the live world turn's own rules, four turns a year, with {@link SyntheticTowns} standing in for
 * Commons between turns. Same seed, same history. The worldgen glue runs it from year −300 to −60 (960 turns), then
 * a Starfall shock, then the Founding Record's last 60 years.
 */
public final class History {
    private History() {
    }

    /** Sees every turn's result and the world it ran against. */
    @FunctionalInterface
    public interface Sink {
        void accept(TurnResult result, WorldView world);
    }

    public record Outcome(RealmState state, WorldView world) {
    }

    public static Outcome run(RealmState genesis, WorldView world0, TurnConfig config, int years, Sink sink) {
        Geo geo = Geo.of(world0.lands());
        RealmState s = genesis;
        WorldView w = world0;
        for (int i = 0; i < years * 4; i++) {
            TurnResult r = WorldTurn.run(s, w, config, geo);
            sink.accept(r, w);
            w = SyntheticTowns.advance(w, r, config, geo);
            s = r.next();
        }
        return new Outcome(s, w);
    }
}
