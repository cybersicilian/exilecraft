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
    record Need(Predicate<ItemStack> takes, ItemStack ghost, int count, boolean oneKind) {
        public Need {
            ghost = ghost.copy();
        }

        /** A need any mix of what {@code takes} accepts fills (bowls and pots for one kiln). */
        public Need(Predicate<ItemStack> takes, ItemStack ghost, int count) {
            this(takes, ghost, count, false);
        }

        /**
         * This need held to {@code kind} alone (#2827): what takes it now takes only stacks of that item and
         * components, shown as it, {@code count} of it. A one-kind batch is narrowed to the kind already on hand.
         */
        public Need of(ItemStack kind, int count) {
            ItemStack k = kind.copyWithCount(1);
            return new Need(s -> takes.test(s) && ItemStack.isSameItemSameComponents(s, k), k, count, oneKind);
        }
    }

    /** What this step needs in the supply: a load's inputs, a stroke's tool (as many as it spends, #2813); nothing for the rest. */
    default List<Need> needs() {
        return this instanceof Stroke s && !s.needsNoTool() ? List.of(new Need(s.tool(), first(s.ghosts()), s.uses())) : List.of();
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
        /**
         * The batch a one-place hand station names (a sawhorse's beam, a spalling stone, a bench vise, #2818): it works
         * a piece at a time, but its in crate is stocked a quarter stack a haul, so one trip feeds a stretch of work.
         */
        public static final int ARMLOAD = 16;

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

        /**
         * A single-input load that names its batch size (#2813): {@code count} of what {@code takes} accepts fills it
         * (a kiln's free places), so a hauler brings them in one trip rather than one a trip.
         */
        public static Load batchOf(String what, Predicate<ItemStack> takes, int count, ItemStack... ghosts) {
            List<ItemStack> shown = List.of(ghosts);
            return new Load(what, takes, shown, Optional.empty(), List.of(new Need(takes, first(shown), Math.max(1, count))));
        }

        public Load orElse(Step next) {
            return new Load(what, takes, ghosts, Optional.of(next), batch);
        }

        /**
         * A batch the station runs one kind at a time (#2827): one slot that takes a single item, so oak and birch
         * logs never share a sawmill's carriage. A hauler brings one kind for it, topped up only with the same kind,
         * and the kind its in crate already holds before any other ({@link StationWork#shortOf}).
         */
        public Load oneKind() {
            return new Load(what, takes, ghosts, orElse, batch.stream().map(n -> new Need(n.takes(), n.ghost(), n.count(), true)).toList());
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
     * {@code uses} is how many of its tool the strokes still to come spend (a keg's pour sets one tankard in the tap a
     * serving, #2813), so a hauler brings them all at once; 1 for a tool the worker keeps.
     */
    record Stroke(String what, Predicate<ItemStack> tool, List<ItemStack> ghosts, int uses) implements Step {
        public Stroke {
            ghosts = List.copyOf(ghosts);
            uses = Math.max(1, uses);
        }

        /** A stroke whose tool is kept (or spent one at a time with nothing more to come). */
        public Stroke(String what, Predicate<ItemStack> tool, List<ItemStack> ghosts) {
            this(what, tool, ghosts, 1);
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
