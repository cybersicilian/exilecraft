package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.prep.PrepLifecycle;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.progress.ChunkProgressListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** World prep (WorldPrep): the spawn area's stage, and the moment every level is made and wired before it. */
@Mixin(MinecraftServer.class)
public abstract class PrepareLevelsMixin {
    @Inject(method = "prepareLevels", at = @At("HEAD"))
    private void exile$spawnStarting(ChunkProgressListener listener, CallbackInfo ci) {
        PrepLifecycle.spawnStarting((MinecraftServer) (Object) this);
    }

    @Inject(method = "prepareLevels", at = @At("RETURN"))
    private void exile$spawnReady(ChunkProgressListener listener, CallbackInfo ci) {
        PrepLifecycle.spawnReady();
    }
}
