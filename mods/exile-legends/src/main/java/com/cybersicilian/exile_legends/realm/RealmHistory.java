package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;
import com.cybersicilian.exile.rules.story.facts.SiteAccounts;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.LandSurveyor;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_core.sim.SimSetup;
import com.cybersicilian.exile_core.world.prep.WorldPrep;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/**
 * A new world's history, made before its spawn is prepared (docs/lore-generation.md § At world creation): the map is read
 * as lands, the simulation is asked for the centuries on them, and what it tells is written into the Chronicle by the
 * calendar. A world whose simulation can't be reached waits and says so (docs/spacetime.md); one that has no simulation, or
 * began without a history, goes on as it is.
 */
final class RealmHistory {
    private static final WorldPrep.Stage STAGE = WorldPrep.declare("exile_legends:ages", 25, 300, "The ages before the Wake");
    /**
     * The stage's bar, in parts one after another (WorldPrep.Stage#share): reading the lands, the simulation's years,
     * then reading its seasons back. One bar for all three, so it never starts again from nothing (Ian, 2026-12-13: "the
     * progress bar jumps back ... during lore generation").
     */
    private static final double LANDS_TO = 0.5;
    private static final double YEARS_TO = 0.9;
    /** Seasons a page ({@link SimService#look}). */
    private static final int PAGE = 400;
    /** Salience past which a line is major. */
    private static final int MAJOR = 80;
    /**
     * The land survey's version: a world still owed its history reuses the lands it read at an earlier start only if
     * they were read by this one. Bump it when RealmLands or what it reads changes what a survey holds.
     */
    private static final int SURVEY = 1;

    private RealmHistory() {}

    static void beforeSpawn(MinecraftServer server) {
        RealmData data = RealmData.get(server);
        if (data.made().isPresent() || ExileServices.sim().status().state() == SimService.State.OFF) return;
        if (!data.owed()) {
            // The creation choice only applies before the first attempt. An interrupted survey still resumes.
            var level = server.overworld();
            if (level.getGameTime() > 0 || level.getGameRules().getBoolean(RealmInit.SKIP_HISTORY)) return;
            data.owe();
        }
        STAGE.begin();
        try {
            make(server, data);
        } catch (RuntimeException ex) {
            ExileLegends.LOG.error("The world's history could not be made; it is asked for again at the next start", ex);
        } finally {
            STAGE.end();
        }
    }

    private static void make(MinecraftServer server, RealmData data) {
        Optional<Prehistory.Ages> ages = RealmPeoples.INSTANCE.ages();
        if (ages.isEmpty() || RealmPeoples.INSTANCE.peoples().isEmpty()) {
            ExileLegends.LOG.warn("No history for this world: no peoples or ages in the data");
            return;
        }
        Optional<LandSurvey> kept = data.surveyed(SURVEY);
        LandSurvey survey;
        if (kept.isPresent()) {
            survey = kept.get();
            ExileLegends.LOG.info("The world's history: {} lands kept from an earlier start, not read again", survey.lands().size());
        } else {
            STAGE.share(0, LANDS_TO);
            Optional<LandSurvey> read = survey(server);
            if (read.isEmpty()) return;
            survey = read.get();
            data.surveyed(survey, SURVEY);
        }
        SimService.Spec spec = Prehistory.spec(server.overworld().getSeed(), survey, RealmPeoples.INSTANCE.peoples(),
                PeopleNames.peoples(), ages.get());
        STAGE.share(LANDS_TO, YEARS_TO);
        long simulationBegan = System.nanoTime();
        ExileServices.sim().make(spec);
        if (!await(server, () -> ExileServices.sim().records().isPresent() && ExileServices.sim().status().state() == SimService.State.LIVE,
                () -> {}, true)) return;
        long simulationDone = System.nanoTime();

        RealmState records = ExileServices.sim().records().orElseThrow();
        Prehistory.Teller teller = new Prehistory.Teller(spec, records.sites(), survey, ages.get(), Reckonings.FALL);
        List<Prehistory.Line> told = new ArrayList<>();
        List<RealmEvent> events = new ArrayList<>();
        STAGE.share(YEARS_TO, 1);
        for (int from = 1; from <= spec.turns(); from += PAGE) {
            STAGE.progress(from - 1, spec.turns());
            STAGE.detail(Component.translatableWithFallback("exile_legends.ages.seasons", "Telling the seasons: %s of %s",
                    from - 1, spec.turns()));
            CompletableFuture<List<SimService.Past>> page = ExileServices.sim().look(from, Math.min(from + PAGE - 1, spec.turns()));
            if (!await(server, page::isDone)) return;
            List<SimService.Past> seasons = page.join();
            if (seasons.isEmpty()) throw new IllegalStateException("the simulation would not read back its seasons from " + from);
            seasons.forEach(s -> {
                told.addAll(teller.tell(s));
                events.addAll(s.events());
            });
        }
        long seasonsDone = System.nanoTime();
        String overworld = Level.OVERWORLD.location().toString();
        int sea = server.overworld().getSeaLevel();
        for (Prehistory.Line l : told) {
            ChronicleData.recordOn(server, l.day(), l.kind(), overworld, new BlockPos(l.at().x(), sea, l.at().z()),
                    Map.of("line", l.text(), "place", l.place()), List.of(), l.salience() >= MAJOR);
        }
        StoryWorld world = RealmLore.world(spec, records, events);
        LedgerNames names = RealmLore.names(world, spec.config().seed(), ages.get());
        data.make(new RealmData.Made(survey, records.sites(), SiteAccounts.of(world, names, atSites(told))));
        data.titles(teller.titles());
        data.cards(teller.cards());
        data.profiles(teller.profiles());
        RealmLore.flesh(server, spec, world, names, ages.get(), survey);   // story facts, off the server thread (#1658)
        long recorded = System.nanoTime();
        ExileLegends.LOG.info("The world's history: {} lands, {} seasons, {} lines in the Chronicle, {} sites", survey.lands().size(),
                spec.turns(), told.size(), records.sites().size());
        ExileLegends.LOG.info("The world's history: simulation {} s, seasons read and told {} s, Chronicle and lore setup {} s",
                seconds(simulationDone - simulationBegan), seconds(seasonsDone - simulationDone), seconds(recorded - seasonsDone));
    }

