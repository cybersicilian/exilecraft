package com.cybersicilian.exile.compat.benches;

import earth.terrarium.handcrafted.common.blocks.BenchBlock;
import earth.terrarium.handcrafted.common.blocks.base.properties.OptionalColorProperty;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.ChunkPos;

public final class LegacyBenchColors {
    private LegacyBenchColors() {}

    public static OptionalColorProperty legacyColor(CompoundTag state) {
        String id = state.getString("Name");
        if (!id.startsWith("everycomp:hc/") || !id.endsWith("_bench")) return null;
        ResourceLocation name = ResourceLocation.tryParse(id);
        CompoundTag properties = state.getCompound("Properties");
        if (!properties.contains("color", Tag.TAG_STRING) || name == null
               
                || !(BuiltInRegistries.BLOCK.getOptional(name).orElse(null) instanceof CompactBench)) return null;
        return BenchBlock.COLOR.getValue(properties.getString("color"))
                .orElseThrow(() -> new IllegalArgumentException("Unknown bench color in " + state));
    }

    public static void compact(CompoundTag state, OptionalColorProperty color) {
        CompoundTag properties = state.getCompound("Properties");
        properties.remove("color");
        properties.putString("cushioned", Boolean.toString(color != OptionalColorProperty.NONE));
    }

    public static CompoundTag cushion(BlockPos pos, OptionalColorProperty color) {
        CompoundTag data = new CompoundTag();
        data.putString("id", BenchCushion.ID.toString());
        data.putString(BenchCushion.TAG, color.getSerializedName());
        data.putInt("x", pos.getX());
        data.putInt("y", pos.getY());
        data.putInt("z", pos.getZ());
        return data;
    }

    public static boolean chunk(CompoundTag root, ChunkPos chunk) {
        ListTag sections = root.getList("sections", Tag.TAG_COMPOUND);
        ListTag existing = root.getList("block_entities", Tag.TAG_COMPOUND);
        ListTag added = new ListTag();
        boolean changed = false;
        for (int index = 0; index < sections.size(); index++) {
            CompoundTag section = sections.getCompound(index);
            changed |= section(section.getCompound("block_states"), chunk, section.getByte("Y"), added);
        }
        if (!changed) return false;
        appendCushions(existing, added);
        root.put("block_entities", existing);
        return true;
    }

    public static void appendCushions(ListTag existing, ListTag added) {
        if (added.isEmpty()) return;
        LongOpenHashSet occupied = new LongOpenHashSet();
        for (int i = 0; i < existing.size(); i++) {
            CompoundTag tag = existing.getCompound(i);
            occupied.add(BlockPos.asLong(tag.getInt("x"), tag.getInt("y"), tag.getInt("z")));
        }
        for (int i = 0; i < added.size(); i++) {
            CompoundTag tag = added.getCompound(i);
            if (!occupied.add(BlockPos.asLong(tag.getInt("x"), tag.getInt("y"), tag.getInt("z")))) {
                throw new IllegalArgumentException("Legacy bench already has conflicting block entity data at " + tag);
            }
        }
        existing.addAll(added);
    }

    public static boolean section(CompoundTag blockStates, ChunkPos chunk, int sectionY, ListTag added) {
        ListTag palette = blockStates.getList("palette", Tag.TAG_COMPOUND);
        OptionalColorProperty[] colors = null;
        boolean colored = false;
        for (int i = 0; i < palette.size(); i++) {
            OptionalColorProperty color = legacyColor(palette.getCompound(i));
            if (color == null) continue;
            if (colors == null) colors = new OptionalColorProperty[palette.size()];
            colors[i] = color;
            colored |= color != OptionalColorProperty.NONE;
        }
        if (colors == null) return false;
        if (colored) {
            SimpleBitStorage storage = palette.size() == 1 ? null : new SimpleBitStorage(
                    Math.max(4, Mth.ceillog2(palette.size())), 4096, blockStates.getLongArray("data"));
            for (int i = 0; i < 4096; i++) {
                OptionalColorProperty color = colors[storage == null ? 0 : storage.get(i)];
                if (color != null && color != OptionalColorProperty.NONE) {
                    BlockPos pos = new BlockPos(chunk.getMinBlockX() + (i & 15), (sectionY << 4) + (i >> 8),
                            chunk.getMinBlockZ() + ((i >> 4) & 15));
                    added.add(cushion(pos, color));
                }
            }
        }
        for (int i = 0; i < colors.length; i++) {
            if (colors[i] != null) compact(palette.getCompound(i), colors[i]);
        }
        return true;
    }
}
