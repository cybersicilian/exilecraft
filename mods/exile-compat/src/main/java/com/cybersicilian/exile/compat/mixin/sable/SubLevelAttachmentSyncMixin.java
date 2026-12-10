package com.cybersicilian.exile.compat.mixin.sable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.sublevel.system.SubLevelTrackingSystem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.attachment.AttachmentSync;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A sub-level's chunks reach a player with their synced data attachments (#1597). Sable sends a sub-level's plot
 * chunks itself when a player starts tracking it ({@code sendFullSync}: one bundle, then each chunk's POI data), not
 * through the vanilla chunk sender, so NeoForge's {@code ChunkWatchEvent.Sent} never fires for them and no chunk or
 * block entity attachment is sent: Exile Core's paint on a ship was invisible to anyone who came near after it was
 * painted. Right after the bundle, each chunk's attachments go out as NeoForge sends them for any other chunk. Later
 * changes already reach trackers (Sable answers {@code ChunkMap.getPlayers} for plot chunks).
 */
@Mixin(value = SubLevelTrackingSystem.class, remap = false)
abstract class SubLevelAttachmentSyncMixin {
    @WrapOperation(method = "sendFullSync", at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/sublevel/plot/SubLevelPlayerChunkSender;sendChunkPoiData(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/LevelChunk;)V"))
    private void exile$sendAttachments(ServerLevel level, LevelChunk chunk, Operation<Void> original,
                                       @Local(argsOnly = true) ServerPlayer player) {
        original.call(level, chunk);
        AttachmentSync.onChunkSent(new ChunkWatchEvent.Sent(player, chunk, level));
    }
}
