package com.cybersicilian.exile_core.lockpick;

import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/**
 * A lock fitted to a door, trapdoor, gate or container (#1431).
 *
 * @param owner   who holds the key: a player, or a townsperson, settlement or house the law knows
 * @param tier    the lock's make
 * @param player  whether the owner is a player (a player's lock is never picked; only their team gets in)
 * @param nightly whether it shuts only at night (a townsfolk lock); an owner's own lock is always shut
 * @param seed    the lock's pins (the same lock always picks the same way)
 */
public record LockRecord(UUID owner, LockTier tier, boolean player, boolean nightly, long seed) {
    static final Codec<LockTier> TIER = Codec.STRING.xmap(s -> LockTier.byId(s).orElse(LockTier.IRON), LockTier::id);

    public static final Codec<LockRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(LockRecord::owner),
            TIER.fieldOf("tier").forGetter(LockRecord::tier),
            Codec.BOOL.optionalFieldOf("player", false).forGetter(LockRecord::player),
            Codec.BOOL.optionalFieldOf("nightly", false).forGetter(LockRecord::nightly),
            Codec.LONG.fieldOf("seed").forGetter(LockRecord::seed)).apply(i, LockRecord::new));

    /** A lock in a chunk, kept with its position. */
    record At(long pos, LockRecord lock) {
        static final Codec<At> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("pos").forGetter(At::pos),
                LockRecord.CODEC.fieldOf("lock").forGetter(At::lock)).apply(i, At::new));
    }
}
