package com.cybersicilian.exile.rules.skald;

import com.cybersicilian.exile.rules.skald.SkaldEval.Tri;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Skald's interpreter in Java (docs/quest-script.md, #1722 P3): plays a quest or fires triggers from the IR. It is
 * the walk of {@code tools/skald/src/core/sim.ts}, line for line: beats in order, each goal asked in turn, then the
 * roads open in the world's tenor, until one road's goals are done or the quest lapses. The log lines are the same
 * text the TypeScript interpreter writes, and {@code SkaldVectorsTest} compares them.
 */
public final class SkaldRun {
    private SkaldRun() {
    }

    /** Where the IR's questions are answered: the game in play, a fixture in tests. */
    public interface World {
        /** How a fact answers. {@code cast <role>} never reaches here; the interpreter answers it from the cast. */
        Tri fact(SkaldIr.FactRow fact);

        /** Whether the world says anything of this role: bound to someone, or bound to no one. */
        boolean names(String role);

        /** Who plays the role, or null when it is not cast. */
        String who(String role);

        /** The tenor the questline is told in. */
        Optional<String> tenor();

        /** What a trigger's scope word stands for here ({@code town} is this town); the word itself when unsaid. */
        default String scope(String word) {
            return word;
        }
    }

    /** One thing a script does: an act (a verb on a role), or days passing. */
    public sealed interface Action {
        record Act(String verb, String target) implements Action {
        }

        record Wait(int days) implements Action {
        }
    }

    public enum State {BEAT, CHOICE, ENDED, LAPSED}

    /** How a play went: where it stands, the road taken once ended, and what happened, a line each. */
    public record Run(String quest, State state, int day, Optional<String> road, List<String> log) {
    }

    /** The days in each period a trigger's limit may count over ({@code laws.ts}'s {@code PERIODS}); ever is unbounded. */
    public static final Map<String, Integer> PERIODS = Map.of("day", 1, "week", 7, "season", 91, "year", 364,
            "ever", Integer.MAX_VALUE);

    static Tri ask(SkaldIr.FactRow fact, Optional<SkaldIr.Quest> quest, World w) {
        if (fact.words().size() == 2 && fact.words().get(0).equals("cast") && fact.cmp().isEmpty()) {
            return Tri.of(isCast(fact.words().get(1), quest, w));
        }
        return w.fact(fact);
    }

    private static boolean isCast(String role, Optional<SkaldIr.Quest> quest, World w) {
        if (w.names(role)) return w.who(role) != null;
        return quest.flatMap(q -> q.cast().stream().filter(r -> r.name().equals(role)).findFirst())
                .map(r -> !r.optional()).orElse(false);
    }

    /** A condition row's answer in a world; no row (no {@code when}) is yes. */
    public static Tri answer(SkaldIr.Package ir, Optional<Integer> when, Optional<SkaldIr.Quest> quest, World w) {
        if (when.isEmpty()) return Tri.YES;
        return SkaldEval.eval(ir.conds().get(when.get()).cond(), id -> ask(ir.facts().get(id), quest, w));
    }

    /** Who a word names: a role, a role's part ({@code patron.house}), or the word itself. */
    public static String who(String word, World w) {
        int dot = word.indexOf('.');
        String head = dot < 0 ? word : word.substring(0, dot);
        // A role is who the cast binds it to; outside a quest (a trigger's cue), a scope word is what the world says.
        String bound = w.names(head) ? w.who(head) : null;
        if (bound == null && !w.scope(head).equals(head)) bound = w.scope(head);
        return bound == null ? word : bound + (dot < 0 ? "" : word.substring(dot));
    }

    /** The roads offered: those for the world's tenor (a road for no tenor is for all) whose {@code when} is yes. */
    public static List<SkaldIr.EndingRow> openRoads(SkaldIr.Package ir, SkaldIr.Quest quest, World w) {
        List<SkaldIr.EndingRow> open = new ArrayList<>();
        for (int e : quest.endings()) {
            SkaldIr.EndingRow r = ir.endings().get(e);
            boolean fits = r.tenors().isEmpty() || w.tenor().filter(r.tenors()::contains).isPresent();
            if (fits && answer(ir, r.when(), Optional.of(quest), w) == Tri.YES) open.add(r);
        }
        return open;
    }

