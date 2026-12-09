package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;

import java.util.ArrayList;
import java.util.List;

/**
 * Who holds a delve the history left no living beast in: its own dead (Ian's card, 2026-12-05, #2346;
 * docs/emergent-dungeons.md § Calls). The named dead in its graves rise, each keeping their name and how they died, so
 * the fight is the history's and never a spawn table.
 *
 * <p>How restless a grave is comes from two facts the delve already holds: how the dead died and how long the place
 * has lain. A violent death (war, murder, a beast) always rises; a death by plague, flood or Starfall rises too, less
 * fiercely; a death by age rises only once the place is old. The older the decay, the fiercer every one of them. The
 * dead of a house whose line still lives, laid in its own crypt by age, stay quiet: their kin still keep them. Pure and
 * with no dice: one delve gives one list.
 */
public final class Restless {
    /** The least {@link #unrest} a grave needs for its dead to rise. */
    public static final int RISES = 2;

    private Restless() {
    }

    /** How fierce a risen dead is. */
    public enum Wrath {
        /** Stirs and wanders; fights when disturbed. */
        UNEASY,
        /** Walks the rooms and fights whoever comes in. */
        RESTLESS,
        /** Hunts the living through the place. */
        VENGEFUL;

        static Wrath of(int unrest) {
            return unrest >= 6 ? VENGEFUL : unrest >= 4 ? RESTLESS : UNEASY;
        }
    }

    /**
     * A dead person of the delve risen: who, how they died, the room their grave lies in, how fierce, and the event of
     * their death (the grave's).
     */
    public record Risen(Ref.PersonRef dead, Death death, int room, Wrath wrath, long event) {
        /** The grave they rose from. */
        public Content.Grave grave() {
            return new Content.Grave(dead, death, event);
        }
    }

    /** The dead who rise in a delve, in room order then grave order; empty when a living beast holds it. */
    public static List<Risen> of(Delve d, StoryWorld w) {
        if (beastHeld(d)) return List.of();
        boolean keptCrypt = keptCrypt(d, w);
        List<Risen> out = new ArrayList<>();
        for (Room r : d.rooms()) {
            for (Content c : r.contents()) {
                if (!(c instanceof Content.Grave g)) continue;
                if (keptCrypt && g.death() == Death.AGE) continue;
                int u = unrest(g.death(), d.decay());
                if (u < RISES) continue;
                out.add(new Risen(g.dead(), g.death(), r.id(), Wrath.of(u), g.event()));
            }
        }
        return List.copyOf(out);
    }

    /** True when a living beast lairs in the delve: then it holds the place, and the dead lie still. */
    public static boolean beastHeld(Delve d) {
        return d.contents().stream().anyMatch(c -> c instanceof Content.Lair l && l.alive());
    }

    /** True for a crypt whose house's line still lives: its dead by age are kept, and stay quiet. */
    public static boolean keptCrypt(Delve d, StoryWorld w) {
        return d.shell() == Delve.Shell.CRYPT && w.site(d.site().id()).flatMap(s -> s.house())
                .filter(w::living).isPresent();
    }

    /**
     * How restless a grave is, 0 to 7: twice how violent the death (age 0; plague, flood, Starfall 1; war, murder,
     * beast 2) plus how long the place has lain (fresh 0 to ancient 3).
     */
    public static int unrest(Death death, Delve.Decay decay) {
        return 2 * violence(death) + decay.ordinal();
    }

    /** How violent a death was: age 0; plague, flood or Starfall 1; war, murder or a beast 2. */
    public static int violence(Death death) {
        return switch (death) {
            case AGE -> 0;
            case PLAGUE, FLOOD, STARFALL -> 1;
            case WAR, MURDER, BEAST -> 2;
        };
    }
}
