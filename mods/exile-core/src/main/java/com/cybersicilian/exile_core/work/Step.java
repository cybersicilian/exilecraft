package com.cybersicilian.exile_core.work;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/**
 * What a station wants next ({@link Workable#next}). A worker reads it and acts: fetches an input, strokes, waits,
 * takes the output, or sees that the station can't work as built. The ghosts are what a {@code Cue.want} shows when
 * the worker has none of it.
 */
public sealed interface Step {
    /**
     * An input: {@code takes} is true of any stack the station would take now. When the worker has none, it tries
     * {@code orElse} (a kiln with some pieces in would rather have more, else its fuel).
     */
    record Load(String what, Predicate<ItemStack> takes, List<ItemStack> ghosts, Optional<Step> orElse) implements Step {
        public Load {
            ghosts = List.copyOf(ghosts);
        }

        public static Load of(String what, Predicate<ItemStack> takes, ItemStack... ghosts) {
            return new Load(what, takes, List.of(ghosts), Optional.empty());
        }

        public Load orElse(Step next) {
            return new Load(what, takes, ghosts, Optional.of(next));
        }
    }

    /**
     * A stroke of hand work with a tool {@code tool} accepts; one that accepts an empty stack is bare-handed.
     * {@code what} names the stroke when a station has more than one kind ({@code "bellows"} beside the paddle), so a
     * process card can light its own step for it ({@code stroke:<what>}, #2627); empty for the plain stroke.
     */
    record Stroke(String what, Predicate<ItemStack> tool, List<ItemStack> ghosts) implements Step {
        public Stroke {
            ghosts = List.copyOf(ghosts);
        }

        /** The plain, unnamed stroke. */
        public Stroke(Predicate<ItemStack> tool, List<ItemStack> ghosts) {
            this("", tool, ghosts);
        }

        public static Stroke bareHanded() {
            return new Stroke(ItemStack::isEmpty, List.of());
        }

        /** True when bare hands do it. */
        public boolean needsNoTool() {
            return tool.test(ItemStack.EMPTY);
        }
    }

    /** Working on its own (a firing); about {@code ticks} to go. */
    record Wait(int ticks) implements Step {}

    /** Output ready: {@code what} is the stack the next {@link Workable#take} hands over. */
    record Take(ItemStack what) implements Step {}

    /** It can't work as built (a gap in the kiln wall, rain on a pit); {@code marks} are the spots to point at. */
    record Blocked(List<BlockPos> marks) implements Step {
        public Blocked {
            marks = List.copyOf(marks);
        }
    }
}
