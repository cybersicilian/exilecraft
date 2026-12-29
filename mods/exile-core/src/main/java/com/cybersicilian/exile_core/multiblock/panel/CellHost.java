package com.cybersicilian.exile_core.multiblock.panel;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * A panel host on a block that has no block entity (#2589): another mod's plain block that is the hub of one of our
 * rooms (Chipped's carpenter's table, the carpenter's shop). Its panel state and its plate live in its chunk
 * ({@link BlockEntityHost#CELLS}), under the cell's packed position: saved with the chunk, synced to the clients that
 * have it, so the plate is drawn and clicked exactly as a block entity's ({@link BlockPlates}). The host is found again
 * by a {@link MachineHost.Resolver}; when the block goes, its entry stays until the next {@link #refreshPlate} there,
 * which takes it away ({@link #clear}).
 */
public abstract class CellHost implements MachineHost {
    private static final String DATA = "data", PLATE = "plate";

    protected final Level level;
    protected final BlockPos pos;

    protected CellHost(Level level, BlockPos pos) {
        this.level = level;
        this.pos = pos.immutable();
    }

    /**
     * Whether {@code state} is the main half of a block that may be two wide: Chipped's tables name their halves by a
     * {@code model} property, and the panel and plate stand on the {@code main} one; a block without it is whole.
     */
    public static boolean mainHalf(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p.getName().equals("model")) return valueName(state, p).equals("main");
        }
        return true;
    }

    private static <T extends Comparable<T>> String valueName(BlockState state, Property<T> p) { return p.getName(state.getValue(p)); }

    /** Where this host's plate stands, as an offset from its cell; none by default. */
    protected Optional<BlockPlates.Placing> plateAt() { return Optional.empty(); }

    @Override
    public Level level() { return level; }

    @Override
    public BlockPos controllerPos() { return pos; }

    /** The cell's panel state, made in its chunk's tag the first time it is asked for. */
    @Override
    public CompoundTag data() {
        CompoundTag entry = entry(chunk(), true);
        if (!entry.contains(DATA, Tag.TAG_COMPOUND)) entry.put(DATA, new CompoundTag());
        return entry.getCompound(DATA);
    }

    /** Saves the chunk and sends its cells to the clients that have it. */
    @Override
    public void changed() {
        LevelChunk chunk = chunk();
        chunk.setUnsaved(true);
        if (!level.isClientSide) chunk.syncData(BlockEntityHost.CELLS);
    }

    @Override
    public void refreshPlate() {
        LevelChunk chunk = chunk();
        Optional<BlockPlates.Placing> at = plateAt();
        CompoundTag entry = entry(chunk, at.isPresent());
        if (at.isEmpty()) {
            if (entry.contains(PLATE)) {
                entry.remove(PLATE);
                changed();
            }
            return;
        }
        CompoundTag now = at.get().plate(era(), gauges()).withLever(this).save();
        if (!now.equals(entry.get(PLATE))) {
            entry.put(PLATE, now);
            changed();
        }
    }

    /** Takes a cell's panel away (its block is gone). Server side. */
    public static void clear(LevelChunk chunk, BlockPos pos) {
        CompoundTag cells = chunk.getExistingDataOrNull(BlockEntityHost.CELLS);
        if (cells == null || !cells.contains(key(pos))) return;
        cells.remove(key(pos));
        chunk.setUnsaved(true);
        chunk.syncData(BlockEntityHost.CELLS);
    }

    /** The plate the host at {@code pos} shows, if one does (client or server; never creates the attachment). */
    static Optional<MachinePlates.Plate> plate(LevelChunk chunk, BlockPos pos) {
        CompoundTag cells = chunk.getExistingDataOrNull(BlockEntityHost.CELLS);
        if (cells == null || !cells.contains(key(pos), Tag.TAG_COMPOUND)) return Optional.empty();
        CompoundTag entry = cells.getCompound(key(pos));
        return entry.contains(PLATE, Tag.TAG_COMPOUND) ? Optional.of(MachinePlates.Plate.load(entry.getCompound(PLATE))) : Optional.empty();
    }

    /** Every plate a chunk's cells show, by cell. */
    static Map<BlockPos, MachinePlates.Plate> plates(LevelChunk chunk) {
        CompoundTag cells = chunk.getExistingDataOrNull(BlockEntityHost.CELLS);
        if (cells == null || cells.isEmpty()) return Map.of();
        Map<BlockPos, MachinePlates.Plate> out = new HashMap<>();
        for (String k : cells.getAllKeys()) {
            CompoundTag entry = cells.getCompound(k);
            if (!entry.contains(PLATE, Tag.TAG_COMPOUND)) continue;
            try {
                out.put(BlockPos.of(Long.parseLong(k)), MachinePlates.Plate.load(entry.getCompound(PLATE)));
            } catch (NumberFormatException ignored) {
                // not a cell's key: skip it
            }
        }
        return out;
    }

    /** The upgrade footprint and signal cells: the host's own cell. */
    @Override
    public List<BlockPos> footprint() { return List.of(pos); }

    private LevelChunk chunk() { return level.getChunkAt(pos); }

    private CompoundTag entry(LevelChunk chunk, boolean make) {
        CompoundTag cells = make ? chunk.getData(BlockEntityHost.CELLS) : chunk.getExistingDataOrNull(BlockEntityHost.CELLS);
        if (cells == null) return new CompoundTag();
        String k = key(pos);
        if (!cells.contains(k, Tag.TAG_COMPOUND)) {
            if (!make) return new CompoundTag();
            cells.put(k, new CompoundTag());
        }
        return cells.getCompound(k);
    }

    private static String key(BlockPos pos) { return Long.toString(pos.asLong()); }
}
