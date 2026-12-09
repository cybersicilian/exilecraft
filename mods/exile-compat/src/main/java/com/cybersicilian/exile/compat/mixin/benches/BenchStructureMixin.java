package com.cybersicilian.exile.compat.mixin.benches;

import com.cybersicilian.exile.compat.benches.BenchCushion;
import com.cybersicilian.exile.compat.benches.CompactBench;
import com.cybersicilian.exile.compat.benches.LegacyBenchColors;
import earth.terrarium.handcrafted.common.blocks.base.properties.OptionalColorProperty;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.Palette;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StructureTemplate.class)
abstract class BenchStructureMixin {
    @Shadow @Final private List<Palette> palettes;

    @Shadow
    private void loadPalette(HolderGetter<Block> blocks, ListTag palette, ListTag cells) {
        throw new AssertionError();
    }

    @Redirect(method = "load", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;loadPalette(Lnet/minecraft/core/HolderGetter;Lnet/minecraft/nbt/ListTag;Lnet/minecraft/nbt/ListTag;)V"))
    private void exile$readColors(StructureTemplate self, HolderGetter<Block> blocks, ListTag palette, ListTag cells) {
        Map<Integer, OptionalColorProperty> colors = new HashMap<>();
        for (int i = 0; i < palette.size(); i++) {
            OptionalColorProperty dye = LegacyBenchColors.legacyColor(palette.getCompound(i));
            if (dye != null) colors.put(i, dye);
        }
        if (colors.isEmpty()) {
            loadPalette(blocks, palette, cells);
            return;
        }
        ListTag compact = palette.copy();
        colors.forEach((index, dye) -> LegacyBenchColors.compact(compact.getCompound(index), dye));
        ListTag contents = cells.copy();
        for (int i = 0; i < contents.size(); i++) {
            CompoundTag cell = contents.getCompound(i);
            OptionalColorProperty dye = colors.get(cell.getInt("state"));
            if (dye != null && dye != OptionalColorProperty.NONE) {
                if (cell.contains("nbt")) throw new IllegalArgumentException("Conflicting legacy bench data");
                cell.put("nbt", LegacyBenchColors.cushion(exile$pos(cell), dye));
            }
        }
        loadPalette(blocks, compact, contents);
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void exile$writeLegacyColors(CompoundTag unused, CallbackInfoReturnable<CompoundTag> output) {
        if (palettes.stream().flatMap(palette -> palette.blocks().stream())
                .noneMatch(block -> block.state().getBlock() instanceof CompactBench)) return;
        // The base format has one shared NBT record per position. Write each palette's dye in its legacy state
        // and allocate IDs for whole tuples so independent alternate-palette colors survive another load.
        List<Map<BlockPos, StructureBlockInfo>> byPosition = new ArrayList<>(palettes.size());
        for (Palette palette : palettes) {
            var indexed = new HashMap<BlockPos, StructureBlockInfo>();
            for (StructureBlockInfo block : palette.blocks()) indexed.put(block.pos(), block);
            byPosition.add(indexed);
        }
        CompoundTag tag = output.getReturnValue();
        ListTag cells = tag.getList("blocks", Tag.TAG_COMPOUND);
        Map<List<CompoundTag>, Integer> tuples = new LinkedHashMap<>();
        for (int i = 0; i < cells.size(); i++) {
            CompoundTag cell = cells.getCompound(i);
            BlockPos pos = exile$pos(cell);
            var tuple = new ArrayList<CompoundTag>(byPosition.size());
            for (var palette : byPosition) {
                StructureBlockInfo block = palette.get(pos);
                CompoundTag state = NbtUtils.writeBlockState(block.state());
                if (block.state().getBlock() instanceof CompactBench) {
                    var properties = state.getCompound("Properties");
                    properties.remove("cushioned");
                    properties.putString("color", block.nbt() == null ? "none" : block.nbt().getString(BenchCushion.TAG));
                }
                tuple.add(state);
            }
            if (byPosition.getFirst().get(pos).state().getBlock() instanceof CompactBench) cell.remove("nbt");
            cell.putInt("state", tuples.computeIfAbsent(tuple, ignored -> tuples.size()));
        }
        ListTag encoded = new ListTag();
        for (int i = 0; i < palettes.size(); i++) {
            ListTag states = new ListTag();
            for (List<CompoundTag> tuple : tuples.keySet()) states.add(tuple.get(i));
            encoded.add(states);
        }
        if (encoded.size() == 1) tag.put("palette", encoded.getFirst());
        else tag.put("palettes", encoded);
    }

    @Unique
    private static BlockPos exile$pos(CompoundTag cell) {
        ListTag pos = cell.getList("pos", Tag.TAG_INT);
        return new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2));
    }
}
