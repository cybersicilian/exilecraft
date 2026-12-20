package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.ExileCore;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Queue;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A ticket may reclaim a pending holder while its save callback waits in the unload queue (#3553). */
@Mixin(ChunkMap.class)
abstract class StaleUnloadMixin {
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<ChunkHolder> pendingUnloads;
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<ChunkHolder> updatingChunkMap;
    @Shadow @Final private Queue<Runnable> unloadQueue;
    @Shadow @Final LongSet toDrop;
    @Shadow @Final ServerLevel level;
    @Unique private long exile$nextDrainLog;
    @Unique private int exile$reclaimed;

    @Inject(method = "scheduleUnload", at = @At("HEAD"), cancellable = true)
    private void exile$skipReclaimedUnload(long pos, ChunkHolder holder, CallbackInfo ci) {
        // Vanilla also requires this exact entry before saving. Retrying an obsolete unload on a
        // completed future can spin forever in processUnloads. A later drop schedules a new save.
        if (pendingUnloads.get(pos) != holder) {
            exile$reclaimed++;
            ci.cancel();
        }
    }

    @Inject(method = "processUnloads", at = @At("HEAD"))
    private void exile$reportDrain(BooleanSupplier hasTime, CallbackInfo ci) {
        if (level.getServer().isRunning()) return;
        long now = System.nanoTime();
        if (exile$nextDrainLog != 0 && now - exile$nextDrainLog < 0) return;
        exile$nextDrainLog = now + 5_000_000_000L;
        if (updatingChunkMap.isEmpty() && pendingUnloads.isEmpty() && unloadQueue.isEmpty()
                && toDrop.isEmpty() && exile$reclaimed == 0) return;
        ExileCore.LOGGER.info("Shutdown chunks {}: active {}, dropping {}, pending {}, callbacks {}, stale retries skipped {}",
                level.dimension().location(), updatingChunkMap.size(), toDrop.size(), pendingUnloads.size(),
                unloadQueue.size(), exile$reclaimed);
    }
}
