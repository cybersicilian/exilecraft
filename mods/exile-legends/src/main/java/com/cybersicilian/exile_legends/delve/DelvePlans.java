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
 * gathered: what else a delve needs from the history (its restless dead, its goods) joins {@link #make}.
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
        try {
            made = make(w, names, survey, spec, ages);
        } catch (RuntimeException ex) {
            ExileLegends.LOG.error("The world's delves could not be planned", ex);
            return;
        }
        server.execute(() -> {
            if (!server.isRunning()) return;
            DelveData.get(server).keep(made);
            ExileLegends.LOG.info("The world's delves: {} planned", made.size());
        });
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
        Map<Long, String> said = lines(w, spec, ages, told);
        Set<PersonId> titled = Goods.titled(w);
        List<DelvePlanned> out = new ArrayList<>();
        for (Delve d : delves) {
            Optional<Site> site = w.site(d.site().id());
            if (site.isEmpty()) continue;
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
            out.add(new DelvePlanned(d, at.x(), at.z(), dead, lines, Restless.of(d, w), Goods.of(d, w, titled)));
        }
        return out;
    }

    /**
     * The Chronicle's words for the events wanted, dated as the Chronicle dates them. The Annals must hear the whole
     * history in order to name what it tells, so it hears every event and keeps the wanted ones.
     */
    private static Map<Long, String> lines(StoryWorld w, SimService.Spec spec, Prehistory.Ages ages, Set<Long> wanted) {
        Map<Long, String> out = new HashMap<>();
        if (wanted.isEmpty()) return out;
        Annals annals = new Annals(Prehistory.genesis(spec), spec.lands(), spec.config(), (int) ages.year(0));
        for (RealmEvent e : w.history()) {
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
