package com.cybersicilian.exile.rules.sim;

import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.Genesis;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.Gift;
import com.cybersicilian.exile.rules.realm.world.PlayerDeed;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.Shock;
import com.cybersicilian.exile.rules.realm.world.SiegeOutcome;
import com.cybersicilian.exile.rules.realm.world.TieView;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.realm.world.WorldView;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * The off-screen world (docs/spacetime.md): its deep history, its records, and its seasons. The game asks, reports and
 * reads; it never waits.
 */
public interface SimService {
    /** OFF: no simulation here. NONE: no world made yet. MAKING: its history. LIVE. UNREACHABLE: it stands still and
     * what is reported waits. REFUSED: it will not go on ({@link Status#why}). */
    enum State { OFF, NONE, MAKING, LIVE, UNREACHABLE, REFUSED }

    /** {@code turn} of {@code until} seasons of history while it is being made. */
    record Status(State state, int turn, int until, String why) {
        static final Status OFF = new Status(State.OFF, 0, 0, "");
    }

    /** What a world is made from: {@code turns} seasons of history, founders {@code gap} hops apart, and the Starfall. */
    record Spec(TurnConfig config, List<Land> lands, List<Genesis.Quota> quotas, int gap, int turns,
                Optional<Starfall> starfall) {
    }

    record Starfall(int turn, int severity) {
    }

    /** The towns as the game has them, for the season that turns on them. */
    record Report(List<TownView> towns, List<TieView> ties, List<Shock> shocks,
                  @com.cybersicilian.exile.rules.realm.codec.Tree.Sparse List<com.cybersicilian.exile.rules.realm.world.CompanyView> companies) {
        public Report {
            companies = List.copyOf(companies);
        }

        /** A report without players' companies. */
        public Report(List<TownView> towns, List<TieView> ties, List<Shock> shocks) {
            this(towns, ties, shocks, List.of());
        }
    }

    /**
     * A season on the economy's own towns (#1845, docs/spacetime.md § The sim core): the database reads them from the
     * economy it runs under {@code economy} (the world's name). The game says only which realm land each Commons town
     * (by id) stands in, and which towns a player is near, so a siege there is fought on-screen.
     */
    record EconomyReport(String economy, Map<String, Integer> lands, Set<String> near,
                         List<com.cybersicilian.exile.rules.realm.world.CompanyView> companies) {
        public EconomyReport {
            lands = Map.copyOf(lands);
            near = Set.copyOf(near);
            companies = List.copyOf(companies);
        }

        /** A report without players' companies. */
        public EconomyReport(String economy, Map<String, Integer> lands, Set<String> near) {
            this(economy, lands, near, List.of());
        }
    }

    /**
     * How the world's calendar sits on the economy's clock (#2322, the rules crate's {@code simcore::calendar}): its
     * reckoning (months, days a month, the year of day 0), the years of history before the Fall ({@code Ages.before}),
     * and {@code offset}, the calendar day less the overworld's day ({@code day time / 24000}).
     */
    record Calendar(int months, int daysPerMonth, long yearOfDayZero, int before, long offset) {
    }

    /** The season that led to {@code turn}, and the records after it. */
    record Season(int turn, List<RealmEvent> events, RealmState after) {
    }

    /** The records once the history is made or a save is opened, and the towns they left. */
    record Opened(RealmState state, WorldView towns) {
    }

    /** A season of the chronicle. */
    record Past(int turn, List<RealmEvent> events) {
    }

    /** Hears the world come back, on the thread that polls for it. */
    interface Listener {
        void opened(Opened o);

        void season(Season s);
    }

    Status status();

    /** Asks for the world and its history. Does nothing once there is one. */
    void make(Spec spec);

    /** The records after the last season taken in; empty until a world is made or opened. */
    Optional<RealmState> records();

    /** What players did, for the next season. The same id counts once. */
    void deed(String id, PlayerOrder order);

    void deed(String id, SiegeOutcome siege);

    /** A gift a player's house gave a realm (#1918); the realm reads it next season as goodwill. */
    default void deed(String id, Gift gift) {
    }

    /** What players did in an undertaking (#1662, #3135); the realm reads it first thing next season. */
    default void deed(String id, PlayerDeed deed) {
    }

    /** Turns the next season on these towns, or on the rules' own when empty. */
    void turn(Optional<Report> report);

    /** Turns the next season on the economy's towns; where there is no simulation, on the rules' own. */
    default void turn(EconomyReport report) {
        turn(Optional.<Report>empty());
    }

    /**
     * Has the database turn the world's seasons on its economy's clock (#2322), on this report and calendar, from now
     * on: a season then passes while the server is off, and comes back here on its own. Sent again whenever the report
     * changes. True once the database turns them; false while it does not (yet), so the game turns them itself.
     */
    default boolean clock(EconomyReport report, Calendar calendar) {
        return false;
    }

    /** Whether the database acknowledged that it runs this realm on the economy clock. */
    default boolean clocked() {
        return false;
    }

    /** The last turn reported, whether or not it has come back yet. */
    int turn();

    /** The seasons from one turn to another, at most 400. */
    CompletableFuture<List<Past>> look(int from, int to);

    /** No simulation: nothing is made, and reports go nowhere. */
    SimService NONE = new SimService() {
        @Override
        public Status status() {
            return Status.OFF;
        }

        @Override
        public void make(Spec spec) {
        }

        @Override
        public Optional<RealmState> records() {
            return Optional.empty();
        }

        @Override
        public void deed(String id, PlayerOrder order) {
        }

        @Override
        public void deed(String id, SiegeOutcome siege) {
        }

        @Override
        public void turn(Optional<Report> report) {
        }

        @Override
        public int turn() {
            return 0;
        }

        @Override
        public CompletableFuture<List<Past>> look(int from, int to) {
            return CompletableFuture.completedFuture(List.of());
        }
    };
}
