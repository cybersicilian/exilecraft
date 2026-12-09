package com.cybersicilian.exile_legends.heat;

/**
 * Heat that reads the material table (Living world idea 12), as a pure rule: what a block does when fire or lava
 * touches it. Conservative on purpose: metals only run next to lava, and a melted block drops as items rather than
 * vanishing; ice and snow thaw only in a warm room (closed, its climate above freezing: #436), since outdoors the weather
 * already decides.
 */
public final class HeatRules {
    private HeatRules() {}

    /** A loose flame, a lava flow, or a hearth: a campfire or a furnace as it lights, hot on its side walls only. */
    public enum Source { FIRE, LAVA, HEARTH }

    public enum Reaction {
        NONE,
        /** Catches fire: a flame goes on an open face beside it. */
        IGNITE,
        /** Runs: the block breaks and drops as items. */
        MELT,
        /** Ice to water, snow to nothing. */
        THAW
    }

    /** {@code warmRoom}: the block is inside a closed room whose climate is above freezing. */
    public static Reaction react(HeatTable.Material m, Source source, HeatTable table, boolean warmRoom) {
        if (m == null || m.never()) return Reaction.NONE;
        double c = switch (source) {
            case LAVA -> table.lavaC;
            case FIRE -> table.fireC;
            case HEARTH -> table.hearthC;
        };
        if (m.thaws()) return warmRoom ? Reaction.THAW : Reaction.NONE;
        if (m.ignitesAt(c)) return Reaction.IGNITE;
        if (source == Source.LAVA && m.meltsAt(c)) return Reaction.MELT;
        return Reaction.NONE;
    }
}
