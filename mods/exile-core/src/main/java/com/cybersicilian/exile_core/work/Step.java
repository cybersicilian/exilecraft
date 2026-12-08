package com.cybersicilian.exile_core.work;

import java.util.ArrayList;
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
     * One thing a step takes from the station's supply (#2809): what takes it, a ghost of it, and how many one batch
     * uses. A hauler brings what the supply is short of ({@link StationWork#shortOf}), never more than that.
     */
    record Need(Predicate<ItemStack> takes, ItemStack ghost, int count) {
        public Need {
            ghost = ghost.copy();
        }
    }

    /** What this step needs in the supply: a load's inputs, a stroke's tool; nothing for the rest. */
    default List<Need> needs() {
        return this instanceof Stroke s && !s.needsNoTool() ? List.of(new Need(s.tool(), first(s.ghosts()), 1)) : List.of();
    }

    private static ItemStack first(List<ItemStack> ghosts) {
        return ghosts.isEmpty() ? ItemStack.EMPTY : ghosts.get(0);
    }

    /**
     * An input: {@code takes} is true of any stack the station would take now. When the worker has none, it tries
     * {@code orElse} (a kiln with some pieces in would rather have more, else its fuel). {@code batch} names the
     * separate inputs the station is still short of, when it knows them (a keg's brew, a grid's recipe), so a hauler
     * can stock them all at once (#2809); empty when {@code takes} is the whole story.
     */
    record Load(String what, Predicate<ItemStack> takes, List<ItemStack> ghosts, Optional<Step> orElse, List<Need> batch) implements Step {
        public Load {
            ghosts = List.copyOf(ghosts);
            batch = List.copyOf(batch);
        }

        public Load(String what, Predicate<ItemStack> takes, List<ItemStack> ghosts, Optional<Step> orElse) {
            this(what, takes, ghosts, orElse, List.of());
        }

        public static Load of(String what, Predicate<ItemStack> takes, ItemStack... ghosts) {
            return new Load(what, takes, List.of(ghosts), Optional.empty());
        }

        public Load orElse(Step next) {
            return new Load(what, takes, ghosts, Optional.of(next), batch);
        }

        /** Its batch when it names one, else one of anything it takes; then what its fallback needs. */
        @Override
        public List<Need> needs() {
            List<Need> out = new ArrayList<>(batch.isEmpty() ? List.of(new Need(takes, first(ghosts), 1)) : batch);
            orElse.ifPresent(next -> out.addAll(next.needs()));
            return out;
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
