package com.cybersicilian.exile.rules.story;

import java.util.List;
import java.util.Optional;

/**
 * What became of an open questline once the world moved on (docs/exile-ai.md § When the cast dies): it {@code STANDS}
 * as planned, is {@code RECAST} (parts passed to successors, roads that needed the dead dropped) or is {@code CLOSED}
 * for a typed reason the Journal tells as its epilogue. A recast questline has passed {@link Checks} again; a closed
 * one carries the questline as it was.
 *
 * @param recast  each part that passed from the dead to a successor
 * @param dropped the text keys of the endings and undertakings that needed someone now dead
 */
public record Adapted(Questline questline, Fate fate, List<Recast> recast, List<String> dropped,
                      Optional<Closure> closure) {
    public enum Fate { STANDS, RECAST, CLOSED }

    /** Why a questline closed. Each is an epilogue text key: {@code story.closed.<name>}. */
    public enum Closure {
        /** The patron died with no one to carry the ask, or the patron's house died out. */
        PATRON_LINE_ENDED,
        /** The figure an arc is about died; the arc ends with them. */
        FIGURE_DIED,
        /** A successor already plays another part (the claimant inherited, the rival became the patron's heir), or
         * the plot an investigation chased came to light or died with its plotter. */
        SETTLED,
        /** The war a war line is about has ended. */
        WAR_ENDED,
        /** The heirloom to be recovered is back with the patron's house. */
        HEIRLOOM_HOME,
        /** The beast a bounty is about is dead, slain by another hand (#1680). */
        BEAST_SLAIN,
        /** After adapting, the questline no longer passes the checks (fewer than two roads by different verbs). */
        TOO_FEW_ROADS;

        public String key() {
            return "story.closed." + name().toLowerCase();
        }
    }

    /** A part passed on: {@code role} was {@code from}'s and is now {@code to}'s. */
    public record Recast(Role role, Ref from, Ref to) {
    }

    public Adapted {
        recast = List.copyOf(recast);
        dropped = List.copyOf(dropped);
    }

    static Adapted stands(Questline q) {
        return new Adapted(q, Fate.STANDS, List.of(), List.of(), Optional.empty());
    }

    static Adapted closed(Questline q, Closure why, List<Recast> recast, List<String> dropped) {
        return new Adapted(q, Fate.CLOSED, recast, dropped, Optional.of(why));
    }
}
