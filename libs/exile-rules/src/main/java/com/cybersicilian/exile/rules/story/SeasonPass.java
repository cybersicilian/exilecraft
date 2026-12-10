package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The director's pass after each world turn (docs/exile-ai.md § Narrative events each season, #1662). It closes what
 * the world settled ({@link Director#adapt}), then opens questlines from the director's plan, strongest first (the
 * plan is ranked by the ledger's weight and Jev's score, {@link Choices}), within the storyteller's budget: at most
 * {@code perRealm} new questlines a realm a season and {@code perParty} for each party near it, so a realm no party is
 * near opens none, and after a season that opened a loud one (blood: vengeance, war, unrest, a succession, a beast)
 * the realm's next is quiet. The pace's tension still decides the day each one is offered ({@link Pacing}, #1718);
 * this decides only how many a season brings. Pure: the same snapshot gives the same pass.
 *
 * <p>Writing is the callers': the opened questlines' hooks are offered as rumours, letters and journal lines through
 * what exists (talk, the board, the Chronicle), and the closed ones' epilogues ({@link Adapted.Closure#key}) go to the
 * Journal.
 */
public final class SeasonPass {
    private SeasonPass() {
    }

    /** No realm: a questline whose patron stands in none (a landless people's bargain). */
    public static final int NO_REALM = -1;

    public record Config(int perRealm, int perParty) {
        public static Config defaults() {
            return new Config(2, 1);
        }
    }

    /** What one season leaves the next: the realms whose season was loud. */
    public record Memory(Set<Integer> loud) {
        public Memory {
            loud = Set.copyOf(new TreeSet<>(loud));
        }

        public static Memory none() {
            return new Memory(Set.of());
        }
    }

    /**
     * @param open   what is open after the pass: what stood or was recast, then what was opened
     * @param closed what the world settled, with why
     * @param opened what this season opened, in the order it was taken
     */
    public record Result(List<Questline> open, List<Adapted> closed, List<Questline> opened, Memory next) {
        public Result {
            open = List.copyOf(open);
            closed = List.copyOf(closed);
            opened = List.copyOf(opened);
        }
    }

    /**
     * @param now     the world after the turn
     * @param open    the questlines open before it
     * @param plan    the director's plan on {@code now}, strongest first
     * @param parties parties near each realm ({@link #realm(StoryWorld, LandId)}); a realm not named has none
     * @param last    what the season before left
     */
    public static Result run(StoryWorld now, List<Questline> open, Director.Plan plan, Map<Integer, Integer> parties,
                             Memory last, Config cfg) {
        List<Questline> still = new ArrayList<>();
        List<Adapted> closed = new ArrayList<>();
        for (Adapted a : Director.adapt(open, now)) {
            if (a.fate() == Adapted.Fate.CLOSED) closed.add(a);
            else still.add(a.questline());
        }
        Set<String> ids = new HashSet<>();
        still.forEach(q -> ids.add(q.id()));
        Map<Integer, Integer> taken = new HashMap<>();
        Set<Integer> loud = new TreeSet<>();
        List<Questline> opened = new ArrayList<>();
        for (Questline q : plan.questlines()) {
            if (ids.contains(q.id())) continue;
            int realm = realm(now, q);
            int cap = Math.min(cfg.perRealm(), cfg.perParty() * parties.getOrDefault(realm, 0));
            if (taken.getOrDefault(realm, 0) >= cap) continue;
            if (loud(q) && last.loud().contains(realm)) continue;
            ids.add(q.id());
            opened.add(q);
            taken.merge(realm, 1, Integer::sum);
            if (loud(q)) loud.add(realm);
        }
        List<Questline> all = new ArrayList<>(still);
        all.addAll(opened);
        return new Result(all, closed, opened, new Memory(loud));
    }

    /** Blood: what a loud season brings, after which the realm rests. An order line is as loud as its crisis. */
    public static boolean loud(Questline q) {
        return switch (q.wraps().orElse(q.archetype())) {
            case VENGEANCE, WAR_LINE, UNREST, SUCCESSION, BOUNTY -> true;
            default -> false;
        };
    }

    /** The realm a questline belongs to: the one its patron's land lies in. */
    public static int realm(StoryWorld w, Questline q) {
        return q.role(Role.PATRON).flatMap(w::landOf).map(l -> realm(w, l)).orElse(NO_REALM);
    }

    /** The realm a land lies in, by its independent title's id; {@link #NO_REALM} for wild land. */
    public static int realm(StoryWorld w, LandId land) {
        return w.ix.realmHouse(land).flatMap(w::realm).map(h -> h.id().v()).orElse(NO_REALM);
    }
}
