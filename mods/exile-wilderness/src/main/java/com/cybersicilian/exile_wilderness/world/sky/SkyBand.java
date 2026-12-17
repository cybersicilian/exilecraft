package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The band the overworld and the Welkin both hold ({@link Welkin#FLOOR} to {@link Welkin#OVERWORLD_TOP}) is one place
 * (docs/welkin.md, "The shared band"): a block placed or broken there in one world is placed or broken in the other,
 * so whatever a player stands on, climbs or bridges with is still there when they cross.
 *
 * <p><b>One rule.</b> When a cell changes from A to B on one side, the other side's cell becomes B if it was A. Cells
 * the two worlds disagree on are left alone, so nothing a player built is ever overwritten. A mirrored pair is one
 * block: breaking either side drops once and takes both, and so do pistons and explosions, so nothing is doubled.
 *
 * <p><b>What has no copy</b> ({@link #image}): anything that holds or does something by itself (block entities, liquids,
 * portals, fire, redstone's sources and pistons, falling blocks, {@code #exile_wilderness:stays_on_its_side}). The far
 * side sees air there, and {@link SkyCrossing#pad} covers a player who crosses standing on one.
 *
 * <p>Changes are gathered as chunks take them ({@link #changed}) and settled at the end of the tick, before anyone
 * crosses. One whose far chunk isn't loaded waits, saved with its world, until that chunk loads.
 */
public final class SkyBand extends SavedData {
    public static final TagKey<Block> STAYS = TagKey.create(Registries.BLOCK, ExileWilderness.id("stays_on_its_side"));
    private static final String NAME = "exile_wilderness_sky_band";
    private static final SavedData.Factory<SkyBand> FACTORY = new SavedData.Factory<>(SkyBand::new, SkyBand::load, null);
    /** Far-side writes: shown to clients, but no neighbour reacts and nothing drops. The near side already did that. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int RETRY_EVERY = 10;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    /** What each cell changed this tick held before, by world. Server thread only. */
    private static final Map<ServerLevel, Map<BlockPos, BlockState>> CHANGED = new LinkedHashMap<>();
    /** The cell being written on the far side: its own change is the mirror's, not news. */
    private static @Nullable ServerLevel writing;
    private static @Nullable BlockPos writingAt;

    /** A cell's change: what the far side must still hold to take it, and what it becomes. */
    private record Change(BlockState was, BlockState now) {
    }

    /** This world's changes whose far chunk wasn't loaded, by chunk. */
    private final Map<Long, Map<BlockPos, Change>> waiting = new HashMap<>();

    /** Whether this height lies in the band both worlds hold. */
    static boolean holds(int y) {
        return y >= Welkin.FLOOR && y < Welkin.OVERWORLD_TOP;
    }

    /** A loaded chunk's cell changed (every placed, broken, pushed or blown-up block: {@code mixin/SkyBandMixin}). */
    public static void changed(Level at, BlockPos pos, BlockState was) {
        if (!holds(pos.getY()) || !(at instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD && level.dimension() != Welkin.LEVEL
                || !level.getServer().isSameThread() || level == writing && pos.equals(writingAt)) {
            return;
        }
        CHANGED.computeIfAbsent(level, l -> new LinkedHashMap<>()).putIfAbsent(pos.immutable(), was);
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        settleChanges();
        if (event.getServer().getTickCount() % RETRY_EVERY == 0) {
            retry(event.getServer().overworld());
            retry(event.getServer().getLevel(Welkin.LEVEL));
        }
    }

    static void onServerStopped() {
        CHANGED.clear();
        writing = null;
        writingAt = null;
    }

    /** Takes this tick's changes to the far side, or leaves them waiting for its chunk. */
    static void settleChanges() {
        if (CHANGED.isEmpty()) {
            return;
        }
        Map<ServerLevel, Map<BlockPos, BlockState>> changes = new LinkedHashMap<>(CHANGED);
        CHANGED.clear();
        changes.forEach((from, cells) -> {
            ServerLevel to = far(from);
            if (to == null) {
                return;
            }
            cells.forEach((pos, before) -> {
                Change change = new Change(image(before), image(from.getBlockState(pos)));
                // Ships' blocks are kept in plots far outside the border: they are not in the band.
                if (change.was() == change.now() || !from.getWorldBorder().isWithinBounds(pos)) {
                    return;
                }
                SkyBand band = of(from);
                long chunk = ChunkPos.asLong(pos);
                if (!band.waiting.containsKey(chunk) && loaded(to, chunk)) {
                    write(to, pos, change);
                } else {
                    band.hold(chunk, pos, change);
                }
            });
        });
    }

    /** Before something crosses at {@code pos}: the far side round it has everything built on this one. */
    static void settle(ServerLevel from, ServerLevel to, BlockPos pos) {
        settleChanges();
        SkyBand band = of(from);
        if (band.waiting.isEmpty()) {
            return;
        }
        ChunkPos at = new ChunkPos(pos);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                long chunk = ChunkPos.asLong(at.x + dx, at.z + dz);
                if (band.waiting.containsKey(chunk)) {
                    to.getChunk(at.x + dx, at.z + dz);
                    band.release(to, chunk);
                }
            }
        }
    }

    private static void retry(@Nullable ServerLevel from) {
        ServerLevel to = from == null ? null : far(from);
        if (to == null) {
            return;
        }
        SkyBand band = of(from);
        if (band.waiting.isEmpty()) {
            return;
        }
        for (long chunk : band.waiting.keySet().stream().filter(c -> loaded(to, c)).toList()) {
            band.release(to, chunk);
        }
    }

    private void hold(long chunk, BlockPos pos, Change change) {
        Map<BlockPos, Change> cells = waiting.computeIfAbsent(chunk, c -> new LinkedHashMap<>());
        Change first = cells.get(pos);
        Change whole = first == null ? change : new Change(first.was(), change.now());
        if (whole.was() == whole.now()) {
            cells.remove(pos);
        } else {
            cells.put(pos, whole);
        }
        if (cells.isEmpty()) {
            waiting.remove(chunk);
        }
        setDirty();
    }

    private void release(ServerLevel to, long chunk) {
        Map<BlockPos, Change> cells = waiting.remove(chunk);
        if (cells != null) {
            cells.forEach((pos, change) -> write(to, pos, change));
            setDirty();
        }
    }

    /** The one rule: the far cell takes the change only if it still holds what this side held. */
    private static void write(ServerLevel to, BlockPos pos, Change change) {
        BlockState there = to.getBlockState(pos);
        boolean agreed = there == change.was() || change.was().isAir() && (there.isAir() || there.getBlock() instanceof LiquidBlock);
        if (!agreed) {
            return;
        }
        writing = to;
        writingAt = pos;
        try {
            to.setBlock(pos, change.now(), QUIETLY);
        } finally {
            writing = null;
            writingAt = null;
        }
    }

    /** What a block looks like from the other world: itself, or air where it has no copy. */
    static BlockState image(BlockState state) {
        Block block = state.getBlock();
        boolean stays = state.isAir() || state.hasBlockEntity() || state.isSignalSource() || block instanceof LiquidBlock
                || block instanceof Portal || block instanceof BaseFireBlock || block instanceof PistonBaseBlock
                || block instanceof FallingBlock || state.is(STAYS);
        return stays ? AIR : state;
    }

    private static @Nullable ServerLevel far(ServerLevel from) {
        return from.getServer().getLevel(from.dimension() == Welkin.LEVEL ? Level.OVERWORLD : Welkin.LEVEL);
    }

    private static boolean loaded(ServerLevel level, long chunk) {
        return level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)) != null;
    }

    private static SkyBand of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag cells = new ListTag();
        for (Map<BlockPos, Change> chunk : waiting.values()) {
            chunk.forEach((pos, change) -> {
                CompoundTag cell = new CompoundTag();
                cell.putLong("pos", pos.asLong());
                cell.put("was", NbtUtils.writeBlockState(change.was()));
                cell.put("now", NbtUtils.writeBlockState(change.now()));
                cells.add(cell);
            });
        }
        tag.put("waiting", cells);
        return tag;
    }

    private static SkyBand load(CompoundTag tag, HolderLookup.Provider registries) {
        SkyBand band = new SkyBand();
        HolderGetter<Block> blocks = registries.lookupOrThrow(Registries.BLOCK);
        for (Tag t : tag.getList("waiting", Tag.TAG_COMPOUND)) {
            CompoundTag cell = (CompoundTag) t;
            BlockPos pos = BlockPos.of(cell.getLong("pos"));
            band.waiting.computeIfAbsent(ChunkPos.asLong(pos), c -> new LinkedHashMap<>()).put(pos,
                    new Change(NbtUtils.readBlockState(blocks, cell.getCompound("was")),
                            NbtUtils.readBlockState(blocks, cell.getCompound("now"))));
        }
        return band;
    }
}
