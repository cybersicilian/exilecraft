package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.Annals;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.story.Director;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delves;
import com.cybersicilian.exile.rules.story.delve.Goods;
import com.cybersicilian.exile.rules.story.delve.Restless;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.server.MinecraftServer;

/**
 * The world's delves, planned at world creation while the history's events are still in hand (docs/emergent-dungeons.md,
 * #2344): {@link Delves#plan} gives the rooms and what they hold, and everything a built delve shows of the history is
 * resolved here into plain words, since only the sites are kept after creation. The one place a delve's kept facts are
 * gathered: what else a delve needs from the history (its restless dead, its goods) joins {@link #planned}, which the
 * live turn uses too for a site a season changed ({@link DelveSeasons}, #2328).
 */
public final class DelvePlans {
    private DelvePlans() {}

    /**
     * Plans every delve and keeps it with the world once made (called off the server thread, from the fleshing at world
     * creation). A failure is logged and leaves the world without delves; it never stops the rest of the fleshing.
     */
    public static void keep(MinecraftServer server, StoryWorld w, LedgerNames names, LandSurvey survey,
                            SimService.Spec spec, Prehistory.Ages ages) {
        List<DelvePlanned> made;
        List<DelveData.LairBeast> beasts;
        try {
            made = make(w, names, survey, spec, ages);
            beasts = collectBeasts(w, names, made);
        } catch (RuntimeException ex) {
            ExileLegends.LOG.error("The world's delves could not be planned", ex);
            return;
        }
        server.execute(() -> {
            if (!server.isRunning()) return;
            DelveData data = DelveData.get(server);
            data.keep(made);
            data.keepBeasts(beasts);
            ExileLegends.LOG.info("The world's delves: {} planned ({} lair beasts)", made.size(), beasts.size());
        });
    }

    /** Resolves each lair beast's kind, name, raid count, wronged houses and fallen hunters while history is in hand (#1694). */
    public static List<DelveData.LairBeast> collectBeasts(StoryWorld w, LedgerNames names, List<DelvePlanned> delves) {
        Map<Integer, Integer> raidsByBeast = new HashMap<>();
        Map<Integer, Integer> heroesBySite = new HashMap<>();
        for (RealmEvent e : w.history()) {
            if (e instanceof RealmEvent.BeastRaided br) {
                raidsByBeast.merge(br.beast().v(), 1, Integer::sum);
            } else if (e instanceof RealmEvent.PersonDied pd && pd.death() == RealmEvent.Death.BEAST) {
                e.head().site().ifPresent(s -> heroesBySite.merge(s.v(), 1, Integer::sum));
            }
        }
        Map<Integer, DelveData.LairBeast> out = new HashMap<>();
        for (DelvePlanned dp : delves) {
            for (Content c : dp.delve().contents()) {
                if (!(c instanceof Content.Lair lair)) continue;
                int id = lair.beast().id().v();
                if (out.containsKey(id)) continue;
                w.beast(lair.beast().id()).ifPresent(b -> {
                    List<String> wronged = b.wronged().stream()
                            .map(h -> names.name(com.cybersicilian.exile.rules.story.Ref.of(h)))
                            .toList();
                    int raids = raidsByBeast.getOrDefault(id, 0);
                    int heroes = heroesBySite.getOrDefault(b.lair().v(), 0);
                    out.put(id, new DelveData.LairBeast(id, b.kind(), names.name(lair.beast()), raids, wronged, heroes));
                });
            }
        }
        return List.copyOf(out.values());
    }

    /**
     * The delve of every site that makes one, in site order, each at its site's block position, with the names of its
     * graves' dead and a line for each event its tellings name. An event the Chronicle has no words for is left out.
     */
    public static List<DelvePlanned> make(StoryWorld w, LedgerNames names, LandSurvey survey, SimService.Spec spec,
                                          Prehistory.Ages ages) {
        List<Delve> delves = Delves.plan(w, Director.Config.defaults());
        if (delves.isEmpty()) return List.of();
        Set<Long> told = new HashSet<>();
        for (Delve d : delves) {
            for (Content c : d.contents()) if (c instanceof Content.Telling t) told.addAll(t.events());
        }
        Map<Long, String> said = lines(w.history(), spec, ages, told);
        Set<PersonId> titled = Goods.titled(w);
        List<DelvePlanned> out = new ArrayList<>();
        for (Delve d : delves) planned(d, w, names, survey, said, titled).ifPresent(out::add);
        return out;
    }

    /**
     * One delve as the world keeps it: its site's block position, the names of its graves' dead and the line each event
     * its tellings name says ({@code said}, by event id; an event with no line is left out). Empty when the ledger no
     * longer has the site. The live turn makes a changed site's plan with this while the season's events are in hand
     * ({@link DelveSeasons}, #2328).
     */
    static Optional<DelvePlanned> planned(Delve d, StoryWorld w, LedgerNames names, LandSurvey survey,
                                          Map<Long, String> said, Set<PersonId> titled) {
        Optional<Site> site = w.site(d.site().id());
        if (site.isEmpty()) return Optional.empty();
        LandSurvey.Spot at = survey.at(site.get());
        Map<Long, String> dead = new HashMap<>();
        Map<Long, String> lines = new HashMap<>();
        for (Content c : d.contents()) {
            if (c instanceof Content.Grave g) dead.put((long) g.dead().id().v(), names.name(g.dead()));
            if (c instanceof Content.Telling t) {
                for (long id : t.events()) {
                    String line = said.get(id);
                    if (line != null) lines.put(id, line);
                }
            }
        }
        return Optional.of(new DelvePlanned(d, at.x(), at.z(), dead, lines, Restless.of(d, w), Goods.of(d, w, titled)));
    }

    /**
     * The Chronicle's words for the events wanted, dated as the Chronicle dates them. The Annals must hear the whole
     * history in order to name what it tells, so it hears every event and keeps the wanted ones.
     */
    public static Map<Long, String> lines(List<RealmEvent> history, SimService.Spec spec, Prehistory.Ages ages, Set<Long> wanted) {
        Map<Long, String> out = new HashMap<>();
        if (wanted.isEmpty()) return out;
        Annals annals = new Annals(Prehistory.genesis(spec), spec.lands(), spec.config(), (int) ages.year(0));
        for (RealmEvent e : history) {
            long id = e.head().id();
            Optional<String> text;
            try {
                text = annals.tell(e, wanted.contains(id) ? 0 : Integer.MAX_VALUE);   // it learns from each either way
            } catch (RuntimeException ex) {
                continue;   // no words for it: left out, never made up
            }
            if (!wanted.contains(id) || text.isEmpty() || text.get().equals(e.key().value())) continue;
            out.put(id, ChronicleText.when(ages.day(Reckonings.FALL, e.turn())) + ", " + text.get() + ".");
        }
        return out;
    }
}
