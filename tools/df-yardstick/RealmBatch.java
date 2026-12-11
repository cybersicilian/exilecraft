package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.history.Annals;
import com.cybersicilian.exile.rules.realm.history.History;
import java.util.*;

/** Emits aggregate-only TSV; no DF data is read by the simulation. */
public final class RealmBatch {
    public static void main(String[] args) {
        int years = Integer.parseInt(args[0]);
        for (int n = 1; n < args.length; n++) {
            long seed = Long.parseLong(args[n]);
            var f = RealmFixture.setup(seed, 40);
            var annals = new Annals(f.genesis(), f.lands(), f.config(), 0);
            var counts = new TreeMap<String, Integer>();
            var figures = new HashSet<Long>();
            var sites = new HashSet<Integer>();
            var outcome = History.run(f.genesis(), f.world(), f.config(), years, (r, w) -> {
                for (var e : r.events()) {
                    if (annals.line(e).isPresent()) {
                        counts.merge(e.getClass().getSimpleName(), 1, Integer::sum);
                        figures.addAll(e.figures());
                        e.head().site().ifPresent(id -> sites.add(id.v()));
                    }
                }
            });
            var state = outcome.state();
            long peopleTold = state.people().stream().filter(p -> figures.contains((long) p.id().v())).count();
            long sitesTold = state.sites().stream().filter(s -> sites.contains(s.id().v())).count();
            System.out.printf("run\t%d\t%d\t%d\t%d\t%d\t%d%n", seed, years, state.people().size(), peopleTold, state.sites().size(), sitesTold);
            counts.forEach((kind, count) -> System.out.printf("event\t%s\t%d%n", kind, count));
        }
    }
}
