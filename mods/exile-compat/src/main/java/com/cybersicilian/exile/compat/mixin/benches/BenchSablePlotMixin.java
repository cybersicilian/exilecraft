package com.cybersicilian.exile.compat.mixin.benches;

import com.cybersicilian.exile.compat.benches.LegacyBenchColors;
import dev.ryanhcode.sable.sublevel.plot.ServerLevelPlot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerLevelPlot.class, remap = false)
abstract class BenchSablePlotMixin {
    @Inject(method = "load", at = @At("HEAD"))
    private void exile$migrateBenchColors(CompoundTag root, CallbackInfo output) {
        ServerLevelPlot plot = (ServerLevelPlot) (Object) this;
        CompoundTag chunks = root.getCompound("chunks");
        for (String chunkKey : chunks.getAllKeys()) {
            ChunkPos pos = plot.toGlobal(new ChunkPos(Long.parseLong(chunkKey)));
            CompoundTag chunk = chunks.getCompound(chunkKey);
            CompoundTag sections = chunk.getCompound("sections");
            ListTag added = new ListTag();
            boolean changed = false;
            for (String sectionKey : sections.getAllKeys()) {
                int y = plot.getSubLevel().getLevel().getSectionYFromSectionIndex(Integer.parseInt(sectionKey));
                changed |= LegacyBenchColors.section(sections.getCompound(sectionKey).getCompound("block_states"),
                        pos, y, added);
            }
            if (changed) {
                ListTag entities = chunk.getList("block_entities", Tag.TAG_COMPOUND);
                LegacyBenchColors.appendCushions(entities, added);
                chunk.put("block_entities", entities);
            }
        }
    }
}
