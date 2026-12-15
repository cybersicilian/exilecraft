package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.story.Director;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.DelveChange;
import com.cybersicilian.exile.rules.story.delve.Delves;
import com.cybersicilian.exile.rules.story.delve.Goods;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.realm.RealmStory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.MinecraftServer;

/**
 * The live turn's delves (#2328): the world turn keeps writing sites after their chunks generated (a town sacked this
 * season, a lair a beast takes, a crypt that gains a grave), and the history's events are in hand only while the
 * story's ledger holds them ({@link RealmStory}). So each season, for every site one of its events touched, the site's
 * delve is planned again from the ledger as it stands, and a plan that changed is resolved into plain words as
 * {@link DelvePlans} does at world creation and handed to {@link DelveData#replan}. The built place follows later:
 * its plot when a player next goes in ({@code DelvePlots.catchUp}), and for a town that fell, its surface once no
 * player stands in it ({@link DelveRuins}).
 *
 * <p>Only the Chronicle's words for newly told events need the whole history heard again ({@link DelvePlans#lines});
 * that runs off the server's thread on a copy of the events, and the plans are kept on it afterwards. A season whose
 * events touch no site, or change no plan, costs one pass over the history for the sites it names.
 */
final class DelveSeasons {
    private DelveSeasons() {}

    static void init() {
        RealmStory.register(DelveSeasons::season);
    }

    /** The ids of the sites a season's events happened at, fell, were made or were taken as a lair. */
    static Set<Integer> touched(List<RealmEvent> events) {
        Set<Integer> out = new TreeSet<>();
        for (RealmEvent e : events) {
            e.head().site().ifPresent(id -> out.add(id.v()));
            if (e instanceof RealmEvent.SiteFell f) out.add(f.site().v());
            else if (e instanceof RealmEvent.SiteMade m) out.add(m.site().id().v());
            else if (e instanceof RealmEvent.BeastWoke b) out.add(b.beast().lair().v());
        }
        return out;
    }

    private static void season(MinecraftServer server, SimService.Season s, StoryWorld w) {
        DelveData data = DelveData.get(server);
        if (!data.planned()) return;   // made without a history, or its first plans are not kept yet
        Set<Integer> sites = touched(s.events());
        if (sites.isEmpty()) return;
        Optional<LedgerNames> names = RealmStory.names(server);
        Optional<LandSurvey> survey = RealmStory.survey(server);
        Optional<SimService.Spec> spec = RealmStory.spec(server);
        Optional<Prehistory.Ages> ages = RealmStory.ages();
        if (names.isEmpty() || survey.isEmpty() || spec.isEmpty() || ages.isEmpty()) return;

        List<Delve> changed = new ArrayList<>();
        Map<Long, String> known = new HashMap<>();   // lines the old plans already hold, by event
        Set<Long> wanted = new HashSet<>();           // events newly told, whose lines the Chronicle must give
        for (Delve d : Delves.plan(w, Director.Config.defaults(), sites)) {
            Optional<DelvePlanned> old = data.delve(d.site().id().v());
            if (DelveChange.between(old.map(DelvePlanned::delve), d).kind() == DelveChange.Kind.NONE) continue;
            changed.add(d);
            old.ifPresent(p -> known.putAll(p.lines()));
            for (Content c : d.contents()) if (c instanceof Content.Telling t) wanted.addAll(t.events());
        }
        if (changed.isEmpty()) return;
        wanted.removeAll(known.keySet());
        Set<PersonId> titled = Goods.titled(w);
        if (wanted.isEmpty()) {
            keep(server, w, names.get(), survey.get(), changed, known, titled, s.turn());
            return;
        }
        List<RealmEvent> history = List.copyOf(w.history());   // the ledger's own list grows on the server's thread
        CompletableFuture.supplyAsync(() -> DelvePlans.lines(history, spec.get(), ages.get(), wanted))
                .whenComplete((said, ex) -> server.execute(() -> {
                    if (!server.isRunning()) return;
                    if (ex != null) ExileLegends.LOG.error("The season's delves could not be told; they are kept untold", ex);
                    else known.putAll(said);
                    keep(server, w, names.get(), survey.get(), changed, known, titled, s.turn());
                }));
    }

    /** Keeps each changed plan with the world, and starts what follows from a change. On the server's thread. */
    private static void keep(MinecraftServer server, StoryWorld w, LedgerNames names, LandSurvey survey, List<Delve> changed,
                             Map<Long, String> said, Set<PersonId> titled, int turn) {
        int raised = 0, grew = 0, remade = 0;
        for (Delve d : changed) {
            Optional<DelvePlanned> next;
            try {
                next = DelvePlans.planned(d, w, names, survey, said, titled);
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("The delve of site {} could not be planned again", d.site().id().v(), ex);
                continue;
            }
            if (next.isEmpty()) continue;
            switch (take(server, w, names, next.get()).kind()) {
                case RAISED -> raised++;
                case GREW -> grew++;
                case REMADE -> remade++;
                case NONE -> { }
            }
        }
        ExileLegends.LOG.info("The season's delves ({}): {} raised, {} grew, {} remade", turn, raised, grew, remade);
    }

    /**
     * Takes one site's new plan: it replaces the old in its plot (or takes the next plot), its lair's beast is kept
     * beside it, and a place that had no delve before and has a town standing over it is marked for ruin.
     */
    static DelveChange take(MinecraftServer server, StoryWorld w, LedgerNames names, DelvePlanned next) {
        DelveData data = DelveData.get(server);
        DelveChange change = data.replan(next);
        if (change.kind() == DelveChange.Kind.NONE) return change;
        data.keepBeasts(DelvePlans.collectBeasts(w, names, List.of(next)));
        if (change.kind() == DelveChange.Kind.RAISED) DelveRuins.fell(server, next);
        return change;
    }
}
