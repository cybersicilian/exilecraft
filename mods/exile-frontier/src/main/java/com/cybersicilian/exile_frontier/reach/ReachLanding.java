package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

/** One marker per dimension. Only a real crossing can load the origin or establish a landing. */
final class ReachLanding extends SavedData {
    private static final String NAME = "exile_frontier_reach_landing";
    private static final SavedData.Factory<ReachLanding> FACTORY =
            new SavedData.Factory<>(ReachLanding::new, ReachLanding::load, null);
    private static final String AT = "landing";
    private static final String IN = "reach";
    private BlockPos anchor;

    enum Return { PASS, HOME, HINT, RECOVER }

    record Arrival(BlockPos marker, BlockPos feet) {}

    private record Space(int radius, int height) {}
    private static final Space STANDARD = new Space(0, 2);

    static Arrival arrive(ServerLevel level) { return arrive(level, STANDARD); }

    static Arrival arrive(ServerLevel level, EntityDimensions standing) {
        return arrive(level, space(standing));
    }

    private static Space space(EntityDimensions standing) {
        // A centred traveller occupies adjacent cells as soon as the width exceeds one block.
        int radius = Math.max(0, (int) Math.ceil((standing.width() - 1.0) / 2.0));
        return new Space(radius, Math.max(2, (int) Math.ceil(standing.height())));
    }

    enum Inspection { READY, BLOCKED, UNLOADED }

    /** Inspect only an already loaded origin; never place or bind a marker. */
    static Inspection inspect(ServerLevel level, EntityDimensions standing) {
        // A ticket can be pending. Never start discovery until the full origin chunk is readable.
        if (!LoadedBlockGrid.ready(level, 0, 0)) return Inspection.UNLOADED;
        Space space = space(standing);
        ReachLanding data = level.getDataStorage().get(FACTORY, NAME);
        BlockPos at = data != null && data.anchor != null ? data.anchor : discover(level);
        if (at == null || !within(level, at) || !supported(level, at)) return Inspection.BLOCKED;
        if (!level.getBlockState(at).is(Blocks.LODESTONE) && !level.isEmptyBlock(at)) return Inspection.BLOCKED;
        // fits() already checks readiness before every read. A usable southeast pad is sufficient
        // even when another candidate straddles an unloaded boundary. Wider bodies cover the marker.
        if (arrivalCell(level, at, space) != null) return Inspection.READY;
        if (space.radius() == 1 && (!LoadedBlockGrid.ready(level, -1, 2)
                || !LoadedBlockGrid.ready(level, 2, -1))) return Inspection.UNLOADED;
        return Inspection.BLOCKED;
    }

    private static Arrival arrive(ServerLevel level, Space space) {
        level.getChunk(0, 0);
        ReachLanding data = level.getDataStorage().computeIfAbsent(FACTORY, NAME);
        // Resolve a legacy column only once. A lost marker keeps its address.
        BlockPos at = data.anchor != null ? data.anchor : discover(level);
        if (at == null || !within(level, at) || !supported(level, at)) return null;
        BlockPos feet = arrivalCell(level, at, space);
        if (feet == null) return null;
        if (!level.getBlockState(at).is(Blocks.LODESTONE)) {
            // Never overwrite a build or let another player move the destination.
            if (!level.isEmptyBlock(at) || !level.setBlockAndUpdate(at, Blocks.LODESTONE.defaultBlockState())
                    || !level.getBlockState(at).is(Blocks.LODESTONE) || !fits(level, at, feet, space)) return null;
        }
        if (data.anchor == null) {
            data.anchor = at;
            data.setDirty();
        }
        return new Arrival(at, feet);
    }

