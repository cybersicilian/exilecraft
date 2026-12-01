package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.update.WorldUpdates;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * World updates (#1563): a stale chunk nothing used reads as missing, so it generates afresh, and every chunk that
 * starts generating is stamped with the newest epoch. {@code readChunk} serves both chunk loads and the full-chunk
 * checks of structure placement.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapUpdateMixin implements WorldUpdates.MapLevel {
    @Shadow @Final ServerLevel level;

    @Override
    public ServerLevel exile$level() { return level; }

    @Inject(method = "readChunk", at = @At("RETURN"), cancellable = true)
    private void exile$regenerateUnused(ChunkPos pos, CallbackInfoReturnable<CompletableFuture<Optional<CompoundTag>>> cir) {
        ServerLevel at = level;
        if (!WorldUpdates.active(at)) return;
        cir.setReturnValue(cir.getReturnValue().thenApply(chunk -> WorldUpdates.filter(at, pos, chunk)));
    }

    @Inject(method = "createEmptyChunk", at = @At("RETURN"))
    private void exile$stampFresh(ChunkPos pos, CallbackInfoReturnable<ChunkAccess> cir) {
        WorldUpdates.stamp(cir.getReturnValue());
    }
}
