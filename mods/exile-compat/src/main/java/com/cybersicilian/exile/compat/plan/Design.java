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
import com.projectreddog.minetorio.blueprint.Blueprint;
import com.projectreddog.minetorio.blueprint.BlueprintInfo;
import net.minecraft.core.Direction;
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
public record Design(ResourceLocation id, String name, int width, int height, int depth, byte[] places, List<BlockState> states) {
    public static final int SIDE = Blueprint.MAX_SIDE, HEIGHT = Blueprint.MAX_HEIGHT, BLOCKS = Blueprint.MAX_BLOCKS;
    public static final int COLORS = 4096, NAME = 32;
    private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final String NS = "exile_blueprint";

    public static ResourceLocation fresh() { return ResourceLocation.fromNamespaceAndPath(NS, UUID.randomUUID().toString()); }
    public static boolean personal(ResourceLocation id) { return NS.equals(id.getNamespace()); }
    public static char symbol(int key) { return key < LETTERS.length() ? LETTERS.charAt(key) : (char) (256 + key); }
    public static int index(char key) { return key < 256 ? LETTERS.indexOf(key) : key - 256; }
    public BlockState state(char symbol) { return states.get(index(symbol)); }

    public static boolean fits(int w, int h, int d) {
        return w > 0 && h > 0 && d > 0 && w <= SIDE && h <= HEIGHT && d <= SIDE;
    }

    public static String clean(String name) {
        return net.minecraft.util.StringUtil.truncateStringIfNecessary(net.minecraft.util.StringUtil.filterText(name).strip(), NAME, false);
    }

    /** MineTorio records just the origin of a door or bed. Keep it as a hand-placement marker. */
    public static boolean supported(BlockState s) {
        var b = s.getBlock();
        return b.asItem() instanceof BlockItem item && item.getBlock() == b
                && !(b instanceof GameMasterBlock || b instanceof MultiCell || b instanceof SplitterBlock)
                && !b.getDescriptionId().endsWith("_deposit")
                && !(s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                    && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)
                && !(s.hasProperty(BlockStateProperties.BED_PART)
                    && s.getValue(BlockStateProperties.BED_PART) == net.minecraft.world.level.block.state.properties.BedPart.FOOT)
                && s.getFluidState().isEmpty()
                && s.getDestroySpeed(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO) >= 0;
    }

    public static boolean automatic(BlockState s) {
        return supported(s) && !manual(s);
    }

    static boolean manual(BlockState s) {
        return s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || s.hasProperty(BlockStateProperties.BED_PART)
                || s.getBlock() instanceof SlabBlock && s.getValue(SlabBlock.TYPE) == SlabType.DOUBLE;
    }

