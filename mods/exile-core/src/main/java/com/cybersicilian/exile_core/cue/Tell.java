package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.work.Step;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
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

    /**
     * The sneak-look slip's lines (layer 4): one icon and figure each. {@code line} is the look-at table's line id
     * ({@code assets/exile_core/look_at.json}) that says which skills read it: {@code exile_core:slip_heat},
     * {@code exile_core:slip_time}, {@code exile_core:slip_fuel}; any other {@code exile_core:} id is always read.
     * Only read when a player sneaks while looking.
     */
    default List<Figure> figures() { return List.of(); }

    /**
     * The slip's lines as {@code looker} sees them: a figure that is theirs alone (their odds at a bow drill, their
     * account at a town's desk, #2677). By default the same lines for everyone ({@link #figures()}).
     */
    default List<Figure> figures(net.minecraft.server.level.ServerPlayer looker) { return figures(); }

    /** One line of the slip: its look-at line id, its icon, and its figure ("1,240 °C", "3/8", "2:10"). */
    record Figure(String line, ItemStack icon, Component value) {
        public static final String HEAT = "exile_core:slip_heat", TIME = "exile_core:slip_time",
                FUEL = "exile_core:slip_fuel", COUNT = "exile_core:slip_count";

        public static Figure of(String line, net.minecraft.world.level.ItemLike icon, String value) {
            return new Figure(line, new ItemStack(icon), Component.literal(value));
        }

        /** Ticks as minutes and seconds, "2:05". */
        public static String time(int ticks) {
            int s = Math.max(0, ticks) / 20;
            return s / 60 + ":" + String.format("%02d", s % 60);
        }
    }

    /**
     * A reading made up on the spot, for a block whose state lives elsewhere than its own block entity: a formed
     * machine's part reads its machine, a plain block its state ({@link Source}).
     */
    record Reading(@Nullable Dial dial, @Nullable Step next, List<Figure> figures) implements Tell {
        public Reading {
            figures = List.copyOf(figures);
        }

        public static Reading of(@Nullable Dial dial) { return new Reading(dial, null, List.of()); }

        public static Reading of(@Nullable Dial dial, @Nullable Step next) { return new Reading(dial, next, List.of()); }

        public Reading with(Figure... lines) { return new Reading(dial, next, List.of(lines)); }
    }

    /**
     * Where {@link Tells} finds a tell for a block that is not one itself (#2624): a block class implements it to read
     * its own state, and a system whose blocks share one holder (formed machines) registers one with
     * {@link Tells#source}. Called a few times a second per looking player; keep it cheap.
     */
    @FunctionalInterface
    interface Source {
        @Nullable
        Tell tellAt(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos);
    }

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
