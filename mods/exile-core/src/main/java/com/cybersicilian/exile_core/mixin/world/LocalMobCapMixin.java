package com.cybersicilian.exile_core.mixin.world;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LocalMobCapCalculator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * NaturalSpawner checks several categories in succession for the same chunk. Vanilla already
 * memoizes this list by packed chunk for the lifetime of one server-thread spawn calculation.
 * Keep its last entry beside the map so consecutive categories skip the hash probe (#3573).
 * Only the player list is stable. Counts and category limits are still read on every check.
 */
@Mixin(LocalMobCapCalculator.class)
abstract class LocalMobCapMixin {
    @Shadow @Final private Long2ObjectMap<List<ServerPlayer>> playersNearChunk;
    @Unique private long exile$lastChunk;
    @Unique private List<ServerPlayer> exile$lastPlayers;

    @WrapMethod(method = "getPlayersNear")
    private List<ServerPlayer> exile$playersNear(ChunkPos pos, Operation<List<ServerPlayer>> original) {
        long key = pos.toLong();
        if (exile$lastPlayers != null && exile$lastChunk == key) return exile$lastPlayers;
        // At 75% of 128 slots, skip the intermediate resize to 256 and reserve
        // a 17 x 17 chunk square. Smaller scans keep vanilla's incremental growth.
        if (playersNearChunk instanceof Long2ObjectOpenHashMap<?> map && map.size() == 96) {
            map.ensureCapacity(17 * 17);
        }
        List<ServerPlayer> players = original.call(pos);
        exile$lastChunk = key;
        exile$lastPlayers = players;
        return players;
    }
}
