package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;
import com.cybersicilian.exile.rules.story.delve.Restless.Risen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;

/**
 * How a delve's restless dead ({@link Restless}, #2346) rise when the living come in: the trial chambers' fight, folded
 * into the delve (Ian, 2026-12-10: "get rid of trial chambers altogether and work it into our dungeon system"). Vanilla
 * trial chambers are switched off; what they did well lives here instead:
 *
 * <ul>
 *   <li><b>A wave per room.</b> A burial room's dead rise together the first time anyone steps into it, each named dead
 *       once, from their own grave.</li>
 *   <li><b>More for a bigger party.</b> Each player past the first brings {@link #nameless} nameless dead of the place
 *       (the unmarked dead every old burial ground holds), so the fight scales as a trial spawner's does; the named
 *       dead are never doubled, as each is one ledger person.</li>
 *   <li><b>Finite.</b> A room rises once; laid, it stays laid (rule 5, as {@code DryTrialSpawners} keeps trial spawners
 *       spent).</li>
 *   <li><b>A key for each who fought.</b> A laid room gives every player who stood in the delve during its rising one
 *       key, and the delve's strongbox ({@link #strongbox}) opens once for each player with one, as a vault does.</li>
 * </ul>
 *
 * <p>The body each dead rises in comes from how they died and how long the place has lain ({@link #body}), never a spawn
 * table. Pure and with no dice: one delve gives one rising.
 */
public final class Rising {
    private Rising() {
    }

    /** What a risen dead walks in: the game picks the creature for each. */
    public enum Body {
        /** Not long dead: the body as it was. */
        FLESH,
        /** Long dead: bones. */
        BONES,
        /** Plague dead in an old place: bones grown through with mould. */
        MOULDERED,
        /** Flood dead: drowned and sodden. */
        DROWNED
    }

    /** One room's rising: its named dead, in grave order (the nameless take their bodies from these, in turn). */
    public record Wave(int room, List<Risen> named) {
        public Wave {
            named = List.copyOf(named);
        }
    }

    /** Each room's rising, in room order; rooms whose dead lie still have none. */
    public static List<Wave> waves(List<Risen> risen) {
        Map<Integer, List<Risen>> by = new TreeMap<>();
        for (Risen r : risen) by.computeIfAbsent(r.room(), k -> new ArrayList<>()).add(r);
        List<Wave> out = new ArrayList<>();
        by.forEach((room, named) -> out.add(new Wave(room, named)));
        return List.copyOf(out);
    }

    /** The rising of one room, if its dead rise. */
    public static Optional<Wave> wave(List<Risen> risen, int room) {
        return waves(risen).stream().filter(w -> w.room() == room).findFirst();
    }

    /**
     * Nameless dead a party of {@code players} brings to a room of {@code named} risen: half as many again as the named
     * (at least one) for each player past the first, as a trial spawner adds mobs per player. None for a lone player.
     */
    public static int nameless(int named, int players) {
        if (named <= 0 || players <= 1) return 0;
        return (players - 1) * Math.max(1, (named + 1) / 2);
    }

    /** The body a dead rises in: by how they died, then by how long the place has lain. */
    public static Body body(Death death, Delve.Decay decay) {
        boolean old = decay.ordinal() >= Delve.Decay.OLD.ordinal();
        if (death == Death.FLOOD) return Body.DROWNED;
        if (death == Death.PLAGUE && old) return Body.MOULDERED;
        return old ? Body.BONES : Body.FLESH;
    }

    /**
     * The room the delve's strongbox stands in: its hoard, else the deepest room whose dead rise; none when nothing
     * rises (then no fight gives a key, and there is no strongbox).
     */
    public static OptionalInt strongbox(Delve d, List<Risen> risen) {
        if (risen.isEmpty()) return OptionalInt.empty();
        List<Room> hoards = d.rooms(Room.Kind.HOARD);
        if (!hoards.isEmpty()) return OptionalInt.of(hoards.get(0).id());
        Room deepest = null;
        for (Wave w : waves(risen)) {
            Room r = d.room(w.room()).orElse(null);
            if (r != null && (deepest == null || r.depth() > deepest.depth())) deepest = r;
        }
        return deepest == null ? OptionalInt.empty() : OptionalInt.of(deepest.id());
    }

    /**
     * The delve's lord, as a Skyrim tomb's overlord: the fiercest named dead of the deepest room whose dead rise (then
     * the most violent death, then the first in grave order). They rise with their room, bigger and stronger, and the
     * strongbox is behind them. None where nothing rises.
     */
    public static Optional<Risen> lord(Delve d, List<Risen> risen) {
        Risen best = null;
        int bestDepth = -1;
        for (Risen r : risen) {
            int depth = d.room(r.room()).map(Room::depth).orElse(0);
            if (best == null || depth > bestDepth
                    || depth == bestDepth && fiercer(r, best)) {
                best = r;
                bestDepth = depth;
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean fiercer(Risen a, Risen b) {
        if (a.wrath() != b.wrath()) return a.wrath().ordinal() > b.wrath().ordinal();
        return Restless.violence(a.death()) > Restless.violence(b.death());
    }

    /** The act the strongbox's share is graded at: one up from the band's first, within the band (a title-holder's). */
    public static int strongboxGrade(Delve d) {
        return Math.min(Goods.highest(d.band()), Goods.lowest(d.band()) + 1);
    }
}
