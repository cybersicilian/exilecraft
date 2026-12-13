package com.cybersicilian.exile.rules.skald;

import java.util.List;

/**
 * The meaning of Skald's conditions, flows and overlays in Java (docs/quest-script.md, #1722 P3): the functions of
 * {@code tools/skald/curve/ir.curve} ({@code eval}, {@code ends}, {@code patch_ask}), written the same way so the
 * vector corpus ({@code skald_vectors.json}, which the Curve module wrote) can hold them to it.
 */
public final class SkaldEval {
    private SkaldEval() {
    }

    /** A three-valued answer: absent information is {@code DUNNO}, and only {@code YES} opens a gate. */
    public enum Tri {
        YES, NO, DUNNO;

        public Tri not() {
            return this == YES ? NO : this == NO ? YES : DUNNO;
        }

        public Tri and(Tri y) {
            if (this == YES) return y;
            if (this == NO || y == NO) return NO;
            return DUNNO;
        }

        public Tri or(Tri y) {
            if (this == NO) return y;
            if (this == YES || y == YES) return YES;
            return DUNNO;
        }

        public static Tri of(boolean yes) {
            return yes ? YES : NO;
        }

        /** The compiler's spelling: {@code yes}, {@code no}, {@code unknown}. */
        public String word() {
            return this == YES ? "yes" : this == NO ? "no" : "unknown";
        }

        /** Curve's spelling: {@code Yes}, {@code No}, {@code Dunno}. */
        public static Tri curve(String tag) {
            return switch (tag) {
                case "Yes" -> YES;
                case "No" -> NO;
                case "Dunno" -> DUNNO;
                default -> throw new IllegalArgumentException("no Tri: " + tag);
            };
        }
    }

    /** What is known: the answer to a fact by its row in the package's fact table. */
    @FunctionalInterface
    public interface Facts {
        Tri ask(int id);
    }

    /** A condition the compiler turned into Java (the generated classes hold one for each row). */
    @FunctionalInterface
    public interface Compiled {
        Tri eval(Facts f);
    }

    public static Tri eval(SkaldIr.Cond c, Facts f) {
        return switch (c) {
            case SkaldIr.Cond.Fact x -> f.ask(x.id());
            case SkaldIr.Cond.Not x -> eval(x.c(), f).not();
            case SkaldIr.Cond.All x -> eval(x.a(), f).and(eval(x.b(), f));
            case SkaldIr.Cond.Any x -> eval(x.a(), f).or(eval(x.b(), f));
        };
    }

    /** The endings a flow can reach; a quest that offers a choice needs two. */
    public static int ends(SkaldIr.Flow f) {
        return switch (f) {
            case SkaldIr.Flow.Ending x -> 1;
            case SkaldIr.Flow.Lapse x -> 0;
            case SkaldIr.Flow.Beat x -> ends(x.next());
            case SkaldIr.Flow.Choice x -> ends(x.left()) + ends(x.right());
        };
    }

    /** One replacement of an overlay: key {@code k} reads {@code v}. */
    public record Set(int k, long v) {
    }

    /** Overlay lookup: the first replacement for the key wins; with none, the base value stands. */
    public static long patchAsk(List<Set> over, long base, int k) {
        for (Set s : over) if (s.k() == k) return s.v();
        return base;
    }

    /** The beats in order, then a choice over the endings (a chain of two-way choices), as the compiler lowers it. */
    public static SkaldIr.Flow flowOf(List<Integer> beats, List<Integer> endings) {
        SkaldIr.Flow choice = new SkaldIr.Flow.Lapse();
        for (int i = endings.size() - 1; i >= 0; i--) {
            SkaldIr.Flow road = new SkaldIr.Flow.Ending(endings.get(i));
            choice = i == endings.size() - 1 ? road : new SkaldIr.Flow.Choice(road, choice);
        }
        SkaldIr.Flow flow = choice;
        for (int i = beats.size() - 1; i >= 0; i--) flow = new SkaldIr.Flow.Beat(beats.get(i), flow);
        return flow;
    }
}
