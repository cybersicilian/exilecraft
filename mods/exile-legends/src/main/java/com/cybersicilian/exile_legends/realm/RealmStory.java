package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_core.sim.SimEvents;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The ledger as the director reads it, live (docs/exile-ai.md § Narrative events each season, #1660, #3135): the
 * records the simulation last sent, this world's lands and towns, and every event the history told. The save keeps
 * none of the history's events (the records stay in the simulation), so once a world is opened they are read back
 * from it a page at a time, off the server's tick, and each season that turns after adds its own. Until they are all
 * here there is no story world, and whoever asks waits: seasons that turn meanwhile are kept and told in order once
 * the history is whole.
 */
public final class RealmStory {
    /** Hears each season once the ledger holds it: the director's pass, the storyteller's day, the roads' scenes. */
    public interface Listener {
        void season(MinecraftServer server, SimService.Season season, StoryWorld now);
    }

    /** Seasons a page ({@link SimService#look}). */
    private static final int PAGE = 400;
    /** Ticks before the history is asked for again after it could not be read. */
    private static final int RETRY = 1200;

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<RealmEvent> HISTORY = new ArrayList<>();
    private static final List<SimService.Season> WAITING = new ArrayList<>();
    private static Optional<WorldView> towns = Optional.empty();
    private static SimService.Spec spec;
    private static boolean whole;
    /** The reading under way: a later one (the world opened again) makes an earlier one's pages stale. */
    private static int reading;
    private static boolean busy;
    private static int retryAt;
    private static RealmState read;
    private static StoryWorld world;
    private static LedgerNames names;

    private RealmStory() {}

    static void init() {
        SimEvents.register(new SimEvents.Listener() {
            @Override
            public void opened(MinecraftServer server, SimService.Opened o) {
                reset();
                towns = Optional.of(o.towns());
                begin(server, o.state().turn());
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            reset();
            towns = Optional.empty();
            spec = null;
        });
    }

    public static void register(Listener l) {
        LISTENERS.add(l);
    }

    private static void reset() {
        HISTORY.clear();
        WAITING.clear();
        whole = false;
        busy = false;
        reading++;
        read = null;
        world = null;
        names = null;
    }

    /** Reads the history's seasons back, 1 to {@code turn}, a page after a page. */
    private static void begin(MinecraftServer server, int turn) {
        if (busy || whole) return;
        busy = true;
        page(server, ++reading, 1, turn, new ArrayList<>());
    }

    private static void page(MinecraftServer server, int mine, int from, int to, List<RealmEvent> got) {
        if (from > to) {
            server.execute(() -> landed(server, mine, got));
            return;
        }
        ExileServices.sim().look(from, Math.min(from + PAGE - 1, to)).whenComplete((seasons, ex) -> server.execute(() -> {
            if (mine != reading) return;
            if (ex != null || seasons == null || seasons.isEmpty()) {
                busy = false;
                retryAt = server.getTickCount() + RETRY;
                ExileLegends.LOG.warn("The story's ledger could not read the history back from season {}; it asks again",
                        from, ex);
                return;
            }
            seasons.forEach(s -> got.addAll(s.events()));
            page(server, mine, from + PAGE, to, got);
        }));
    }

    private static void landed(MinecraftServer server, int mine, List<RealmEvent> got) {
        if (mine != reading || !server.isRunning()) return;
        HISTORY.clear();
        HISTORY.addAll(got);
        busy = false;
        whole = true;
        List<SimService.Season> kept = List.copyOf(WAITING);
        WAITING.clear();
        ExileLegends.LOG.info("The story's ledger holds the history: {} events, {} seasons waited for it", got.size(),
                kept.size());
        kept.forEach(s -> tell(server, s));
    }

    /** A season turned ({@code RealmSeasons}): its events join the ledger, and the listeners hear it. */
    static void season(MinecraftServer server, SimService.Season s) {
        if (!whole) {
            WAITING.add(s);
            if (!busy) begin(server, Math.max(0, s.turn() - WAITING.size()));
            return;
        }
        tell(server, s);
    }

    private static void tell(MinecraftServer server, SimService.Season s) {
        HISTORY.addAll(s.events());
        read = null;
        Optional<StoryWorld> now = build(server, s.after());
        if (now.isEmpty()) return;
        for (Listener l : LISTENERS) {
            try {
                l.season(server, s, now.get());
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("A season's story could not be told", ex);
            }
        }
    }

    /**
     * The ledger now; empty in a world without a history or a simulation, and while the history is still being read
     * back (it is asked for again here if an earlier reading failed).
     */
    public static Optional<StoryWorld> world(MinecraftServer server) {
        Optional<RealmState> records = ExileServices.sim().records();
        if (records.isEmpty()) return Optional.empty();
        if (!whole) {
            if (!busy && towns.isPresent() && server.getTickCount() >= retryAt) begin(server, records.get().turn());
            return Optional.empty();
        }
        return build(server, records.get());
    }

    private static Optional<StoryWorld> build(MinecraftServer server, RealmState records) {
        if (world != null && read == records) return Optional.of(world);
        Optional<RealmData.Made> made = RealmData.get(server).made();
        Optional<Prehistory.Ages> ages = RealmPeoples.INSTANCE.ages();
        if (made.isEmpty() || ages.isEmpty() || towns.isEmpty()) return Optional.empty();
        if (spec == null) spec = Prehistory.spec(server.overworld().getSeed(), made.get().survey(),
                RealmPeoples.INSTANCE.peoples(), PeopleNames.peoples(), ages.get());
        WorldView view = new WorldView(spec.lands(), towns.get().towns(), towns.get().ties(), List.of(), List.of(), List.of());
        world = new StoryWorld(records, view, spec.config(), HISTORY);
        names = new LedgerNames(world, PeopleNames.peoples(), spec.config().seed(), (int) ages.get().year(0),
                t -> ChronicleText.seasonOf(ages.get().day(Reckonings.FALL, t)));
        read = records;
        return Optional.of(world);
    }

    /** The ledger's names as the Chronicle gives them, for the ledger {@link #world} returns. */
    public static Optional<LedgerNames> names(MinecraftServer server) {
        return world(server).map(w -> names);
    }

    /** What the history was made from (its lands, config and quotas), once the ledger {@link #world} returns is whole. */
    public static Optional<SimService.Spec> spec(MinecraftServer server) {
        return world(server).map(w -> spec);
    }

    /** The history's ages (its years before the Fall, what it tells), as the data packs give them. */
    public static Optional<Prehistory.Ages> ages() {
        return RealmPeoples.INSTANCE.ages();
    }

    /** The lands as they were surveyed, with where each and its sites are; empty in a world made without a history. */
    public static Optional<LandSurvey> survey(MinecraftServer server) {
        return RealmData.get(server).made().map(RealmData.Made::survey);
    }

    /** The middle of a land, in blocks. */
    public static Optional<LandSurvey.Spot> middle(MinecraftServer server, LandId land) {
        return survey(server).filter(s -> land.v() >= 0 && land.v() < s.lands().size()).map(s -> s.middle(land));
    }

    /** The world's seed for the story's own seeded picks. */
    public static long seed(MinecraftServer server) {
        return server.overworld().getSeed();
    }
}
