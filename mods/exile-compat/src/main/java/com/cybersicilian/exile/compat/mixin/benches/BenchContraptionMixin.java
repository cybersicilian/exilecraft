package com.cybersicilian.exile.compat.mixin.benches;

import com.cybersicilian.exile.compat.benches.LegacyBenchColors;
import earth.terrarium.handcrafted.common.blocks.base.properties.OptionalColorProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.Contraption", remap = false)
abstract class BenchContraptionMixin {
    @Inject(method = "readNBT", at = @At("HEAD"))
    private void exile$convertBenchColors(Level level, CompoundTag root, boolean spawnPacket, CallbackInfo output) {
        if (root.get("Blocks") instanceof CompoundTag blocks) {
            ListTag states = blocks.getList("Palette", Tag.TAG_COMPOUND);
            var colors = new OptionalColorProperty[states.size()];
            for (int i = 0; i < states.size(); i++) {
                colors[i] = LegacyBenchColors.legacyColor(states.getCompound(i));
            }
            ListTag entries = blocks.getList("BlockList", Tag.TAG_COMPOUND);
            for (int i = 0; i < entries.size(); i++) {
                CompoundTag row = entries.getCompound(i);
                int index = row.getInt("State");
                if (index >= 0 && index < colors.length) exile$insertDye(row, colors[index]);
            }
            for (int i = 0; i < colors.length; i++) {
                if (colors[i] != null) LegacyBenchColors.compact(states.getCompound(i), colors[i]);
            }
        } else if (root.get("Blocks") instanceof ListTag list) {
            for (int i = 0; i < list.size(); i++) {
                CompoundTag row = list.getCompound(i);
                CompoundTag state = row.getCompound("Block");
                OptionalColorProperty dye = LegacyBenchColors.legacyColor(state);
                if (dye == null) continue;
                exile$insertDye(row, dye);
                LegacyBenchColors.compact(state, dye);
            }
        }
    }

    @Unique
    private static void exile$insertDye(CompoundTag row, OptionalColorProperty dye) {
        if (dye == null || dye == OptionalColorProperty.NONE) return;
        if (row.contains("Data") || row.contains("UpdateTag")) {
            throw new IllegalArgumentException("Conflicting legacy bench contraption data");
        }
        CompoundTag stored = LegacyBenchColors.cushion(BlockPos.of(row.getLong("Pos")), dye);
        row.put("Data", stored);
        row.put("UpdateTag", stored.copy());
    }
}
