package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.calendar.CalendarEvents;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_core.sim.SimEvents;
import com.cybersicilian.exile_core.sim.SimSetup;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The live world turn (docs/realms.md R4, #1423): each season the calendar passes is reported to the simulation, which
 * turns the off-screen world on it; what comes back is told into the Chronicle by the calendar (where townsfolk pick it
 * up as rumours, {@link RealmRumours}), and each hamlet it founded waits to be raised ({@link RealmHamlets}). A world
 * without a history, or without a simulation, never turns.
 */
final class RealmSeasons {
    /** Salience a season's event needs to be told. Lower than the history's: in play, a new hamlet is news. */
    static final int TOLD = 30;
    /** Salience past which a line is major. */
    private static final int MAJOR = 80;
    /** Seasons reported in one day at most, so a world far behind its calendar catches up without a flood. */
    private static final int CATCH_UP = 4;
    /** Blocks from a town's centre within which a player makes its siege an on-screen one. */
    private static final double NEAR = 2.0 * SettlementData.TOWN_RADIUS;

    /** The records the next season begins from, and the teller that has heard every season since. */
    private static Optional<RealmState> opened = Optional.empty();
    private static Prehistory.Teller teller;
    private static boolean awaitingEconomy;

    private RealmSeasons() {}

    static void init() {
        CalendarEvents.register(RealmSeasons::dayTurned);
        CollectorVisit.init();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) -> {
                    if(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p && p.tickCount%5==0)
                        RealmTithes.collect(p);
                });
        SimEvents.register(new SimEvents.Listener() {
            @Override
            public void opened(MinecraftServer server, SimService.Opened o) {
                opened = Optional.of(o.state());
                teller = null;
                awaitingEconomy = !SimSetup.annalEnabled();
            }

            @Override
            public void season(MinecraftServer server, SimService.Season s) {
                told(server, s);
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (awaitingEconomy && e.getServer().getTickCount() % 100 == 0) linkClock(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            awaitingEconomy = false;
            opened = Optional.empty();
            teller = null;
        });
    }

    // Commons links asynchronously. A short session may end before the first day boundary (#3634).
    // Give the database its initial report as soon as both sides are ready, without advancing the calendar.
    private static void linkClock(MinecraftServer server) {
        SimService sim = ExileServices.sim();
        if (sim.status().state() != SimService.State.LIVE || RealmData.get(server).made().isEmpty()) return;
        RealmPeoples.INSTANCE.ages().ifPresent(ages -> economy(server).ifPresent(report -> {
            sim.clock(report, calendar(server, ages));
            awaitingEconomy = false;
        }));
    }

    private static void dayTurned(MinecraftServer server, long day) {
        turnTo(server, day, CATCH_UP);
    }

    /**
     * Reports the seasons the calendar has passed since the last one reported, at most {@code most}; how many. Turns
     * wait in the link's outbox while the simulation is out of reach. A world on the economy's database turns on the
     * economy's clock there instead (#2322): the day's report and calendar go up, and the seasons come back on their own,
     * also those that passed while the server was off.
     */
    static int turnTo(MinecraftServer server, long day, int most) {
        SimService sim = ExileServices.sim();
        Optional<Prehistory.Ages> ages = RealmPeoples.INSTANCE.ages();
        if (ages.isEmpty() || RealmData.get(server).made().isEmpty() || sim.records().isEmpty()) return 0;
        Optional<SimService.EconomyReport> economy = economy(server);
        if (economy.isPresent() && sim.clock(economy.get(), calendar(server, ages.get()))) return 0;
        int due = ages.get().turnOn(WorldCalendar.reckoning(), day);
        if (sim.turn() >= due || most <= 0) return 0;
        var report = economy.or(() -> roster(server));
        int n = 0;
        while (sim.turn() < due && n < most) {
            if (report.isPresent()) sim.turn(report.get());
            else sim.turn(Optional.<SimService.Report>empty());
            n++;
        }
        return n;
    }

    /**
     * The season's towns when the database runs Commons' towns (#1845): it reads their people, treasuries, food and mood
     * from its own economy, so the game names only the land each stands in and the towns a player is near. Empty while
     * Commons runs its towns here, or none of them stands in a land the history surveyed.
     */
    static Optional<SimService.EconomyReport> economy(MinecraftServer server) {
        Map<String, Integer> lands = new TreeMap<>();
        Set<String> near = new TreeSet<>();
        String overworld = Level.OVERWORLD.location().toString();
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            if (!Settlement.SIMULATED.test(t.settlement) || !overworld.equals(t.dimension)) continue;
            RealmTrade.land(server, t.settlement.id).ifPresent(l -> lands.put(t.settlement.id.toString(), l.v()));
            BlockPos c = t.center;
            if (server.overworld().getNearestPlayer(c.getX(), c.getY(), c.getZ(), NEAR, false) != null) {
                near.add(t.settlement.id.toString());
            }
        }
        if (lands.isEmpty()) return Optional.empty();
        return Optional.of(new SimService.EconomyReport(server.getWorldData().getLevelName(), lands, near,
                RealmCompanies.report(server)));   // the players' houses and seats (#2309)
    }

    /**
     * The calendar as the database reads it (#2322): the reckoning, the history's years before the Fall, and the
     * calendar day less the overworld's day, so the database dates its own clock's days as the game dates them.
     */
    static SimService.Calendar calendar(MinecraftServer server, Prehistory.Ages ages) {
        Reckoning r = WorldCalendar.reckoning();
        return new SimService.Calendar(r.months().size(), r.daysPerMonth(), r.yearOfDayZero(), ages.before(),
                WorldCalendar.dated(server, 0));
    }

    /**
     * The economy overlay with zero mapped lands leaves the realm's own towns and their history in place.
     * A plain Report with zero towns would replace them. Never register the economy clock on a roster alone.
     */
    static Optional<SimService.EconomyReport> roster(MinecraftServer server) {
        if (SimSetup.annalEnabled() && SimSetup.annal().filter(w -> w.standaloneCompanies()).isEmpty())
            return Optional.empty();
        var companies = RealmCompanies.report(server);
        if (companies.isEmpty()) return Optional.empty();
        return Optional.of(new SimService.EconomyReport(server.getWorldData().getLevelName(), Map.of(), Set.of(), companies));
    }

    /** Forces the next season, whatever the calendar says ({@code /legends realm turn}). */
    static boolean force(MinecraftServer server) {
        if (RealmData.get(server).made().isEmpty() || ExileServices.sim().records().isEmpty()) return false;
        Optional<SimService.EconomyReport> economy = economy(server).or(() -> roster(server));
        if (economy.isPresent()) ExileServices.sim().turn(economy.get());
        else ExileServices.sim().turn(Optional.<SimService.Report>empty());
        return true;
    }

    private static void told(MinecraftServer server, SimService.Season s) {
        // Deliver gameplay events even when the chronicle teller cannot be constructed yet.
        RealmCredit.file(server, s);
        RealmLetters.onSeason(server, s);   // signed plot warnings & forged-claim letters (#2310)
        for (RealmEvent e : s.events()) {
            if (e instanceof RealmEvent.SiegeRaised r) {
                com.cybersicilian.exile_legends.raids.siege.RealmSieges.raised(server, r, s.after());
            }
        }
        RealmData data = RealmData.get(server);
        Optional<RealmData.Made> made = data.made();
        Optional<Prehistory.Ages> ages = RealmPeoples.INSTANCE.ages().map(a ->
                new Prehistory.Ages(a.before(), a.after(), a.starfall(), a.gap(), Math.min(a.told(), TOLD), a.beasts()));
        if (made.isEmpty() || ages.isEmpty() || (teller == null && opened.isEmpty())) return;
        LandSurvey survey = made.get().survey();
        Reckoning reckoning = WorldCalendar.reckoning();
        if (teller == null) {
            SimService.Spec spec = Prehistory.spec(server.overworld().getSeed(), survey, RealmPeoples.INSTANCE.peoples(),
                    PeopleNames.peoples(), ages.get());
            teller = new Prehistory.Teller(opened.get(), spec, survey, ages.get(), reckoning).recall(data.titles());
            data.resume(teller);
        }
        List<Prehistory.Line> lines = teller.tell(new SimService.Past(s.turn(), s.events()));
        data.titles(teller.titles());
        data.cards(teller.cards());
        data.profiles(teller.profiles());
        String overworld = Level.OVERWORLD.location().toString();
        int sea = server.overworld().getSeaLevel();
        for (Prehistory.Line l : lines) {
            ChronicleData.recordOn(server, l.day(), l.kind(), overworld, new BlockPos(l.at().x(), sea, l.at().z()),
                    Map.of("line", l.text(), "place", l.place()), List.of(), l.salience() >= MAJOR);
        }
        for (RealmEvent e : s.events()) {
            if (e instanceof RealmEvent.SiteMade m && m.site().kind() == Site.Kind.HAMLET) {
                LandSurvey.Spot at = survey.at(m.site());
                data.plan(new RealmData.Hamlet(m.site().id().v(), at.x(), at.z()));
            }
        }
        RealmBeastRaids.onSeason(server, s.turn());   // on-screen beast raids on player-near towns (#1694)
        RealmTithes.onSeason(server, s);   // a player's seat whose tithe fell short: Tax Evasion (#1501)
        RealmStory.season(server, s);   // the story's ledger takes the season in, and the director's pass runs (#1660, #3135)
        com.cybersicilian.exile_legends.story.SkaldPlay.onSeason(server, s.turn());   // Skald's `season.turn` triggers (#1722)
        ExileLegends.LOG.info("A season of the realms turned ({}): {} events, {} told, {} hamlets to raise", s.turn(),
                s.events().size(), lines.size(), data.hamlets().size());
    }
}
