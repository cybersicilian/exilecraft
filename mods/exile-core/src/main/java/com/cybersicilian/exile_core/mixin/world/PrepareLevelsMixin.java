package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.prep.PrepLifecycle;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * World prep (WorldPrep): a new world choosing its start, the spawn area's stage, and the moment every level is made
 * and wired before it. Choosing the start generates whole chunks on the server thread when no mod names the spawn
 * (49 s on a loaded Mac, #1703), so it is a stage of its own rather than a blank panel.
 */
@Mixin(MinecraftServer.class)
public abstract class PrepareLevelsMixin {
    @Inject(method = "setInitialSpawn", at = @At("HEAD"))
    private static void exile$startChoosing(ServerLevel level, ServerLevelData data, boolean bonusChest, boolean debug,
                                            CallbackInfo ci) {
        PrepLifecycle.startChoosing();
    }

    /** Every return, the early one a mod's CreateSpawnPosition takes included. */
    @Inject(method = "setInitialSpawn", at = @At("RETURN"))
    private static void exile$startChosen(ServerLevel level, ServerLevelData data, boolean bonusChest, boolean debug,
                                          CallbackInfo ci) {
        PrepLifecycle.startChosen();
    }

    @Inject(method = "prepareLevels", at = @At("HEAD"))
    private void exile$spawnStarting(ChunkProgressListener listener, CallbackInfo ci) {
        PrepLifecycle.spawnStarting((MinecraftServer) (Object) this);
    }

    @Inject(method = "prepareLevels", at = @At("RETURN"))
    private void exile$spawnReady(ChunkProgressListener listener, CallbackInfo ci) {
        PrepLifecycle.spawnReady();
    }
}
