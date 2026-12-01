package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.update.RegenScanner;
import com.cybersicilian.exile_core.world.update.WorldUpdates;
import net.minecraft.world.level.chunk.storage.ChunkScanAccess;
import net.minecraft.world.level.chunk.storage.ChunkStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A level's chunk scanner reports chunks that world updates will regenerate as missing ({@link RegenScanner}, #1563). */
@Mixin(ChunkStorage.class)
public abstract class ChunkStorageScanMixin {
    @Unique
    private RegenScanner exile$scanner;

    @Inject(method = "chunkScanner", at = @At("RETURN"), cancellable = true)
    private void exile$regenScanner(CallbackInfoReturnable<ChunkScanAccess> cir) {
        if (!((Object) this instanceof WorldUpdates.MapLevel map)) return; // only a level's ChunkMap
        if (exile$scanner == null) exile$scanner = new RegenScanner(cir.getReturnValue(), map);
        cir.setReturnValue(exile$scanner);
    }
}
