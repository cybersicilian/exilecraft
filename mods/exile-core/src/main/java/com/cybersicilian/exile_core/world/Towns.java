package com.cybersicilian.exile_core.world;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The town whose ground holds a spot, in any dimension (#2760): its name and its hall. A map, a compass or a book that
 * names a settlement where no geography names it (the Undergarden's towns, under no region) asks here, and marks the
 * town at its hall by the name the town really took. Core holds the question; the mod that keeps the towns answers it
 * (Exile Commons' {@code SettlementData.townAt}, from {@code TownBuildings.init}), so the asker (Exile Wilderness's
 * discovery) never compiles against it. Like {@link com.cybersicilian.exile_core.world.structure.WayIn}.
 */
public final class Towns {
    /** A town as a reader needs it: its name and its hall (the town's centre). */
    public record Town(String name, BlockPos hall) {
    }

    /** One keeper's answer for a spot, empty where none of its towns holds it. */
    @FunctionalInterface
    public interface Answer {
        Optional<Town> at(ServerLevel level, BlockPos pos);
    }

    private static final List<Answer> ANSWERS = new CopyOnWriteArrayList<>();

    private Towns() {
    }

    /** Adds a keeper's answer, once, from its mod's setup. */
    public static void register(Answer answer) {
        ANSWERS.add(answer);
    }

    /** The first answer for this spot, or empty where no town holds it (or nothing keeps towns). */
    public static Optional<Town> at(ServerLevel level, BlockPos pos) {
        for (Answer a : ANSWERS) {
            Optional<Town> t = a.at(level, pos);
            if (t.isPresent()) return t;
        }
        return Optional.empty();
    }
}
