package com.cybersicilian.exile_core.lockpick;

import com.cybersicilian.exile.rules.lockpick.LockRules;
import com.cybersicilian.exile.rules.lockpick.LockTier;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * What one player can tell of a lock (#1449): its make, what kind it is, and whether they hold its key or a picked
 * pass. The server works it out ({@link #of}); the client keeps it ({@code client/LockSightClient}) to refuse a locked
 * door before it swings and to draw the padlock, and Jade's look-at panel shows it ({@code compat/jade/ThiefJade}).
 * The parts that change with the clock (a town lock's night, a pass lapsing) travel as facts, so each side reads
 * {@link #access} against its own time.
 *
 * @param tier        the lock's make
 * @param player      a player's lock, which no pick opens
 * @param nightly     a town lock, shut from dusk to dawn
 * @param key         the looker holds its key
 * @param pickedUntil the game time the looker's picked pass lapses, or 0 for none
 */
public record LockSight(LockTier tier, boolean player, boolean nightly, boolean key, long pickedUntil) {
    public static final StreamCodec<ByteBuf, LockSight> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, (LockSight s) -> s.tier().ordinal(),
            ByteBufCodecs.BOOL, LockSight::player,
            ByteBufCodecs.BOOL, LockSight::nightly,
            ByteBufCodecs.BOOL, LockSight::key,
            ByteBufCodecs.VAR_LONG, LockSight::pickedUntil,
            (tier, player, nightly, key, until) -> new LockSight(
                    LockTier.values()[Math.floorMod(tier, LockTier.values().length)], player, nightly, key, until));

    /** What the lock is to the looker at these clock readings (a pass holds through its last tick, as on the server). */
    public LockRules.Access access(long gameTime, long dayTime) {
        return LockRules.access(player, nightly, key, pickedUntil > 0 && pickedUntil >= gameTime, dayTime);
    }

    /** The lock item of its make: the padlock's picture on the door and on the look-at panel. */
    public ItemStack item() {
        return new ItemStack(LockItems.lock(tier));
    }

    /** What {@code looker} can tell of the lock on {@code pos}; empty when there is none. */
    public static Optional<LockSight> of(ServerLevel level, BlockPos pos, ServerPlayer looker) {
        return of(level, pos, Locks.at(level, pos), looker);
    }

    /** As {@link #of(ServerLevel, BlockPos, ServerPlayer)}, for a lock already looked up. */
    static Optional<LockSight> of(ServerLevel level, BlockPos pos, Optional<LockRecord> lock, ServerPlayer looker) {
        return lock.map(l -> new LockSight(l.tier(), l.player(), l.nightly(), Locks.keyHolder(level, l, looker),
                Locks.passUntil(level, looker, pos)));
    }
}
