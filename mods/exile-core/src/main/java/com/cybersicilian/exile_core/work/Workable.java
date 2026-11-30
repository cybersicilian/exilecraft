package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.StationPace;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * A station worked by hand in the world (docs/station-work.md): its verbs as calls anyone can make. The station's own
 * click handlers make the same calls with {@link Worker#of(net.minecraft.server.level.ServerPlayer)}, so a player and
 * a townsperson working it can't behave differently. Found with {@link Workables#at}.
 *
 * <p>A station with a block entity implements {@link Station} on it and needs no registration. One without (a
 * worktop) registers a {@code Workable} for its block with {@link Workables#register}.
 */
public interface Workable {
    /** What the station wants next. */
    Step next(ServerLevel level, BlockPos pos);

    /** Offers an input: the station takes what it will from {@code held} (shrinking it if the worker spends). */
    boolean offer(ServerLevel level, BlockPos pos, ItemStack held, Worker who);

    /** One stroke of hand work with {@code tool} (empty for bare hands); false when the station refused it. */
    boolean stroke(ServerLevel level, BlockPos pos, ItemStack tool, Worker who);

    /** Takes one stack of finished output; empty when there is none. */
    ItemStack take(ServerLevel level, BlockPos pos, Worker who);

    /** The skill this station's work trains and is paced by; empty when it trains nothing (a kiln). */
    default Optional<Skill> skill() {
        return Optional.empty();
    }

    /** Ticks one stroke takes at level 1 ({@link StationPace#strokeTicks}). */
    default int strokeTicks() {
        return StationPace.DEFAULT_STROKE_TICKS;
    }

    /** The same verbs, on a station's block entity. */
    interface Station {
        Step next();

        boolean offer(Worker who, ItemStack held);

        boolean stroke(Worker who, ItemStack tool);

        ItemStack take(Worker who);

        default Optional<Skill> skill() {
            return Optional.empty();
        }

        default int strokeTicks() {
            return StationPace.DEFAULT_STROKE_TICKS;
        }
    }
}
