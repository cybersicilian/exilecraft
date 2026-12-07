package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.work.Step;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;

/**
 * A block that can be read by looking at it (docs/diegetic-tells.md, layer 2). While a player's crosshair rests on it
 * within reach, its dial and the mark of what to do next stand over it for that player alone, and fold when they look
 * away ({@link Tells}). No click needed.
 *
 * <p>A station ({@link com.cybersicilian.exile_core.work.Workable}) needs nothing from this interface for its next step:
 * its own {@code next()} answers, the same one townsfolk read. A block entity implements {@code Tell} to add its dial,
 * or to give a next step when it is not a station. Both calls run a few times a second while someone looks, so keep
 * them cheap and free of side effects.
 */
public interface Tell {
    /** How far along, how hot, how full; null when there is nothing to read. */
    @Nullable
    Dial dial();

    /** What to do next, for a block that is not a station; null for none. */
    @Nullable
    default Step next() { return null; }

    /** The dial: what it measures, filled to {@code share} (0..1), with what it holds in its face. */
    record Dial(Cue.Gauge gauge, double share, List<ItemStack> holds) {
        public Dial {
            share = Math.max(0, Math.min(1, share));
            holds = holds.stream().filter(s -> s != null && !s.isEmpty()).limit(8).map(s -> s.copyWithCount(1)).toList();
        }

        public static Dial of(Cue.Gauge gauge, double share, ItemStack... holds) { return new Dial(gauge, share, List.of(holds)); }

        public static Dial of(Cue.Gauge gauge, double share, List<ItemStack> holds) { return new Dial(gauge, share, holds); }
    }
}
