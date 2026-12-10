package com.hbm.ntm.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Who works the reactor, as the pack sees them (#2525): working its controls and refuelling it trains a skill, and a
 * refused use shows the pack's why-mark. The port only declares the seam (plan § 3, point 4); Exile Core installs the
 * real one (Engineering XP, the cue kit's marks). Until it does, nothing is trained and a refusal is a plain click.
 */
public interface ReactorCrew {
    /** Why a use was refused. */
    enum Refusal {
        /** The rod (or the column) is too hot for a hand. */
        HOT,
        /** Nothing there to take. */
        EMPTY,
        /** No room for it. */
        FULL,
        /** That item doesn't go in this column. */
        WRONG_ITEM,
        /** No formed reactor within reach of this control. */
        NO_REACTOR
    }

    /** {@code player} did reactor work worth {@code xp} (before the pack's own multipliers). */
    void trained(ServerPlayer player, double xp);

    /** {@code player}'s use at {@code pos} was refused for {@code why}. */
    void refused(ServerPlayer player, BlockPos pos, Refusal why);

    /** No pack installed. */
    ReactorCrew NONE = new ReactorCrew() {
        @Override
        public void trained(ServerPlayer player, double xp) {}

        @Override
        public void refused(ServerPlayer player, BlockPos pos, Refusal why) {
            player.level().playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.6f, 1.0f);
        }
    };

    static ReactorCrew get() { return Holder.crew; }

    /** Installs the pack's crew (null puts {@link #NONE} back). */
    static void install(ReactorCrew crew) { Holder.crew = crew == null ? NONE : crew; }

    final class Holder {
        private static volatile ReactorCrew crew = NONE;

        private Holder() {}
    }
}
