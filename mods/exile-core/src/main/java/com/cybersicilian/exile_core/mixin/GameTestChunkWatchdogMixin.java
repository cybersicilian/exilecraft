package com.cybersicilian.exile_core.mixin;

import java.util.Collection;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bounds the pre-start wait that vanilla's test timeout does not cover (#3092). */
@Mixin(GameTestInfo.class)
abstract class GameTestChunkWatchdogMixin {
    // GameTestServer runs without a tick delay, so ordinary test timeouts are far too short for async chunk IO.
    @Unique private static final int EXILE_CHUNK_WAIT_TICKS = 1_000_000;
    @Unique private int exile$chunkWaitTicks;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private Collection<GameTestListener> listeners;
    @Shadow private StructureBlockEntity structureBlockEntity;
    @Shadow private boolean chunksLoaded;
    @Shadow public abstract boolean isDone();
    @Shadow public abstract void fail(Throwable error);

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void exile$boundChunkWait(GameTestRunner runner, CallbackInfo ci) {
        if (!(level.getServer() instanceof GameTestServer) || isDone() || chunksLoaded || structureBlockEntity == null) return;
        if (++exile$chunkWaitTicks < EXILE_CHUNK_WAIT_TICKS) return;
        ChunkPos missing = StructureUtils.getStructureBoundingBox(structureBlockEntity).intersectingChunks()
                .filter(chunk -> !level.isPositionEntityTicking(chunk.getWorldPosition())).findFirst().orElse(null);
        if (missing == null) return;
        boolean canPositionTick = level.isNaturalSpawningAllowed(missing.getWorldPosition());
        boolean inEntityTickingRange = level.getChunkSource().chunkMap.getDistanceManager()
                .inEntityTickingRange(missing.toLong());
        fail(new IllegalStateException("Structure chunk " + missing + " did not become entity-ticking after "
                + EXILE_CHUNK_WAIT_TICKS + " server ticks (canPositionTick=" + canPositionTick
                + ", inEntityTickingRange=" + inEntityTickingRange + ")"));
        GameTestInfo test = (GameTestInfo) (Object) this;
        listeners.forEach(listener -> listener.testFailed(test, runner));
        ci.cancel();
    }
}
