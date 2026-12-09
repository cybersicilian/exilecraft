package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile.rules.hints.HintBook;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Places a block can stand in, for hints scoped to one kind of spot rather than every block of an id (#2780): a hint
 * matching {@code place:<name>} fires on {@code look} or {@code place} only where a registered {@link Source} names the
 * block's position, and its card stands by the place's own anchor (a hub lift's pulley, wherever on the lift you
 * looked). The mod that builds the place answers the question from its own setup ({@link #register}), so Core never
 * compiles against it, as {@code formed:<definition>} does for formed machines. Sources run every half second while a
 * look hint is unseen, so each must be cheap: a few saved spots compared, no world scan.
 */
public final class HintPlaces {
    /** A named place at a block: its name ({@code <modid>:<kind>}, matched by {@code place:<name>}) and the block its card stands by. */
    public record Place(String name, BlockPos anchor) {
    }

    /** One builder's places containing {@code pos}; empty when it has none there. */
    @FunctionalInterface
    public interface Source {
        Optional<Place> at(ServerLevel level, BlockPos pos, BlockState state);
    }

    static final String PREFIX = "place:";
    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();

    private HintPlaces() {
    }

    /** Adds a builder's source, once, from its mod's setup. */
    public static void register(Source source) {
        SOURCES.add(source);
    }

    /** Every place containing {@code pos} in {@code level}. */
    static List<Place> at(ServerLevel level, BlockPos pos, BlockState state) {
        if (SOURCES.isEmpty()) return List.of();
        List<Place> out = new ArrayList<>();
        for (Source s : SOURCES) s.at(level, pos, state).ifPresent(out::add);
        return out;
    }

    /** Answers the hint patterns {@code place:<glob>} for one place, and nothing else. */
    static Predicate<String> matcher(Place place) {
        return m -> m.startsWith(PREFIX) && HintBook.glob(m.substring(PREFIX.length()), place.name());
    }
}
