package com.cybersicilian.exile_core.skills.superskill;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * Industrialist's Grinding Gears (#2421): when a Create network stalls (its machines fall overstressed, so they stop),
 * every holder within {@link #REACH} blocks hears it grind to a stop from the machine where it stalled, so the sound
 * says which way. {@code mixin.compat.create.KineticStressMixin} calls {@link #stalled} as a machine turns
 * overstressed; one grind sounds per network per {@link #GAP} ticks, however many machines it has. Vanilla types only,
 * so the mixin can call it freely.
 */
public final class GrindingGears {
    public static final String GRINDING_GEARS = "industrialist.grinding_gears";
    /** How far the grind carries to a holder. */
    static final int REACH = 32;
    /** The least time between two grinds of one network. */
    static final long GAP = 100;

    private static final Map<Long, Long> LAST = new HashMap<>();

    private GrindingGears() {}

    /** Mixin hook: the machine at {@code pos}, in network {@code network}, just fell overstressed. */
    public static void stalled(@Nullable Level level, BlockPos pos, @Nullable Long network) {
        if (!(level instanceof ServerLevel sl)) return;
        long now = sl.getGameTime(), key = network != null ? network : pos.asLong();
        Long last = LAST.get(key);
        if (last != null && now - last < GAP && now >= last) return;
        LAST.put(key, now);
        if (LAST.size() > 256) LAST.values().removeIf(t -> now - t > GAP || t > now);
        for (ServerPlayer p : sl.players()) {
            if (p.blockPosition().distSqr(pos) > (double) REACH * REACH || !SuperPerks.has(p, GRINDING_GEARS)) continue;
            p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.GRINDSTONE_USE), SoundSource.BLOCKS,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2.5F, 0.5F, p.getRandom().nextLong()));
        }
    }
}