    /** Preserve placement geometry. Growth, charge, contents, signal and other runtime state start fresh. */
    public static BlockState geometry(BlockState source) {
        BlockState result = source.getBlock().defaultBlockState();
        for (Property<?> key : source.getProperties()) {
            switch (key.getName()) {
                case "facing", "axis", "half", "rotation", "shape", "face", "hinge", "orientation", "horizontal_facing" ->
                        result = copy(result, source, key);
                case "part" -> {
                    if (key == BlockStateProperties.BED_PART) result = copy(result, source, key);
                }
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

    /** Streaming capture, legacy migration and the editor all write the same ordered sparse layout. */
    public static final class Builder {
        private final Map<BlockState, Integer> palette = new LinkedHashMap<>();
        private final Places.Writer writer = new Places.Writer();
        private final int w, h, d;

        public Builder(int w, int h, int d) {
            if (!fits(w, h, d)) throw new IllegalArgumentException("size");
            this.w = w;
            this.h = h;
            this.d = d;
        }

        public boolean add(int x, int y, int z, BlockState state) {
            if (state.isAir()) return true;
            if (writer.count >= BLOCKS || !supported(state)) return false;
            int key = palette.computeIfAbsent(geometry(state), ignored -> palette.size());
            if (key >= COLORS) return false;
            writer.add((y * d + z) * w + x, key);
            return true;
        }

        public Design finish(ResourceLocation id, String name) {
            if (palette.isEmpty()) return null;
            var states = List.copyOf(palette.keySet());
            String label = clean(name);
            if (label.isBlank()) label = clean(states.getFirst().getBlock().getName().getString());
            return new Design(id, label, w, h, d, writer.bytes(), states);
        }
    }

    public interface Visitor { void accept(int x, int y, int z, char symbol); }

    public void visit(Visitor visitor) {
        Places.Cursor cursor = new Places.Cursor(places);
        while (cursor.more()) {
            cursor.advance(width * height * depth, states.size());
            visitor.accept(cursor.at % width, cursor.at / width / depth, cursor.at / width % depth, symbol(cursor.key));
        }
    }

    public FrameGuide guide() {
        Map<Character, FrameGuide.Material> palette = new LinkedHashMap<>();
        for (int i = 0; i < states.size(); i++) {
            String block = BuiltInRegistries.BLOCK.getKey(states.get(i).getBlock()).toString();
            palette.put(symbol(i), new FrameGuide.Material(block, List.of(BlockMatcher.parse(block))));
        }
        String blank = " ".repeat(width);
        char[][] grid = new char[height * depth][];
        visit((x, y, z, key) -> {
            int row = y * depth + z;
            if (grid[row] == null) grid[row] = blank.toCharArray();
            grid[row][x] = key;
        });
        List<List<String>> layers = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            List<String> rows = new ArrayList<>();
            for (int z = 0; z < depth; z++) {
                char[] row = grid[y * depth + z];
                rows.add(row == null ? blank : new String(row));
            }
            layers.add(rows);
        }
        return new FrameGuide(id, name, DroneOrders.FIRST_ACT, false, true, layers, palette);
    }

    public CompoundTag page() {
        CompoundTag data = new CompoundTag();
        data.putIntArray("Size", new int[]{width, height, depth});
        data.putInt("Facing", Direction.NORTH.get2DDataValue());
        data.putByteArray("Places", places);
        ListTag palette = new ListTag();
        states.forEach(s -> palette.add(NbtUtils.writeBlockState(s)));
        data.put("Palette", palette);
        BlueprintInfo.set(data, name, "", List.of());
        return data;
    }

    /** Revalidate even decoded native codes. Never persist user-supplied settings, inventories or events. */
    public static Design checked(ResourceLocation id, String name, int w, int h, int d, byte[] data, List<BlockState> states) {
        if (!fits(w, h, d) || data.length == 0 || states.isEmpty() || states.size() > COLORS) return null;
        for (var state : states) if (!supported(state) || !geometry(state).equals(state)) return null;
        Places.Cursor c = new Places.Cursor(data);
        int count = 0;
        while (c.more()) {
            if (++count > BLOCKS) return null;
            c.advance(w * h * d, states.size());
        }
        String label = clean(name);
        if (label.isBlank()) label = clean(states.getFirst().getBlock().getName().getString());
        return new Design(id, label, w, h, d, data, List.copyOf(states));
    }

    public static Design fromPage(CompoundTag tag) {
        int[] size = tag.getIntArray("Size");
        if (size.length != 3 || tag.getIntArray("Rails").length != 0) return null;
        var states = new ArrayList<BlockState>();
        for (Tag t : tag.getList("Palette", Tag.TAG_COMPOUND)) {
            var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), (CompoundTag) t);
            if (!supported(state) || states.size() >= COLORS) return null;
            states.add(geometry(state));
        }
        return checked(fresh(), BlueprintInfo.label(tag), size[0], size[1], size[2], tag.getByteArray("Places"), states);
    }

    static Design legacy(CompoundTag data) {
        var id = ResourceLocation.tryParse(data.getString("Id"));
        int w = data.getInt("Width"), h = data.getInt("Height"), d = data.getInt("Depth");
        String cells = data.getString("Cells");
        if (id == null || !personal(id) || !fits(w, h, d) || cells.length() != w * h * d) return null;
        var palette = data.getList("Palette", Tag.TAG_COMPOUND);
        var builder = new Builder(w, h, d);
        for (int i = 0; i < cells.length(); i++) {
            if (cells.charAt(i) == ' ') continue;
            int key = LETTERS.indexOf(cells.charAt(i));
            if (key < 0 || key >= palette.size()) return null;
            var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palette.getCompound(key));
            if (state.isAir() || !builder.add(i % w, i / w / d, i / w % d, state)) return null;
        }
        return builder.finish(id, data.getString("Name"));
    }
}
