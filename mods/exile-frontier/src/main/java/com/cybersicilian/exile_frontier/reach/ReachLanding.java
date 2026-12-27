package com.cybersicilian.exile_frontier.reach;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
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

    static BlockPos arrive(ServerLevel level) {
        level.getChunk(0, 0);
        ReachLanding data = level.getDataStorage().computeIfAbsent(FACTORY, NAME);
        if (data.anchor != null && within(level, data.anchor) && level.getBlockState(data.anchor).is(Blocks.LODESTONE))
            return data.anchor;
        // Adopt the legacy landing once. A higher lodestone added later cannot move a working marker.
        BlockPos at = null;
        for (int y = level.getMaxBuildHeight() - 1; y >= level.getMinBuildHeight(); y--) {
            BlockPos candidate = new BlockPos(0, y, 0);
            if (level.getBlockState(candidate).is(Blocks.LODESTONE)) {
                at = candidate;
                break;
            }
        }
        if (at == null) {
            at = new BlockPos(0, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0), 0);
            if (!within(level, at) || !level.getBlockState(at).canBeReplaced()
                    || !level.setBlockAndUpdate(at, Blocks.LODESTONE.defaultBlockState())) return null;
        }
        data.anchor = at;
        data.setDirty();
        return at;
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
