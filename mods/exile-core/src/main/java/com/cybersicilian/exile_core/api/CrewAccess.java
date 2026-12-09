package com.cybersicilian.exile_core.api;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Townsfolk at a station, for a machine panel's Crew band (#2583, docs/multiblock-look-and-panels.md § The machine
 * panel): who works the station now, who could, and the one-click assign and release. Exile Core has no townsfolk of
 * its own; Exile Command registers the {@link Source} (its post's WORK order and release, the same path the roster
 * takes) when it is loaded. Without one the band has no hands to show, and nothing breaks.
 *
 * <p>The station is a {@link com.cybersicilian.exile_core.work.Workable} cell (a formed kiln's hatch, a bloomery's
 * hearth): a hand put there works its verbs from its Work Crates, as at any station (docs/station-work.md).
 */
public final class CrewAccess {
    private CrewAccess() {}

    /**
     * One hand: who it is (the entity's UUID), their name, their level in the station's skill (else their trade's, else
     * 1), and {@code on}: true while they work this station, false for a free hand nearby that a click puts on it.
     */
    public record Hand(UUID id, Component name, int skill, boolean on) {}

    /** What a townsfolk mod answers. Server side, asked on the server thread while a panel is open; keep it cheap. */
    public interface Source {
        /** Who works {@code station} now, then the free hands {@code viewer} could put on it, nearest first. */
        List<Hand> hands(ServerPlayer viewer, BlockPos station);

        /** Puts {@code who} to work at {@code station} for {@code viewer}; true when they took it. */
        boolean assign(ServerPlayer viewer, BlockPos station, UUID who);

        /** Takes {@code who} off {@code station}; true when they were on it. */
        boolean release(ServerPlayer viewer, BlockPos station, UUID who);
    }

    /** No townsfolk mod: nobody to show, nobody to put on. */
    public static final Source NONE = new Source() {
        @Override public List<Hand> hands(ServerPlayer viewer, BlockPos station) { return List.of(); }

        @Override public boolean assign(ServerPlayer viewer, BlockPos station, UUID who) { return false; }

        @Override public boolean release(ServerPlayer viewer, BlockPos station, UUID who) { return false; }
    };

    private static volatile Source source = NONE;

    /** Sets the source; the last mod to register wins (there is one: Exile Command). */
    public static void register(Source s) {
        source = s;
    }

    public static Source get() {
        return source;
    }

    /** Whether any mod gives hands, so a panel can say "nobody to crew it" apart from "it needs no hands". */
    public static boolean any() {
        return source != NONE;
    }
}
