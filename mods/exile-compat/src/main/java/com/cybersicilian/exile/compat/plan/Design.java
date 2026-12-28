package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.projectreddog.minetorio.belt.SplitterBlock;
import com.projectreddog.minetorio.machine.MultiCell;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.Property;

/** A private, immutable revision. Only block states cross this boundary. Never copy a block entity or an inventory. */
public record Design(ResourceLocation id, String name, int width, int height, int depth, String cells, List<BlockState> states) {
    public static final int SIDE = 16, VOLUME = SIDE * SIDE * SIDE, LIMIT = 16, NAME = 22;
    public static final String SYMBOLS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final String NS = "exile_blueprint";

    public static boolean personal(ResourceLocation id) { return NS.equals(id.getNamespace()); }

    static boolean valid(int n) { return n > 0 && n <= SIDE; }

    /** A robot spends a single block item per cell. Multi-part and stacked states cannot use that contract. */
    public static boolean supported(BlockState s) {
        var b = s.getBlock();
        return b.asItem() instanceof BlockItem item && item.getBlock() == b
                && !(b instanceof GameMasterBlock || b instanceof MultiCell || b instanceof SplitterBlock)
                && !s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && !s.hasProperty(BlockStateProperties.BED_PART)
                && !(b instanceof SlabBlock && s.getValue(SlabBlock.TYPE) == SlabType.DOUBLE)
                && s.getFluidState().isEmpty() && s.getDestroySpeed(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO) >= 0;
    }

    /** Preserve placement geometry. Growth, charge, contents, signal and other runtime state start fresh. */
    public static BlockState geometry(BlockState source) {
        BlockState result = source.getBlock().defaultBlockState();
        for (Property<?> key : source.getProperties()) {
            switch (key.getName()) {
                case "facing", "axis", "half", "rotation", "shape", "face", "hinge", "orientation", "horizontal_facing" ->
                        result = copy(result, source, key);
                case "type" -> {
                    if (source.getBlock() instanceof SlabBlock) result = copy(result, source, key);
                }
            }
        }
        return result;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState target, BlockState source, Property<T> key) {
        return target.setValue(key, source.getValue(key));
    }

    /** y, z, x in reading order. Empty margins are cropped, interior gaps stay unconstrained. */
    static Design create(String label, int w, int h, int d, Function<BlockPos, BlockState> source) {
        if (!valid(w) || !valid(h) || !valid(d)) return null;
        Map<BlockState, Character> keys = new LinkedHashMap<>();
        char[] grid = new char[w * h * d];
        int left = w, low = h, back = d, right = -1, high = -1, front = -1;
        for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) {
            BlockState state = source.apply(new BlockPos(x, y, z));
            if (state == null || state.isAir()) continue;
            if (!supported(state)) return null;
            state = geometry(state);
            if (keys.size() == SYMBOLS.length() && !keys.containsKey(state)) return null;
            grid[(y * d + z) * w + x] = keys.computeIfAbsent(state, k -> SYMBOLS.charAt(keys.size()));
            left = Math.min(left, x);
            low = Math.min(low, y);
            back = Math.min(back, z);
            right = Math.max(right, x);
            high = Math.max(high, y);
            front = Math.max(front, z);
        }
        if (keys.isEmpty()) return null;
        StringBuilder data = new StringBuilder();
        for (int y = low; y <= high; y++) for (int z = back; z <= front; z++)
            data.append(grid, (y * d + z) * w + left, right - left + 1);
        String name = net.minecraft.util.StringUtil.filterText(label).strip();
        if (name.isEmpty()) name = keys.keySet().iterator().next().getBlock().getName().getString();
        return new Design(ResourceLocation.fromNamespaceAndPath(NS, UUID.randomUUID().toString()),
                net.minecraft.util.StringUtil.truncateStringIfNecessary(name, NAME, false),
                right - left + 1, high - low + 1, front - back + 1, data.toString().replace('\0', ' '), List.copyOf(keys.keySet()));
    }

    public BlockState state(char symbol) { return states.get(SYMBOLS.indexOf(symbol)); }

    public FrameGuide guide() {
        Map<Character, FrameGuide.Material> palette = new LinkedHashMap<>();
        for (int i = 0; i < states.size(); i++) {
            String block = BuiltInRegistries.BLOCK.getKey(states.get(i).getBlock()).toString();
            palette.put(SYMBOLS.charAt(i), new FrameGuide.Material(block, List.of(BlockMatcher.parse(block))));
        }
        List<List<String>> layers = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            List<String> rows = new ArrayList<>();
            for (int z = 0; z < depth; z++) {
                int at = (y * depth + z) * width;
                rows.add(cells.substring(at, at + width));
            }
            layers.add(rows);
        }
        return new FrameGuide(id, name, DroneOrders.FIRST_ACT, false, true, layers, palette);
    }

    CompoundTag save() {
        CompoundTag data = new CompoundTag();
        data.putString("Id", id.toString());
        data.putString("Name", name);
        data.putInt("Width", width);
        data.putInt("Height", height);
        data.putInt("Depth", depth);
        data.putString("Cells", cells);
        ListTag palette = new ListTag();
        states.forEach(s -> palette.add(NbtUtils.writeBlockState(s)));
        data.put("Palette", palette);
        return data;
    }

    static Design read(CompoundTag data) {
        var id = ResourceLocation.tryParse(data.getString("Id"));
        int w = data.getInt("Width"), h = data.getInt("Height"), d = data.getInt("Depth");
        String cells = data.getString("Cells");
        if (id == null || !personal(id) || !valid(w) || !valid(h) || !valid(d) || cells.length() != w * h * d) return null;
        List<BlockState> states = new ArrayList<>();
        for (Tag t : data.getList("Palette", Tag.TAG_COMPOUND)) {
            var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), (CompoundTag) t);
            if (!supported(state) || states.size() >= SYMBOLS.length()) return null;
            states.add(state);
        }
        if (cells.isBlank() || cells.chars().anyMatch(c -> c != ' ' && (SYMBOLS.indexOf(c) < 0 || SYMBOLS.indexOf(c) >= states.size()))) return null;
        return new Design(id, data.getString("Name"), w, h, d, cells, List.copyOf(states));
    }
}
