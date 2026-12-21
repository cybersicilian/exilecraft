package com.cybersicilian.exile.compat.mixin.electricity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.client.PortInfoHud;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The HUD scans hundreds of blocks per frame. Share only the current chunk within one search. */
@Mixin(value = PortInfoHud.class, remap = false)
public abstract class PortInfoHudMixin {
    @WrapOperation(method = "find", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"),
            require = 0)
    private static BlockEntity exile$port(Level level, BlockPos at, Operation<BlockEntity> get,
            @Share("exile_chunk") LocalRef<LevelChunk> last) {
        if (level.isOutsideBuildHeight(at)) return null;
        LevelChunk chunk = last.get();
        if (chunk == null || chunk.getPos().x != (at.getX() >> 4) || chunk.getPos().z != (at.getZ() >> 4)) {
            chunk = level.getChunkAt(at);
            last.set(chunk);
        }
        return chunk.getBlockState(at).hasBlockEntity() ? get.call(level, at) : null;
    }
}