    private static BlockPos discover(ServerLevel level) {
        BlockPos found = null;
        boolean occupied = false;
        for (int y = level.getMinBuildHeight() + 1; y < level.getMaxBuildHeight(); y++) {
            BlockPos at = new BlockPos(0, y, 0);
            if (!level.getBlockState(at).is(Blocks.LODESTONE)) continue;
            occupied = true;
            if (!supported(level, at) || arrivalCell(level, at, STANDARD) == null) continue;
            if (found != null) return null; // A visitor must never have to guess which platform is real.
            found = at;
        }
        if (occupied) return found;
        return new BlockPos(0, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0), 0);
    }

    private static boolean supported(ServerLevel level, BlockPos pos) {
        BlockPos floor = pos.below();
        if (!level.getWorldBorder().isWithinBounds(pos) || !LoadedBlockGrid.ready(level, floor)) return false;
        var state = level.getBlockState(floor);
        return state.isFaceSturdy(level, floor, Direction.UP) && !ReturnFooting.hazardous(state);
    }

    static boolean clear(ServerLevel level, BlockPos pos) {
        return clear(level, pos, STANDARD.height());
    }

    private static boolean clear(ServerLevel level, BlockPos pos, int height) {
        if (!supported(level, pos) || height > level.getMaxBuildHeight() - pos.getY()) return false;
        for (int i = 0; i < height; i++) {
            BlockPos cell = pos.above(i);
            if (!LoadedBlockGrid.ready(level, cell) || !level.isEmptyBlock(cell)) return false;
        }
        return true;
    }

    private static boolean fits(ServerLevel level, BlockPos at, BlockPos feet, Space space) {
        int r = space.radius();
        // Account for the marker even when this is the very first visit and it has yet to be placed.
        if (Math.abs(feet.getX() - at.getX()) <= r && Math.abs(feet.getZ() - at.getZ()) <= r) return false;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (!clear(level, feet.offset(x, 0, z), space.height())) return false;
            }
        }
        return true;
    }

    private static BlockPos arrivalCell(ServerLevel level, BlockPos at, Space space) {
        for (BlockPos pos : new BlockPos[]{at.south(2), at.south(), at.east(), at.east().south(), at.east(2)}) {
            if (fits(level, at, pos, space)) return pos;
        }
        // A wider traveller can use a fully loaded square without crossing either chunk boundary.
        BlockPos pad = at.east(2).south(2);
        return space.radius() > 0 && fits(level, at, pad, space) ? pad : null;
    }

    static void stamp(CompoundTag trip, ServerLevel level, BlockPos at) {
        trip.putString(IN, level.dimension().location().toString());
        trip.putLong(AT, at.asLong());
    }

    private static boolean within(ServerLevel level, BlockPos at) {
        return at.getX() == 0 && at.getZ() == 0
                && at.getY() >= level.getMinBuildHeight() && at.getY() < level.getMaxBuildHeight();
    }

    /** No search, placement or chunk ticket on use. Replacing a lost marker takes an explicit gesture. */
    static Return use(ServerLevel level, CompoundTag trip, BlockPos at, boolean deliberate) {
        if (!within(level, at) || !level.hasChunkAt(at) || !level.getBlockState(at).is(Blocks.LODESTONE))
            return Return.PASS;
        if (trip.contains(IN, Tag.TAG_STRING)
                && !level.dimension().location().toString().equals(trip.getString(IN))) return Return.PASS;
        if (trip.contains(IN, Tag.TAG_STRING) && trip.contains(AT, Tag.TAG_LONG)) {
            BlockPos saved = BlockPos.of(trip.getLong(AT));
            if (saved.equals(at)) return Return.HOME;
            // Both are on the same loaded column. The original still wins over a stacked decoy.
            if (within(level, saved) && level.getBlockState(saved).is(Blocks.LODESTONE)) return Return.PASS;
        }
        // A legacy traveller has no personal stamp. Never let a stacked replacement override
        // a known marker while it stands. Both positions share the already loaded origin chunk.
        ReachLanding data = level.getDataStorage().get(FACTORY, NAME);
        if (data != null && data.anchor != null && !at.equals(data.anchor) && within(level, data.anchor)
                && level.getBlockState(data.anchor).is(Blocks.LODESTONE)) return Return.PASS;
        return deliberate ? Return.RECOVER : Return.HINT;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (anchor != null) tag.putLong(AT, anchor.asLong());
        return tag;
    }

    private static ReachLanding load(CompoundTag tag, HolderLookup.Provider registries) {
        ReachLanding data = new ReachLanding();
        if (tag.contains(AT, Tag.TAG_LONG)) data.anchor = BlockPos.of(tag.getLong(AT));
        return data;
    }
}
