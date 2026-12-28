package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile_core.multiblock.FrameGuide;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Vanilla single-palette structure exchange. Do not instantiate block entities or deserialize their data. */
public final class JournalSchematic {
    private JournalSchematic() {}

    private static int volume(int w, int h, int d) {
        if (!Design.fits(w, h, d) || (long) w * h * d > 32768) throw new IllegalArgumentException("size");
        return w * h * d;
    }

    private static ListTag triple(int x, int y, int z) {
        var list = new ListTag();
        list.add(IntTag.valueOf(x));
        list.add(IntTag.valueOf(y));
        list.add(IntTag.valueOf(z));
        return list;
    }

    private static ListTag triple(CompoundTag tag, String field) {
        var list = tag.getList(field, Tag.TAG_INT);
        if (list.size() != 3) throw new IllegalArgumentException(field);
        return list;
    }

    public static CompoundTag write(FrameGuide frame, Function<Character, BlockState> exact) {
        volume(frame.width(), frame.height(), frame.depth());
        Map<BlockState, Integer> indices = new LinkedHashMap<>();
        Map<Character, Integer> keys = new LinkedHashMap<>();
        var palette = new ListTag();
        var blocks = new ListTag();
        frame.palette().forEach((key, material) -> {
            BlockState state = exact.apply(key);
            if (state == null) {
                if (Design.personal(frame.id())) throw new IllegalArgumentException("stale design");
                if (material.chosen().isEmpty()) return;
                state = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(material.chosen())).orElseThrow().defaultBlockState();
            }
            if (!Design.automatic(state)) return;
            int index = indices.computeIfAbsent(Design.geometry(state), clean -> {
                palette.add(NbtUtils.writeBlockState(clean));
                return palette.size() - 1;
            });
            keys.put(key, index);
        });
        for (int y = 0; y < frame.height(); y++) for (int z = 0; z < frame.depth(); z++) {
            String row = frame.layers().get(y).get(z);
            for (int x = 0; x < row.length(); x++) {
                Integer index = keys.get(row.charAt(x));
                if (index == null) continue;
                var cell = new CompoundTag();
                cell.put("pos", triple(x, y, z));
                cell.putInt("state", index);
                blocks.add(cell);
            }
        }
        if (blocks.isEmpty()) throw new IllegalArgumentException("no automatic cells");
        var data = new CompoundTag();
        data.put("size", triple(frame.width(), frame.height(), frame.depth()));
        data.put("palette", palette);
        data.put("blocks", blocks);
        data.put("entities", new ListTag());
        NbtUtils.addCurrentDataVersion(data);
        return data;
    }

    public static Design read(CompoundTag data, String name) {
        var size = triple(data, "size");
        int w = size.getInt(0), h = size.getInt(1), d = size.getInt(2);
        BlockState[] cells = new BlockState[volume(w, h, d)];
        var palette = data.getList("palette", Tag.TAG_COMPOUND);
        var blocks = data.getList("blocks", Tag.TAG_COMPOUND);
        if (data.contains("palettes") || palette.isEmpty() || palette.size() > Design.COLORS || blocks.size() > cells.length)
            throw new IllegalArgumentException("palette");
        BlockState[] states = new BlockState[palette.size()];
        for (int i = 0; i < states.length; i++) {
            var tag = palette.getCompound(i);
            var id = ResourceLocation.parse(tag.getString("Name"));
            var block = BuiltInRegistries.BLOCK.getOptional(id).orElseThrow();
            var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag);
            if (!state.is(block)) throw new IllegalArgumentException("block");
            var props = tag.getCompound("Properties");
            var actual = NbtUtils.writeBlockState(state).getCompound("Properties");
            for (String key : props.getAllKeys()) if (!props.get(key).equals(actual.get(key)))
                throw new IllegalArgumentException("property");
            states[i] = state;
        }
        for (int i = 0; i < blocks.size(); i++) {
            var entry = blocks.getCompound(i);
            var pos = triple(entry, "pos");
            int x = pos.getInt(0), y = pos.getInt(1), z = pos.getInt(2), index = entry.getInt("state");
            if (x < 0 || x >= w || y < 0 || y >= h || z < 0 || z >= d || !entry.contains("state", Tag.TAG_INT)
                    || index < 0 || index >= states.length) throw new IllegalArgumentException("cell");
            int at = (y * d + z) * w + x;
            if (cells[at] != null) throw new IllegalArgumentException("duplicate cell");
            cells[at] = states[index];
        }
        var design = new Design.Builder(w, h, d);
        for (int i = 0; i < cells.length; i++) {
            var state = cells[i];
            if (state == null || state.isAir()
                    || state.hasProperty(BlockStateProperties.BED_PART) && state.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT
                    || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                        && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) continue;
            if (!design.add(i % w, i / w / d, i / w % d, state)) throw new IllegalArgumentException("unsupported cell");
        }
        var result = design.finish(Design.fresh(), name);
        if (result == null) throw new IllegalArgumentException("empty");
        return result;
    }
}
