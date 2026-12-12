package com.cybersicilian.exile_core.mixin.saves;

import com.cybersicilian.exile_core.client.saves.WorldNameCaches;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.IOException;
import java.nio.channels.OverlappingFileLockException;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Deleting a world from the list. A world this game still holds open (its server crashed or is still saving) answered
 * Delete with a crash, an OverlappingFileLockException the list doesn't catch (2026-12-11, twice): it is now the
 * list's own "could not delete" toast, and the world can be deleted after a restart. A deleted world's caches kept
 * outside its save under its name go with it ({@link WorldNameCaches}).
 */
@Mixin(WorldSelectionList.WorldListEntry.class)
public abstract class WorldDeleteMixin {
    @Shadow @Final LevelSummary summary;

    @WrapOperation(method = "doDeleteWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/LevelStorageSource;createAccess(Ljava/lang/String;)Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;"))
    private LevelStorageSource.LevelStorageAccess exile$heldOpen(LevelStorageSource source, String id,
                                                                 Operation<LevelStorageSource.LevelStorageAccess> op) throws IOException {
        try {
            return op.call(source, id);
        } catch (OverlappingFileLockException ex) {
            throw new IOException("the world " + id + " is still open in this game", ex);
        }
    }

    @Inject(method = "doDeleteWorld", at = @At("TAIL"))
    private void exile$forgetName(CallbackInfo ci) {
        if (!java.nio.file.Files.exists(net.minecraft.client.Minecraft.getInstance().getLevelSource().getBaseDir().resolve(summary.getLevelId()))) {
            WorldNameCaches.forget(summary.getLevelId(), summary.getLevelName());
        }
    }
}
