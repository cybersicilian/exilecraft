package com.cybersicilian.exile.rules.sim;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.codec.RealmCodec;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.realm.event.Apply;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.SiegeOutcome;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A world's link to its simulation (libs/exile-sim/module): one thread that does the asking, and a game side that never
 * waits for it. What the game reports goes into an outbox in order and stays there until the season it fed has come
 * back and been taken in by {@link #poll}. The save keeps the outbox and the last turn taken in, so opening a save puts
 * the ledger back to that turn and sends the rest again; the module counts a deed or a season once.
 */
public final class SimClient implements SimService, AutoCloseable {
    /** Opens the wire as the identity a token stands for, or as a new one when it is blank. */
    public interface Wires {
        SimWire open(String token) throws IOException;
    }

    /** Something reported that its season has not come back for. */
    public sealed interface Pending {
        record Deed(String id, String act) implements Pending {
        }

        record Turn(int turn, String report) implements Pending {
        }
    }

    /** What the world's save keeps: its identity, the last turn taken in (-1 before any), and what is still owed. */
    public record Save(String token, int taken, List<Pending> outbox) {
        public static final Save NEW = new Save("", -1, List.of());

        public Save {
            outbox = List.copyOf(outbox);
        }
    }

    private sealed interface Arrived {
        record Open(int turn, Opened opened) implements Arrived {
        }

        record Turned(int turn, List<RealmEvent> events) implements Arrived {
        }
    }

    private record Look(int from, int to, CompletableFuture<List<Past>> answer) {
    }

    /** The module refused something it will refuse again. */
    private static final class Refused extends Exception {
        Refused(String why) {
            super(why);
        }
    }

    /** One identity, one world: its name. */
    private static final String NAME = "world";
    private static final long PROGRESS_MS = 1_000;
    private static final long MAX_WAIT_MS = 60_000;
    /** Looks at an unmoving history before asking for it again. */
    private static final int STALLED = 10;
    /**
     * Times an unmoving history is asked for again before the client gives it up as refused: a module that fails the
     * same season every time (a panic rolls the slice back) would otherwise hold the world's start forever. The world
     * then goes on without it and asks again at its next start, where a fixed module picks the history up.
     */
    private static final int KICKS = 6;

    private final Wires wires;
    private final Consumer<String> log;
    private final long retryMs;
    /** The server's key for its database's gate (#1773), or blank. */
    private final Supplier<String> key;
    private final Thread worker;

    // Shared, under this.
    private String token;
    private int taken;
    private final List<Pending> outbox;
    /** How many of the outbox, from its head, the module has had since the world was opened. */
    private int sent;
    private final Deque<Arrived> arrived = new ArrayDeque<>();
    private final Deque<Look> looks = new ArrayDeque<>();
    private Spec spec;
    private Status status;
    private RealmState records;
    private boolean closed;
    /**
     * Something was asked since the worker last looked (a spec, a report, a look). The worker reads what to do, then talks
     * to the database unlocked, then sleeps: a notify in between would be lost and it would sleep through the ask, so
     * the ask is kept here until a sleep sees it.
     */
    private boolean poked;
    /** Someone asked for the world's identity ({@link #identity}): the wire opens for it even with no world asked for. */
    private boolean wanted;

    // The worker's own.
    private SimWire wire;
    /** The database has heard which contract this game speaks, and serves it ({@link SimContract}). */
    private boolean spoken;
    private long world = -1;
    private boolean opened;
    private int progress = -1;
    private int unmoved;
    /** Times the history was asked for again since it last moved. */
    private int kicks;

    public SimClient(Wires wires, Save save, Consumer<String> log, long retryMs) {
        this(wires, save, log, retryMs, () -> System.getenv("EXILE_SIM_KEY"));
    }

    public SimClient(Wires wires, Save save, Consumer<String> log, long retryMs, Supplier<String> key) {
        this.wires = wires;
        this.log = log;
        this.retryMs = retryMs;
        this.key = key;
        token = save.token();
        taken = save.taken();
        outbox = new ArrayList<>(save.outbox());
        status = new Status(State.NONE, taken, taken, "");
        worker = Thread.ofPlatform().daemon().name("exile-sim").start(this::work);
    }

    @Override
    public synchronized Status status() {
        return status.state() == State.LIVE ? new Status(State.LIVE, taken, taken, "") : status;
    }

    @Override
    public synchronized void make(Spec s) {
        if (taken >= 0 || spec != null) return;
        spec = s;
        poke();
    }

    @Override
    public synchronized Optional<RealmState> records() {
        return Optional.ofNullable(records);
    }

    @Override
    public void deed(String id, PlayerOrder order) {
        report(new Pending.Deed(id, act(order)));
    }

    @Override
    public void deed(String id, SiegeOutcome siege) {
        report(new Pending.Deed(id, act(siege)));
    }

    @Override
    public synchronized void turn(Optional<Report> report) {
        report(new Pending.Turn(turn() + 1, report.map(r -> Json.write(Tree.encode(r))).orElse("")));
    }

    @Override
    public synchronized void turn(EconomyReport r) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("economy", r.economy());
        o.put("lands", new TreeMap<>(r.lands()));
        o.put("near", new ArrayList<>(new TreeSet<>(r.near())));
        if (!r.companies().isEmpty()) o.put("companies", Tree.encode(r.companies()));   // players' houses (#2309)
        report(new Pending.Turn(turn() + 1, Json.write(o)));
    }

    @Override
    public synchronized int turn() {
        int t = taken;
        for (Pending p : outbox) if (p instanceof Pending.Turn x) t = x.turn();
        return t;
    }

    @Override
    public synchronized CompletableFuture<List<Past>> look(int from, int to) {
        if (status.state() != State.LIVE) return CompletableFuture.completedFuture(List.of());
        Look l = new Look(from, to, new CompletableFuture<>());
        looks.add(l);
        poke();
        return l.answer();
    }

    /** Takes in what has come back, on the game's thread. */
    public void poll(Listener l) {
        for (Arrived a; (a = take()) != null; ) {
            switch (a) {
                case Arrived.Open o -> l.opened(o.opened());
                case Arrived.Turned t -> l.season(new Season(t.turn(), t.events(), records().orElseThrow()));
            }
        }
    }

    public synchronized Save save() {
        return new Save(token, taken, outbox);
    }

    /**
     * The world's one identity in its database (#2320): the token its realm speaks as, which every other system of the
     * world (the economy, the factory lines) uses too, so the database can join a world's rows by owner. Made now when
     * the world has none yet. Blocks up to {@code waitMs}, so never on a game thread; blank when the database stayed
     * out of reach. A secret, like the save's: never logged.
     */
    public synchronized String identity(long waitMs) {
        if (token.isEmpty()) {
            wanted = true;
            poke();
        }
        long end = System.nanoTime() + waitMs * 1_000_000L;
        try {
            for (long left = waitMs; token.isEmpty() && !closed && left > 0; left = (end - System.nanoTime()) / 1_000_000L) {
                wait(left);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return token;
    }

    @Override
    public void close() {
        synchronized (this) {
            closed = true;
            looks.forEach(x -> x.answer().complete(List.of()));
            looks.clear();
            notifyAll();
        }
        worker.interrupt();
    }

    private static String act(Record deed) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("@type", deed.getClass().getSimpleName());
        ((Map<?, ?>) Tree.encode(deed)).forEach((k, v) -> m.put((String) k, v));
        return Json.write(m);
    }

    private synchronized void report(Pending p) {
        if (taken < 0) return;
        outbox.add(p);
        poke();
    }

    private synchronized Arrived take() {
        Arrived a = arrived.poll();
        switch (a) {
            case null -> { }
            case Arrived.Open o -> {
                records = o.opened().state();
                taken = o.turn();
            }
            case Arrived.Turned t -> {
                records = Apply.fold(records, t.events());
                taken = t.turn();
                int through = outbox.indexOf(outbox.stream()
                        .filter(p -> p instanceof Pending.Turn x && x.turn() == t.turn()).findFirst().orElseThrow());
                outbox.subList(0, through + 1).clear();
                sent -= through + 1;
            }
        }
        return a;
    }

    private void work() {
        long wait = retryMs;
        while (true) {
            try {
                long idle = step();
                wait = retryMs;
                if (!sleep(idle)) break;
            } catch (Refused | RuntimeException e) {
                log.accept("The simulation stands still: " + e.getMessage());
                say(State.REFUSED, e.getMessage());
                stay();
                break;
            } catch (IOException e) {
                if (status().state() != State.UNREACHABLE) log.accept("The simulation is out of reach: " + e.getMessage());
                say(State.UNREACHABLE, String.valueOf(e.getMessage()));
                if (!sleep(wait)) break;
                wait = Math.min(wait * 2, MAX_WAIT_MS);
            }
        }
        if (wire != null) wire.close();
    }

    private synchronized void stay() {
        try {
            while (!closed) wait();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Wakes the worker, or keeps its next sleep from starting. */
    private synchronized void poke() {
        poked = true;
        notifyAll();
    }

    /** Sleeps; a new ask cuts an idle sleep short, and one made while the worker was busy skips it. False once closed. */
    private synchronized boolean sleep(long ms) {
        boolean more = poked || opened && status.state() == State.LIVE && (sent < outbox.size() || !looks.isEmpty());
        poked = false;
        try {
            if (!closed && ms > 0 && !more) wait(ms == Long.MAX_VALUE ? 0 : ms);
        } catch (InterruptedException e) {
            return false;
        }
        return !closed;
    }

    /** One thing to do, and how long to rest after it. */
    private long step() throws IOException, Refused {
        if (wire == null) {
            String t;
            synchronized (this) {
                if (token.isEmpty() && spec == null && !wanted) return Long.MAX_VALUE;
                t = token;
            }
            wire = wires.open(t);
            synchronized (this) {
                token = wire.token();
                notifyAll();   // whoever waits on identity()
            }
        }
        if (!spoken) {
            Optional<String> refused = SimContract.speak(wire);
            if (refused.isPresent()) throw new Refused("the database does not serve this game: " + refused.get());
            spoken = true;
        }
        if (!opened) return open();
        Look look;
        Pending next;
        synchronized (this) {
            if (status.state() != State.LIVE) status = new Status(State.LIVE, taken, taken, "");
            look = looks.poll();
            next = sent < outbox.size() ? outbox.get(sent) : null;
        }
        if (look != null) {
            see(look);
            return 0;
        }
        if (next == null) return Long.MAX_VALUE;
        switch (next) {
            case Pending.Deed d -> {
                SimWire.Answer a = wire.call("do_deed", List.of(world, d.id(), d.act()));
                synchronized (this) {
                    if (a.done()) {
                        sent++;
                    } else {
                        outbox.remove(sent);
                        log.accept("The simulation will not have the deed " + d.id() + ": " + a.refusal());
                    }
                }
            }
            case Pending.Turn t -> {
                done(wire.call("turn", List.of(world, t.turn(), t.report())));
                Past p = seasons().stream().filter(x -> x.turn() == t.turn()).findFirst()
                        .orElseThrow(() -> new IOException("no season " + t.turn()));
                synchronized (this) {
                    arrived.add(new Arrived.Turned(p.turn(), p.events()));
                    sent++;
                }
            }
        }
        return 0;
    }

    /** Finds the world, or asks for it, and once its history is made puts it where the save is. */
    private long open() throws IOException, Refused {
        Spec asked;
        int at;
        synchronized (this) {
            asked = spec;
            at = taken;
        }
        Optional<Map<String, Object>> row = wire.rows("my_worlds").stream().filter(r -> NAME.equals(r.get("name"))).findFirst();
        if (row.isEmpty()) {
            if (at >= 0) throw new Refused("the ledger has no such world");
            if (asked == null) return Long.MAX_VALUE;
            admit();
            done(wire.call("create_world", List.of(NAME, json(asked))));
            return 0;
        }
        world = number(row.get(), "id");
        int turn = (int) number(row.get(), "turn");
        int until = (int) number(row.get(), "until");
        if (turn < until) {
            unmoved = turn == progress ? unmoved + 1 : 0;
            if (turn != progress) kicks = 0;
            progress = turn;
            if (unmoved >= STALLED && asked != null) {
                unmoved = 0;
                if (++kicks > KICKS) {
                    throw new Refused("the history stands still at season " + turn + " of " + until
                            + "; the module fails there every time (read the database's logs)");
                }
                admit();
                done(wire.call("create_world", List.of(NAME, json(asked))));
            }
            synchronized (this) {
                status = new Status(State.MAKING, turn, until, "");
            }
            return Math.min(PROGRESS_MS, retryMs);
        }
        int back = at < 0 ? until : at;
        done(wire.call("open", List.of(world, back)));
        Map<String, Object> ledger = wire.rows("my_ledgers").stream().findFirst()
                .orElseThrow(() -> new IOException("no ledger"));
        Opened o = new Opened(RealmCodec.decode(tree(ledger, "state")), RealmCodec.decodeWorld(tree(ledger, "view")));
        synchronized (this) {
            sent = 0;
            arrived.add(new Arrived.Open(back, o));
        }
        opened = true;
        return 0;
    }

    private void see(Look l) throws IOException {
        try {
            SimWire.Answer a = wire.call("look", List.of(world, l.from(), l.to()));
            l.answer().complete(a.done() ? seasons() : List.of());
        } catch (IOException e) {
            l.answer().complete(List.of());
            throw e;
        }
    }

    private List<Past> seasons() throws IOException {
        List<Past> out = new ArrayList<>();
        for (Map<String, Object> r : wire.rows("my_seasons")) {
            List<RealmEvent> events = new ArrayList<>();
            for (Object e : (List<?>) Json.parse((String) r.get("events"))) {
                events.add((RealmEvent) Tree.decode(e, RealmEvent.class));
            }
            out.add(new Past((int) number(r, "turn"), List.copyOf(events)));
        }
        out.sort(Comparator.comparingInt(Past::turn));
        return out;
    }

    /**
     * Shows the server's key before making a world (#1773): the database lets in only identities that know it. The key
     * comes from the server (its environment or its key file), never from config or the pack; with none, nothing is sent.
     */
    private void admit() throws IOException, Refused {
        String k = key.get();
        if (k != null && !k.isBlank()) done(wire.call("admit", List.of(k.strip())));
    }

    private static void done(SimWire.Answer a) throws Refused {
        if (!a.done()) throw new Refused(a.refusal());
    }

    private synchronized void say(State s, String why) {
        status = new Status(s, status.turn(), status.until(), why);
        looks.forEach(x -> x.answer().complete(List.of()));
        looks.clear();
    }

    private static long number(Map<String, Object> row, String column) {
        return ((Number) row.get(column)).longValue();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> tree(Map<String, Object> row, String column) {
        return (Map<String, Object>) Json.parse((String) row.get(column));
    }

    /** The spec as the module reads it; a quota's homeland in order, since the record's own set has none. */
    private static String json(Spec s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("config", RealmCodec.encode(s.config()));
        m.put("lands", Tree.encode(s.lands()));
        List<Object> quotas = new ArrayList<>();
        s.quotas().forEach(q -> {
            Map<String, Object> o = new LinkedHashMap<>();
            o.put("people", Tree.encode(q.people()));
            o.put("houses", q.houses());
            o.put("homeland", Tree.encode(q.homeland().stream().sorted().toList()));
            quotas.add(o);
        });
        m.put("quotas", quotas);
        m.put("gap", s.gap());
        m.put("turns", s.turns());
        m.put("starfall", Tree.encode(s.starfall()));
        return Json.write(m);
    }
}
