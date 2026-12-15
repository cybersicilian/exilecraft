package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.story.Ending;
import com.cybersicilian.exile.rules.story.Objective;
import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile.rules.story.Undertaking;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * How far one questline has been played (docs/exile-ai.md § What a questline is, #1660): who shares it, the step and
 * stage they are on, which of the stage's objectives are met, and, once a choice is open (a step's own, or the
 * questline's endings after its last step), the road picked and how far along it they are. Pure: no Minecraft types,
 * and every move returns a new run, so the save keeps plain records and a test can walk a questline start to finish.
 *
 * @param members the characters who share it (a party's members each take it, #262)
 * @param step    the undertaking being done; the questline's size once its endings are the choice
 * @param stage   the stage of that step; the step's size once its own choice is open
 * @param met     the objectives of the stage already met (their places in it)
 * @param road    the ending picked at the open choice, by key
 * @param roadAt  the next objective of that road
 * @param asked   the roads of the open choice have been put to the party (a letter with a line each)
 * @param day     the world day it was taken up
 * @param given   what has been handed out for it already: {@link #token} keys, so nothing is given twice
 */
public record StoryRun(String questline, Set<UUID> members, int step, int stage, Set<Integer> met,
                       Optional<String> road, int roadAt, boolean asked, long day, Set<String> given) {
    public StoryRun {
        members = Set.copyOf(new TreeSet<>(members));
        met = Set.copyOf(new TreeSet<>(met));
        given = Set.copyOf(new TreeSet<>(given));
    }

    /** A questline just taken up by {@code first}. */
    public static StoryRun begun(String questline, UUID first, long day) {
        return new StoryRun(questline, Set.of(first), 0, 0, Set.of(), Optional.empty(), 0, false, day, Set.of());
    }

    /** What a move left behind it, in order: steps done, an ending landed. */
    public sealed interface Landed {
        /** A step's stages are all done: its rewards are due (a service step's title). */
        record StepDone(Undertaking step) implements Landed {
        }

        /** An ending's last objective is met: its deeds and rewards are due. {@code last}: the questline is over. */
        record Ended(Ending ending, boolean last) implements Landed {
        }
    }

    /** A run after a move, and what the move landed. */
    public record Moved(StoryRun run, List<Landed> landed) {
        public Moved {
            landed = List.copyOf(landed);
        }

        /** Whether the questline is over. */
        public boolean over() {
            return landed.stream().anyMatch(l -> l instanceof Landed.Ended e && e.last());
        }
    }

    public boolean shares(UUID character) { return members.contains(character); }

    /** The same run shared with one more character. */
    public StoryRun with(UUID character) {
        if (members.contains(character)) return this;
        Set<UUID> all = new TreeSet<>(members);
        all.add(character);
        return new StoryRun(questline, all, step, stage, met, road, roadAt, asked, day, given);
    }

    /** The same run with {@code key} handed out. */
    public StoryRun gave(String key) {
        Set<String> all = new TreeSet<>(given);
        all.add(key);
        return new StoryRun(questline, members, step, stage, met, road, roadAt, asked, day, all);
    }

    /** The same run, its open choice put to the party. */
    public StoryRun put() {
        return new StoryRun(questline, members, step, stage, met, road, roadAt, true, day, given);
    }

    /** The step being done, or empty once the questline's own endings are the choice. */
    public Optional<Undertaking> step(Questline q) {
        return step < q.undertakings().size() ? Optional.of(q.undertakings().get(step)) : Optional.empty();
    }

    /** The endings open to pick from now: a step's own choice once its stages are done, the questline's after its
     * last step; empty while a stage is still being done. */
    public List<Ending> choice(Questline q) {
        Optional<Undertaking> u = step(q);
        if (u.isEmpty()) return q.endings();
        return stage >= u.get().stages().size() ? u.get().choice() : List.of();
    }

    /** The road picked at the open choice, if one is and it is still among the roads. */
    public Optional<Ending> picked(Questline q) {
        return road.flatMap(k -> choice(q).stream().filter(e -> e.key().equals(k)).findFirst());
    }

    /** One objective to be met now, with its place in what is being done. */
    public record Open(Objective objective, int at) {
    }

    /** What is to be done now: the stage's objectives not yet met, or the next objective of the road picked. */
    public List<Open> open(Questline q) {
        List<Open> out = new ArrayList<>();
        Optional<Undertaking> u = step(q);
        if (u.isPresent() && stage < u.get().stages().size()) {
            List<Objective> all = u.get().stages().get(stage).objectives();
            for (int i = 0; i < all.size(); i++) if (!met.contains(i)) out.add(new Open(all.get(i), i));
            return out;
        }
        picked(q).filter(e -> roadAt < e.objectives().size())
                .ifPresent(e -> out.add(new Open(e.objectives().get(roadAt), roadAt)));
        return out;
    }

    /** Picks a road at the open choice; the same run when no such road is open. Picking again starts that road anew. */
    public StoryRun pick(Questline q, String ending) {
        if (choice(q).stream().noneMatch(e -> e.key().equals(ending))) return this;
        if (road.filter(ending::equals).isPresent()) return this;
        return new StoryRun(questline, members, step, stage, met, Optional.of(ending), 0, asked, day, given);
    }

    /** The objective at {@code at} of what is being done is met: the run moves on as far as that carries it. */
    public Moved met(Questline q, int at) {
        List<Landed> landed = new ArrayList<>();
        Optional<Undertaking> u = step(q);
        if (u.isPresent() && stage < u.get().stages().size()) {
            List<Objective> all = u.get().stages().get(stage).objectives();
            if (at < 0 || at >= all.size() || met.contains(at)) return new Moved(this, landed);
            Set<Integer> now = new TreeSet<>(met);
            now.add(at);
            if (now.size() < all.size()) {
                return new Moved(new StoryRun(questline, members, step, stage, now, road, roadAt, asked, day, given), landed);
            }
            return new Moved(staged(q, u.get(), stage + 1, landed), landed);
        }
        Optional<Ending> e = picked(q);
        if (e.isEmpty() || at != roadAt || roadAt >= e.get().objectives().size()) return new Moved(this, landed);
        if (roadAt + 1 < e.get().objectives().size()) {
            return new Moved(new StoryRun(questline, members, step, stage, met, road, roadAt + 1, asked, day, given), landed);
        }
        boolean last = u.isEmpty();
        landed.add(new Landed.Ended(e.get(), last));
        if (last) return new Moved(this, landed);
        landed.add(new Landed.StepDone(u.get()));
        return new Moved(stepped(q, step + 1, landed), landed);
    }

    /** After a stage: the next stage, the step's own choice, or, with neither, the step after it. */
    private StoryRun staged(Questline q, Undertaking u, int next, List<Landed> landed) {
        if (next < u.stages().size() || !u.choice().isEmpty()) {
            return new StoryRun(questline, members, step, next, Set.of(), Optional.empty(), 0, false, day, given);
        }
        landed.add(new Landed.StepDone(u));
        return stepped(q, step + 1, landed);
    }

    /** At the start of step {@code next}; a step with no stages and no choice is done as it is reached. */
    private StoryRun stepped(Questline q, int next, List<Landed> landed) {
        int at = next;
        while (at < q.undertakings().size() && q.undertakings().get(at).stages().isEmpty()
                && q.undertakings().get(at).choice().isEmpty()) {
            landed.add(new Landed.StepDone(q.undertakings().get(at)));
            at++;
        }
        return new StoryRun(questline, members, at, 0, Set.of(), Optional.empty(), 0, false, day, given);
    }

    /**
     * The run on a questline recast (§ When the cast dies): it stays on the step it was on where that step is still
     * there (by key), else on the one in its place; a road that was dropped is unpicked, and the roads are put again.
     */
    public StoryRun fit(Questline was, Questline now) {
        int at = Math.min(step, now.undertakings().size());
        Optional<Undertaking> old = step(was);
        if (old.isPresent()) {
            for (int i = 0; i < now.undertakings().size(); i++) {
                if (now.undertakings().get(i).key().equals(old.get().key())) {
                    at = i;
                    break;
                }
            }
        } else {
            at = now.undertakings().size();
        }
        boolean same = at == step && old.equals(at < now.undertakings().size()
                ? Optional.of(now.undertakings().get(at)) : Optional.<Undertaking>empty());
        StoryRun moved = same ? this
                : new StoryRun(questline, members, at, old.isEmpty() ? 0 : Math.min(stage, stages(now, at)),
                        old.isEmpty() ? met : Set.of(), road, roadAt, asked, day, given);
        if (moved.road.isPresent() && moved.picked(now).isEmpty()) {
            return new StoryRun(questline, members, moved.step, moved.stage, moved.met, Optional.empty(), 0, false, day, given);
        }
        if (moved.road.isPresent() && !moved.picked(now).equals(picked(was))) {
            return new StoryRun(questline, members, moved.step, moved.stage, moved.met, moved.road, 0, moved.asked, day, given);
        }
        return moved;
    }

    private static int stages(Questline q, int step) {
        return step < q.undertakings().size() ? q.undertakings().get(step).stages().size() : 0;
    }

    /** The key under which a thing handed out for an objective is remembered: the step, the road and the objective. */
    public String token(String what) {
        return step + "/" + road.orElse("") + "/" + what;
    }
}
