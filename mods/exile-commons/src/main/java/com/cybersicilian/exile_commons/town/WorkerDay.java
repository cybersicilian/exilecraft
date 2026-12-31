package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.names.TownVoice;
import java.util.UUID;

/** A small per-person budget. Time comes from the settlement, never the client's or the server's wall clock. */
public final class WorkerDay {
    public enum Break { NONE, BITE, COMPANY, REST }
    public record State(long day, int effort, boolean rested, boolean visited, UUID friend, String lesson) {}

    private long day = Long.MIN_VALUE;
    private int effort;
    private boolean rested, visited;
    private UUID friend;
    private String lesson = "";

    public State save() { return new State(day, effort, rested, visited, friend, lesson); }

    public void load(State state) {
        day = state.day();
        effort = Math.clamp(state.effort(), 0, 100);
        rested = state.rested();
        visited = state.visited();
        friend = state.friend();
        lesson = visited && friend != null && state.lesson().length() <= 64 ? state.lesson() : "";
    }

    private void begin(long today) {
        if (day == today) return;
        day = today;
        effort = 0;
        visited = rested = false;
        lesson = "";
    }

    public UUID friend() { return friend; }
    public String lesson(long today) { return day == today ? lesson : ""; }

    /** Hands-on practice alone benefits. A short tip helps one completed job, at most four base XP.
     * It cannot increase a direct grant, be replayed on reload or alter the teacher's own XP. */
    public static void practice(Townsperson p, long today, String skill, long xp) {
        if (xp <= 0 || skill == null || skill.isBlank()) return;
        var routine = p.routine;
        routine.exert(today, xp);
        p.practice(skill, xp);
        if (skill.equals(routine.lesson)) {
            routine.lesson = "";
            p.addXp(skill, Math.min(4L, xp));
        }
    }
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
        return finish(p, today, reason, other, WorkerContacts.Tie.NEIGHBOUR, "");
    }

    public static boolean finish(Townsperson p, long today, Break reason, Townsperson other,
                                 WorkerContacts.Tie relation, String skill) {
        if (reason == Break.NONE || reason != choice(p, today) || reason == Break.COMPANY && relation == WorkerContacts.Tie.RIVAL)
            return false;
        if (reason == Break.COMPANY && (other == null || p.id.equals(other.id) || other.routine.visited(today))) return false;
        var self = p.routine;
        self.begin(today);
        self.rested = true;
        self.effort = 0;
        if (reason == Break.BITE) p.needs.food = Math.min(100, p.needs.food + 20);
        if (reason == Break.COMPANY) {
            self.visit(today, p.needs, other.id);
            other.routine.visit(today, other.needs, p.id);
            if (p.profession != null && p.profession.equals(other.profession) && !skill.isBlank() && skill.length() <= 64) {
                if (relation == WorkerContacts.Tie.APPRENTICE && p.level(skill) < other.level(skill)) self.lesson = skill;
                if (relation == WorkerContacts.Tie.MENTOR && p.level(skill) > other.level(skill)) other.routine.lesson = skill;
            }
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
