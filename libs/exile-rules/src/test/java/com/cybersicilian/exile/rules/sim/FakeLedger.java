package com.cybersicilian.exile.rules.sim;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.codec.RealmCodec;
import com.cybersicilian.exile.rules.realm.event.Apply;
import com.cybersicilian.exile.rules.realm.model.RealmState;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** The module's manners without its rules: a season is only the next turn and the deeds it read. */
final class FakeLedger implements SimWire {
    /** LOST: the call never arrived. DEAF: it ran, and its answer was lost. */
    enum Fault { NONE, LOST, DEAF }

    /** What goes wrong from now on, by reducer. */
    final Map<String, Fault> faults = new HashMap<>();
    final Map<Integer, List<String>> deedsOf = new TreeMap<>();
    final Map<String, Integer> deeds = new LinkedHashMap<>();
    /** The report each season was turned on, as sent. */
    final Map<Integer, String> reportOf = new TreeMap<>();
    private final TreeMap<Integer, RealmState> states = new TreeMap<>();
    int worlds;
    int turn;
    int until;
    int oldest;
    /** The season a history stops at, as a module that panics there would leave it; -1 for none. */
    int stuckAt = -1;
    /** What {@code speak} answers: served, refused, or missing (an older module without it). */
    Answer speak = Answer.DONE;
    /** The contracts the game said it speaks, in order. */
    final List<Integer> spoken = new ArrayList<>();
    private int shownFrom = -1;
    private int shownTo = -1;
    /** The world turns on its economy's clock (#2322), on this report; a reopened save reads this turn's ledger. */
    boolean clocked;
    String clockReport;
    private int openedAt = -1;

    /** The economy's clock turns the world a season, as the module's {@code realm_season} does. */
    synchronized void season() {
        states.put(turn + 1, Apply.fold(states.get(turn), List.of()));
        turn++;
    }

    @Override
    public synchronized Answer call(String reducer, List<Object> args) throws IOException {
        Fault f = faults.getOrDefault(reducer, Fault.NONE);
        if (f == Fault.LOST) throw new IOException("lost");
        Answer a = run(reducer, args);
        if (f == Fault.DEAF) throw new IOException("deaf");
        return a;
    }

    private Answer run(String reducer, List<Object> args) {
        switch (reducer) {
            case "speak" -> {
                spoken.add((Integer) args.get(0));
                return speak;
            }
            case "create_world" -> {
                if (worlds > 0) return Answer.DONE;
                worlds++;
                until = 4;
                RealmState s = RealmFixture.setup(1, 12).genesis();
                for (states.put(0, s); turn < until && turn != stuckAt; ) states.put(++turn, s = Apply.fold(s, List.of()));
            }
            case "open" -> {
                int to = (int) args.get(1);
                if (to > turn) return new Answer("not that turn");
                if (clocked) {
                    openedAt = Math.max(to, oldest);
                    shownFrom = 1;
                    shownTo = 0;
                    return Answer.DONE;
                }
                if (to < oldest) return new Answer("not that turn");
                openedAt = -1;
                turn = to;
                states.tailMap(to, false).clear();
                deeds.values().removeIf(t -> t >= to);
                deedsOf.keySet().removeIf(t -> t > to);
            }
            case "do_deed" -> {
                if (args.get(1).equals("bad")) return new Answer("not a deed");
                deeds.putIfAbsent((String) args.get(1), turn);
            }
            case "realm_clock" -> {
                clockReport = (String) args.get(2);
                clocked = !clockReport.isEmpty();
            }
            case "look" -> {
                shownFrom = (int) args.get(1);
                shownTo = (int) args.get(2);
            }
            case "turn" -> {
                int to = (int) args.get(1);
                if (clocked && to < turn) {
                    shownFrom = shownTo = to;
                    return Answer.DONE;
                }
                if (to != turn && to != turn + 1) return new Answer("not next");
                if (to == turn + 1) {
                    int at = turn;
                    List<String> read = new ArrayList<>();
                    deeds.forEach((id, t) -> {
                        if (t == at) read.add(id);
                    });
                    deedsOf.put(to, read);
                    reportOf.put(to, (String) args.get(2));
                    states.put(to, Apply.fold(states.get(turn), List.of()));
                    turn = to;
                }
                shownFrom = shownTo = to;
            }
            default -> throw new AssertionError(reducer);
        }
        return Answer.DONE;
    }

    @Override
    public synchronized List<Map<String, Object>> rows(String view) throws IOException {
        if (faults.getOrDefault(view, Fault.NONE) != Fault.NONE) throw new IOException("lost");
        if (worlds == 0) return List.of();
        if (view.equals("my_seasons")) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (int t = Math.max(1, shownFrom); t <= shownTo && t <= turn; t++) out.add(Map.of("turn", (double) t, "events", "[]"));
            return out;
        }
        int read = openedAt >= 0 ? openedAt : turn;
        return List.of(switch (view) {
            case "my_worlds" -> Map.of("id", 7.0, "name", "world", "turn", (double) turn, "until", (double) until,
                    "clocked", clocked);
            case "my_ledgers" -> Map.of("turn", (double) read, "state", Json.write(RealmCodec.encode(states.get(read))),
                    "view", Json.write(RealmCodec.encode(RealmFixture.setup(1, 12).world())));
            default -> throw new AssertionError(view);
        });
    }

    @Override
    public String token() {
        return "secret";
    }
}
