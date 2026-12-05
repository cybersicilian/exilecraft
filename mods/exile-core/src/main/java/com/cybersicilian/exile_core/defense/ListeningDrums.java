package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.defence.Listening;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The listening drums standing in each loaded world, so a dig is told to the drums that hear it without scanning blocks
 * (#1907). Drums sign in as their block entities load and out as they go. Legends tells it every block a sapper digs
 * ({@code RaiderRoles.onDig}); the Command Post's weak points layer can ask which spots a drum watches.
 */
public final class ListeningDrums {
    private static final Map<ServerLevel, Set<BlockPos>> DRUMS = new WeakHashMap<>();

    private ListeningDrums() {}

    static void add(ServerLevel level, BlockPos pos) { DRUMS.computeIfAbsent(level, l -> new HashSet<>()).add(pos.immutable()); }

    static void remove(ServerLevel level, BlockPos pos) {
        Set<BlockPos> in = DRUMS.get(level);
        if (in != null) in.remove(pos);
    }

    /** The drums in {@code level} that hear a dig at {@code at}. */
    public static List<BlockPos> hearing(ServerLevel level, BlockPos at) {
        Set<BlockPos> in = DRUMS.get(level);
        if (in == null) return List.of();
        return in.stream().filter(d -> Listening.hears(at.getX() - d.getX(), at.getY() - d.getY(), at.getZ() - d.getZ())).toList();
    }

    /** Whether any drum hears digging at {@code at}: a stretch whose footing is watched. */
    public static boolean watched(ServerLevel level, BlockPos at) { return !hearing(level, at).isEmpty(); }

    /** A block was dug at {@code at}: every drum that hears it shivers, sounds, points at it and gives its signal. */
    public static void hear(ServerLevel level, BlockPos at) {
        for (BlockPos d : hearing(level, at)) {
            if (level.getBlockEntity(d) instanceof ListeningDrumBlockEntity drum) drum.hear(at);
        }
    }
}
