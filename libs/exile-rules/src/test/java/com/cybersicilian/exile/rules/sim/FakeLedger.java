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
    private int shown = -1;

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
                if (to > turn || to < oldest) return new Answer("not that turn");
                turn = to;
                states.tailMap(to, false).clear();
                deeds.values().removeIf(t -> t >= to);
                deedsOf.keySet().removeIf(t -> t > to);
            }
            case "do_deed" -> {
                if (args.get(1).equals("bad")) return new Answer("not a deed");
                deeds.putIfAbsent((String) args.get(1), turn);
            }
            case "turn" -> {
                int to = (int) args.get(1);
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
                shown = to;
            }
            default -> throw new AssertionError(reducer);
        }
        return Answer.DONE;
    }

    @Override
    public synchronized List<Map<String, Object>> rows(String view) throws IOException {
        if (faults.getOrDefault(view, Fault.NONE) != Fault.NONE) throw new IOException("lost");
        if (worlds == 0) return List.of();
        return List.of(switch (view) {
            case "my_worlds" -> Map.of("id", 7.0, "name", "world", "turn", (double) turn, "until", (double) until);
            case "my_ledgers" -> Map.of("state", Json.write(RealmCodec.encode(states.get(turn))), "view",
                    Json.write(RealmCodec.encode(RealmFixture.setup(1, 12).world())));
            case "my_seasons" -> Map.of("turn", (double) shown, "events", "[]");
            default -> throw new AssertionError(view);
        });
    }

    @Override
    public String token() {
        return "secret";
    }
}
