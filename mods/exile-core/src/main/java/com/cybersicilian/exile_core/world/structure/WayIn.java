package com.cybersicilian.exile_core.world.structure;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Where a place built below the ground is entered from above, and how deep it lies (#2753): a cavern town's mouth, the
 * top of its stair, with its floor some blocks under it. A map, a compass or a book that marks a structure asks here
 * and marks the way in instead of a point over solid rock, with the depth beside it. Core holds the question; the mod
 * that builds the place answers it from the start's own pieces (Exile Command's cavern towns, {@code compat/CoreWayIn}),
 * so the asker (Exile Wilderness's discovery) never compiles against the builder. A structure with no answer is
 * entered where it stands, as before.
 */
public final class WayIn {
    /** The way in: the block over the ground where it opens, and how many blocks under it the place's floor lies. */
    public record Entry(BlockPos gate, int below) {
    }

    /** One builder's answer for a start, empty when the start is not one of its below-ground places. */
    @FunctionalInterface
    public interface Answer {
        Optional<Entry> of(StructureStart start);
    }

    private static final List<Answer> ANSWERS = new CopyOnWriteArrayList<>();

    private WayIn() {
    }

    /** Adds a builder's answer, once, from its mod's constructor. */
    public static void register(Answer answer) {
        ANSWERS.add(answer);
    }

    /** The first answer for this start, or empty when it is entered where it stands. */
    public static Optional<Entry> of(StructureStart start) {
        for (Answer a : ANSWERS) {
            Optional<Entry> e = a.of(start);
            if (e.isPresent()) return e;
        }
        return Optional.empty();
    }
}
