package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * What a room does, for the room card ({@link RoomCard}): each mod that gives rooms a use registers a {@link Source}
 * that reads the scanned room and adds its lines (Core: climate and food keeping, grow and clean rooms, workshops,
 * beds, your home's quality and looks, see {@link CoreRoomFacts}). A source adds nothing when the room has none of its
 * use. Sources run on the server thread, once per room a player walks into, so they read the summary and never scan.
 */
public final class RoomFacts {
    /**
     * The room a player stands in.
     *
     * @param type the room typer's id, rules only
     */
    public record Here(ServerPlayer player, ServerLevel level, BlockPos feet, RoomScan.Room room, RoomSummary summary, String type) {}

    @FunctionalInterface
    public interface Source {
        void add(Here here, List<RoomCard.Fact> out);
    }

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();

    private RoomFacts() {}

    /** Call during setup; the card lists facts in registration order. */
    public static void register(Source s) { SOURCES.add(s); }

    static List<RoomCard.Fact> of(Here here) {
        List<RoomCard.Fact> out = new ArrayList<>();
        for (Source s : SOURCES) {
            try {
                s.add(here, out);
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.warn("Room fact source failed; skipping it", ex);
            }
        }
        return out;
    }
}