    private static String seconds(long nanos) {
        return String.format(Locale.ROOT, "%.1f", nanos / 1e9);
    }

    /** The Chronicle's lines by the site they happened at, dated as the Chronicle dates them (#1634). */
    private static Map<Integer, List<String>> atSites(List<Prehistory.Line> told) {
        Map<Integer, List<String>> out = new HashMap<>();
        for (Prehistory.Line l : told) {
            l.site().ifPresent(s -> out.computeIfAbsent(s.v(), k -> new ArrayList<>()).add(ChronicleText.when(l.day()) + ", " + l.text()));
        }
        return out;
    }

    /** The map read as lands (the slow part: every region's terrain); empty when it can't be or the server stops. */
    private static Optional<LandSurvey> survey(MinecraftServer server) {
        AtomicLong lands = new AtomicLong();   // the most heard so far: SurveyBar.pack
        long began = System.nanoTime();
        Optional<CompletableFuture<LandSurvey>> read = ExileServices.lands().survey(server, new LandSurveyor.Progress() {
            @Override
            public void found(int done, int total) {
                lands.accumulateAndGet(SurveyBar.pack(0, done, total), Math::max);
            }

            @Override
            public void read(int done, int total) {
                lands.accumulateAndGet(SurveyBar.pack(1, done, total), Math::max);
            }
        });
        if (read.isEmpty()) {
            ExileLegends.LOG.warn("No history for this world: its map has no named regions");
            return Optional.empty();
        }
        STAGE.detail(Component.translatableWithFallback("exile_legends.ages.lands", "Reading the lands"));
        if (!await(server, read.get()::isDone, () -> SurveyBar.show(STAGE, lands.get()), false)) return Optional.empty();
        LandSurvey survey = read.get().join();
        ExileLegends.LOG.info("The world's history: {} lands read in {} s", survey.lands().size(),
                String.format(Locale.ROOT, "%.1f", (System.nanoTime() - began) / 1e9));
        return Optional.of(survey);
    }

    /** Takes in the simulation's news until it's done; false when the server stops or the simulation will not go on. */
    private static boolean await(MinecraftServer server, BooleanSupplier done) {
        return await(server, done, () -> {}, false);
    }

    /**
     * As above, running each first on every look (on the server thread: to move the bar); {@code years} moves the bar
     * by the simulation's years, only while this world's history is being made (a status left from before must not
     * move the bar while the lands are read).
     */
    private static boolean await(MinecraftServer server, BooleanSupplier done, Runnable each, boolean years) {
        SimService.State last = null;
        while (!done.getAsBoolean()) {
            each.run();
            SimSetup.poll(server);
            SimService.Status s = ExileServices.sim().status();
            if (!server.isRunning()) return false;
            if (s.state() == SimService.State.REFUSED || s.state() == SimService.State.OFF) {
                ExileLegends.LOG.error("No history for this world yet: {}", s.why());
                return false;
            }
            if (years && s.state() == SimService.State.MAKING) {
                STAGE.progress(s.turn(), s.until());
                STAGE.detail(Component.translatableWithFallback("exile_legends.ages.year", "Year %s of %s", s.turn() / 4, s.until() / 4));
            } else if (s.state() == SimService.State.UNREACHABLE && s.state() != last) {
                STAGE.detail(Component.translatableWithFallback("exile_legends.ages.unreachable", "The simulation is out of reach; waiting for it"));
                ExileLegends.LOG.warn("The world waits for its history: the simulation is out of reach");
            }
            last = s.state();
            try {
                Thread.sleep(50);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return true;
    }
}
