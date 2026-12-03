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
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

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

    /** The records the next season begins from, and the teller that has heard every season since. */
    private static Optional<RealmState> opened = Optional.empty();
    private static Prehistory.Teller teller;

    private RealmSeasons() {}

    static void init() {
        CalendarEvents.register(RealmSeasons::dayTurned);
        SimEvents.register(new SimEvents.Listener() {
            @Override
            public void opened(MinecraftServer server, SimService.Opened o) {
                opened = Optional.of(o.state());
                teller = null;
            }

            @Override
            public void season(MinecraftServer server, SimService.Season s) {
                told(server, s);
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            opened = Optional.empty();
            teller = null;
        });
    }

    private static void dayTurned(MinecraftServer server, long day) {
        turnTo(server, day, CATCH_UP);
    }

    /**
     * Reports the seasons the calendar has passed since the last one reported, at most {@code most}; how many. Turns
     * wait in the link's outbox while the simulation is out of reach.
     */
    static int turnTo(MinecraftServer server, long day, int most) {
        SimService sim = ExileServices.sim();
        Optional<Prehistory.Ages> ages = RealmPeoples.INSTANCE.ages();
        if (ages.isEmpty() || RealmData.get(server).made().isEmpty() || sim.records().isEmpty()) return 0;
        int due = ages.get().turnOn(WorldCalendar.reckoning(), day);
        int n = 0;
        while (sim.turn() < due && n < most) {
            sim.turn(Optional.empty());   // the rules' own towns until Commons reports its own (#1845)
            n++;
        }
        return n;
    }

    /** Forces the next season, whatever the calendar says ({@code /legends realm turn}). */
    static boolean force(MinecraftServer server) {
        if (RealmData.get(server).made().isEmpty() || ExileServices.sim().records().isEmpty()) return false;
        ExileServices.sim().turn(Optional.empty());
        return true;
    }

    private static void told(MinecraftServer server, SimService.Season s) {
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
        }
        List<Prehistory.Line> lines = teller.tell(new SimService.Past(s.turn(), s.events()));
        data.titles(teller.titles());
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
        ExileLegends.LOG.info("A season of the realms turned ({}): {} events, {} told, {} hamlets to raise", s.turn(),
                s.events().size(), lines.size(), data.hamlets().size());
    }
}
