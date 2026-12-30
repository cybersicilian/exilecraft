package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.names.TownVoice;
import java.util.UUID;

/** A small per-person budget. Time comes from the settlement, never the client's or the server's wall clock. */
public final class WorkerDay {
    public enum Break { NONE, BITE, COMPANY, REST }
    public record State(long day, int effort, boolean rested, boolean visited, UUID friend) {}

    private long day = Long.MIN_VALUE;
    private int effort;
    private boolean rested, visited;
    private UUID friend;

    public State save() { return new State(day, effort, rested, visited, friend); }

    public void load(State state) {
        day = state.day();
        effort = Math.clamp(state.effort(), 0, 100);
        rested = state.rested();
        visited = state.visited();
        friend = state.friend();
    }

    private void begin(long today) {
        if (day == today) return;
        day = today;
        effort = 0;
        visited = rested = false;
    }

    public UUID friend() { return friend; }
    public boolean visited(long today) { return day == today && visited; }
    public boolean rested(long today) { return day == today && rested; }
    public int effort(long today) { return day == today ? effort : 0; }

    /** Use work done, before learning bonuses. Piercing a skill threshold by teaching adds no fatigue. */
    public void exert(long today, long work) {
        if (work <= 0) return;
        begin(today);
        effort = Math.min(100, effort + (int) Math.min(work, 8));
    }

    public static Break choice(Townsperson p, long today) {
        if (p.routine.rested(today)) return Break.NONE;
        return choose(p.needs, p.routine.effort(today), p.routine.visited(today),
                TownVoice.forPerson(p.id, p.profession).temperament());
    }

    static Break choose(Needs n, int effort, boolean talked, TownVoice.Temperament nature) {
        if (n.food < 30) return Break.BITE;
        int limit = switch (nature) {
            case BRISK, EARNEST -> 94;
            case CAUTIOUS -> 70;
            default -> 82;
        };
        if (effort >= limit || n.home < 26 && effort >= 40) return Break.REST;
        int lonely = switch (nature) {
            case WARM -> 46;
            case BLUNT, DRY -> 27;
            default -> 36;
        };
        return !talked && n.community < lonely ? Break.COMPANY : Break.NONE;
    }

    /** Commit only after arrival. The caller must have debited a real ration for BITE.
     * A visit changes both sides. Being a listener never costs a hungry neighbour their own break. */
    public static boolean finish(Townsperson p, long today, Break reason, Townsperson other) {
        if (reason == Break.NONE || reason != choice(p, today)) return false;
        if (reason == Break.COMPANY && (other == null || p.id.equals(other.id) || other.routine.visited(today))) return false;
        var self = p.routine;
        self.begin(today);
        self.rested = true;
        self.effort = 0;
        if (reason == Break.BITE) p.needs.food = Math.min(100, p.needs.food + 20);
        if (reason == Break.COMPANY) {
            self.visit(today, p.needs, other.id);
            other.routine.visit(today, other.needs, p.id);
        }
        return true;
    }

    private void visit(long today, Needs needs, UUID peer) {
        begin(today);
        visited = true;
        needs.community = Math.min(100, needs.community + (peer.equals(friend) ? 18 : 12));
        friend = peer;
    }
}