    /** Why each road is offered or not: said when a choice has none open (L5). */
    public static List<String> roadReasons(SkaldIr.Package ir, SkaldIr.Quest quest, World w) {
        List<String> out = new ArrayList<>();
        for (int e : quest.endings()) {
            SkaldIr.EndingRow r = ir.endings().get(e);
            if (!r.tenors().isEmpty() && w.tenor().filter(r.tenors()::contains).isEmpty()) {
                out.add("road " + r.name() + ": shut, it is for " + String.join(", ", r.tenors())
                        + " and this is told in " + w.tenor().orElse("no tenor"));
                continue;
            }
            Tri a = answer(ir, r.when(), Optional.of(quest), w);
            out.add(a == Tri.YES ? "road " + r.name() + ": open"
                    : "road " + r.name() + ": shut, its condition is " + a.word());
        }
        return out;
    }

    private static String tail(List<String> args, int from, World w) {
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < args.size(); i++) sb.append(' ').append(who(args.get(i), w));
        return sb.toString();
    }

    static String arg(List<String> args, int i) {
        return i < args.size() ? args.get(i) : "";
    }

    /** Where a cue's reader sits in its words: a letter names who writes it first ({@code ir.ts}'s {@code cueParts}). */
    public static int cueTo(List<String> args) {
        return "letter".equals(arg(args, 0)) ? 2 : 1;
    }

    /** A cue as a log line: {@code cue letter from <who> to <who> <key> <roles...>}. */
    static String cueLine(SkaldIr.Step s, World w) {
        int to = cueTo(s.args());
        String from = to == 2 ? " from " + who(arg(s.args(), 1), w) : "";
        return "cue " + arg(s.args(), 0) + from + " to " + who(arg(s.args(), to), w) + " " + arg(s.args(), to + 1)
                + tail(s.args(), to + 2, w);
    }

    /** One play of one quest: the state the walk keeps between acts. */
    private static final class Walk {
        final SkaldIr.Package ir;
        final SkaldIr.Quest quest;
        final World w;
        final List<String> log = new ArrayList<>();
        State state = State.BEAT;
        int day;
        int beat;
        Optional<String> road = Optional.empty();
        List<SkaldIr.Step> pending = List.of();
        final List<SkaldIr.EndingRow> roads = new ArrayList<>();
        final List<List<SkaldIr.Step>> left = new ArrayList<>();

        Walk(SkaldIr.Package ir, SkaldIr.Quest quest, World w) {
            this.ir = ir;
            this.quest = quest;
            this.w = w;
        }

        /** The step, when its condition is yes. */
        Optional<SkaldIr.Step> asked(int id) {
            SkaldIr.Step s = ir.steps().get(id);
            return answer(ir, s.when(), Optional.of(quest), w) == Tri.YES ? Optional.of(s) : Optional.empty();
        }

        List<SkaldIr.Step> goalsOf(List<Integer> ids) {
            List<SkaldIr.Step> out = new ArrayList<>();
            for (int id : ids) asked(id).filter(s -> s.kind().equals("goal")).ifPresent(out::add);
            return out;
        }

        /** Says the cues ({@code cues} true) or the deeds and rewards ({@code cues} false) among the steps. */
        void play(List<Integer> ids, boolean cues) {
            for (int id : ids) {
                Optional<SkaldIr.Step> step = asked(id);
                if (step.isEmpty()) continue;
                SkaldIr.Step s = step.get();
                boolean cue = s.kind().equals("cue");
                if (cue != cues || s.kind().equals("goal")) continue;
                if (cue) log.add(cueLine(s, w));
                else if (s.kind().equals("deed")) log.add("deed " + arg(s.args(), 0) + tail(s.args(), 1, w));
                else log.add("reward " + s.kind() + tail(s.args(), 0, w));
            }
        }

        /** Beats whose every goal is unasked are passed through; after the last comes the choice. */
        void enter() {
            for (; beat < quest.beats().size(); beat++) {
                SkaldIr.BeatRow b = ir.beats().get(quest.beats().get(beat));
                log.add("beat " + b.name());
                play(b.steps(), true);
                pending = goalsOf(b.steps());
                if (!pending.isEmpty()) return;
            }
            state = State.CHOICE;
            List<SkaldIr.EndingRow> open = openRoads(ir, quest, w);
            StringBuilder names = new StringBuilder("choice");
            for (SkaldIr.EndingRow r : open) names.append(' ').append(r.name());
            log.add(names.toString());
            if (open.isEmpty()) for (String reason : roadReasons(ir, quest, w)) log.add("  " + reason);
            for (SkaldIr.EndingRow r : open) play(r.steps(), true);
            for (SkaldIr.EndingRow r : open) {
                roads.add(r);
                left.add(goalsOf(r.steps()));
            }
        }

        static boolean fits(List<SkaldIr.Step> goals, Action.Act a) {
            if (goals.isEmpty()) return false;
            List<String> args = goals.get(0).args();
            return arg(args, 0).equals(a.verb()) && arg(args, 1).equals(a.target());
        }

        void act(Action.Act a) {
            if (state == State.BEAT) {
                if (!fits(pending, a)) {
                    log.add("idle " + a.verb() + " " + a.target());
                    return;
                }
                log.add("goal " + a.verb() + " " + who(a.target(), w));
                pending = pending.subList(1, pending.size());
                if (pending.isEmpty()) {
                    beat++;
                    enter();
                }
                return;
            }
            // In the choice: the act moves every open road whose next goal it is; the first road with none left is taken.
            boolean moved = false;
            for (int i = 0; i < roads.size(); i++) {
                if (!fits(left.get(i), a)) continue;
                moved = true;
                left.set(i, left.get(i).subList(1, left.get(i).size()));
            }
            if (!moved) {
                log.add("idle " + a.verb() + " " + a.target());
                return;
            }
            log.add("goal " + a.verb() + " " + who(a.target(), w));
            for (int i = 0; i < roads.size(); i++) {
                if (!left.get(i).isEmpty()) continue;
                SkaldIr.EndingRow r = roads.get(i);
                state = State.ENDED;
                road = Optional.of(r.name());
                log.add("end " + r.name());
                play(r.steps(), false);
                return;
            }
        }

        void pass(int days) {
            day += days;
            if (quest.lapseDays().isPresent() && day >= quest.lapseDays().get()) {
                state = State.LAPSED;
                log.add("lapse day " + day);
            }
        }
    }

    /** Plays a quest from its start through a script of acts and waits. Acts that fit no goal asked are logged and ignored. */
    public static Run simulate(SkaldIr.Package ir, String questName, World w, List<Action> script) {
        SkaldIr.Quest quest = ir.quests().stream().filter(q -> q.name().equals(questName)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no quest " + questName + " in " + ir.name()));
        Walk walk = new Walk(ir, quest, w);
        walk.log.add("start " + quest.name());
        walk.enter();
        for (Action a : script) {
            if (walk.state == State.ENDED || walk.state == State.LAPSED) break;
            switch (a) {
                case Action.Wait wait -> walk.pass(wait.days());
                case Action.Act act -> walk.act(act);
            }
        }
        return new Run(questName, walk.state, walk.day, walk.road, List.copyOf(walk.log));
    }

    /** What has fired, for limits (L9): per trigger and scope, the days it fired on. */
    public static final class Fired {
        private final Map<String, List<Integer>> days = new HashMap<>();

        public Map<String, List<Integer>> days() {
            return days;
        }
    }

    /**
     * Fires every trigger on an event whose condition is yes and whose limit allows it, on the given day; returns
     * the log lines and records the firing. {@code once} never fires again; {@code <n> per <period>} fires at most n
     * times in any window of that many days, counted per scope.
     */
    public static List<String> fire(SkaldIr.Package ir, List<String> event, World w, int day, Fired fired) {
        return fire(ir, event, w, day, fired, (trigger, cue) -> {
        });
    }

    /** Where a firing's cues go: the game plays each one (a rumour into a town, a line into a journal). */
    @FunctionalInterface
    public interface Cues {
        void play(SkaldIr.Trigger trigger, SkaldIr.Step cue);
    }

    /** {@link #fire(SkaldIr.Package, List, World, int, Fired)}, handing each cue that plays to {@code cues} as well. */
    public static List<String> fire(SkaldIr.Package ir, List<String> event, World w, int day, Fired fired, Cues cues) {
        List<String> log = new ArrayList<>();
        for (SkaldIr.Trigger t : ir.triggers()) {
            if (!t.on().equals(event)) continue;
            if (answer(ir, t.when(), Optional.empty(), w) != Tri.YES) continue;
            String scope = t.limit().flatMap(SkaldIr.Limit::scope).map(w::scope).orElse("");
            String key = t.path() + "|" + scope;
            List<Integer> before = fired.days.computeIfAbsent(key, k -> new ArrayList<>());
            if (!allowed(t, before, day)) {
                log.add("held " + t.name());
                continue;
            }
            before.add(day);
            log.add("fire " + t.name());
            for (int id : t.steps()) {
                SkaldIr.Step s = ir.steps().get(id);
                if (answer(ir, s.when(), Optional.empty(), w) != Tri.YES) continue;
                log.add(cueLine(s, w));
                cues.play(t, s);
            }
        }
        return log;
    }

    private static boolean allowed(SkaldIr.Trigger t, List<Integer> before, int day) {
        if (t.limit().isEmpty()) return true;
        SkaldIr.Limit l = t.limit().get();
        long span = l.per().map(p -> (long) PERIODS.getOrDefault(p, Integer.MAX_VALUE)).orElse((long) Integer.MAX_VALUE);
        long recent = before.stream().filter(d -> (long) day - d < span).count();
        return recent < l.count();
    }

    /**
     * A world read from plain maps, as the vector corpus and fixtures write one: {@code facts} answers a fact by its
     * words ({@code "yes"}, {@code "no"}, {@code "unknown"}, a boolean, or a number a comparison is made against);
     * {@code cast} binds roles (a null value: not cast).
     */
    public record MapWorld(Map<String, Object> facts, Map<String, String> cast, Optional<String> tenor,
                           Map<String, String> scopes) implements World {
        @Override
        public Tri fact(SkaldIr.FactRow fact) {
            Object v = facts.get(String.join(" ", fact.words()));
            if (v == null || "unknown".equals(v)) return Tri.DUNNO;
            if (fact.cmp().isEmpty()) {
                if (Boolean.TRUE.equals(v) || "yes".equals(v)) return Tri.YES;
                if (Boolean.FALSE.equals(v) || "no".equals(v)) return Tri.NO;
                return Tri.DUNNO;
            }
            if (!(v instanceof Number n) || fact.value().isEmpty()) return Tri.DUNNO;
            return Tri.of(compare(n.doubleValue(), fact.cmp().get(), Double.parseDouble(fact.value().get())));
        }

        @Override
        public boolean names(String role) {
            return cast.containsKey(role);
        }

        @Override
        public String who(String role) {
            return cast.get(role);
        }

        @Override
        public String scope(String word) {
            return scopes.getOrDefault(word, word);
        }
    }

    /** A number against a comparison's value, by the comparison's sign. */
    public static boolean compare(double v, String cmp, double to) {
        return switch (cmp) {
            case ">=" -> v >= to;
            case "<=" -> v <= to;
            case ">" -> v > to;
            case "<" -> v < to;
            case "=" -> v == to;
            case "!=" -> v != to;
            default -> throw new IllegalArgumentException("no comparison: " + cmp);
        };
    }
}
