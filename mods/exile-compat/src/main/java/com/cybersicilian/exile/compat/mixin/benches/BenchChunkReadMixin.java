package com.cybersicilian.exile.compat.mixin.benches;

import com.cybersicilian.exile.compat.benches.LegacyBenchColors;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkSerializer.class)
abstract class BenchChunkReadMixin {
    @Inject(method = "read", at = @At("HEAD"))
    private static void exile$migrateBenchColors(ServerLevel level, PoiManager poi, RegionStorageInfo info,
            ChunkPos chunk, CompoundTag tag, CallbackInfoReturnable<ProtoChunk> output) {
        if (LegacyBenchColors.chunk(tag, chunk)) tag.putBoolean("shouldSave", true);
    }
}
