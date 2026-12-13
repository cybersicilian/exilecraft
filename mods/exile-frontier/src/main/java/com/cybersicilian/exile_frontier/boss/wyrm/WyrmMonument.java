package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Kiln's monument (docs/bosses/17-crucible-wyrm.md § The memorable moment, and its applied default: the set body
 * crumbles after 6,000 ticks; #3453): the dead Wyrm's body set as dark glass between its shelves, a causeway into the
 * sea the group walks home along. The Wyrm is gone by then, so the level keeps each monument's cells and the game time
 * it goes; when that comes the cells still of its glass crumble, a few a tick from the gate end in, so a refought
 * Wyrm meets a clean basin and is no glass quarry. Glass a player mined or replaced meanwhile is left alone.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class WyrmMonument extends SavedData {
    /** Ticks a monument stands, and how many of its cells crumble a tick once its time has come. */
    public static final int STANDS = 6000, A_TICK = 8;
    private static final String NAME = "exile_frontier_wyrm_monument";

    /** One set Wyrm: the cells still standing, and when they start to go. */
    private static final class Set {
        final List<BlockPos> cells;
        final long until;

        Set(List<BlockPos> cells, long until) {
            this.cells = cells;
            this.until = until;
        }
    }

    private final List<Set> sets = new ArrayList<>();

    private static WyrmMonument get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(WyrmMonument::new, WyrmMonument::load, null), NAME);
    }

    /** {@code cells} stand as a monument in {@code level} from now, for {@link #STANDS} ticks. */
    static void stand(ServerLevel level, Collection<BlockPos> cells) {
        if (cells.isEmpty()) return;
        WyrmMonument all = get(level);
        all.sets.add(new Set(new ArrayList<>(cells), level.getGameTime() + STANDS));
        all.setDirty();
    }

    /** How many monuments stand in {@code level} (for tests). */
    static int standing(ServerLevel level) {
        return get(level).sets.size();
    }

    private static boolean ours(BlockState state) {
        return state.is(Blocks.TINTED_GLASS) || state.is(WyrmBasin.SHELF);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 2 != 0) return;
        WyrmMonument all = level.getDataStorage().get(new SavedData.Factory<>(WyrmMonument::new, WyrmMonument::load, null), NAME);
        if (all == null || all.sets.isEmpty()) return;
        long now = level.getGameTime();
        for (Iterator<Set> it = all.sets.iterator(); it.hasNext();) {
            Set set = it.next();
            if (now < set.until) continue;
            for (int n = 0; n < A_TICK && !set.cells.isEmpty(); n++) {
                BlockPos pos = set.cells.remove(set.cells.size() - 1);
                if (!level.isLoaded(pos)) continue; // an unloaded cell is let go: its chunk keeps a shard of glass
                if (ours(level.getBlockState(pos))) level.destroyBlock(pos, false);
            }
            if (set.cells.isEmpty()) it.remove();
            all.setDirty();
        }
    }

    private static WyrmMonument load(CompoundTag tag, HolderLookup.Provider registries) {
        WyrmMonument all = new WyrmMonument();
        for (Tag t : tag.getList("Sets", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) t;
            List<BlockPos> cells = new ArrayList<>();
            for (long at : one.getLongArray("Cells")) cells.add(BlockPos.of(at));
            if (!cells.isEmpty()) all.sets.add(new Set(cells, one.getLong("Until")));
        }
        return all;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Set set : sets) {
            CompoundTag one = new CompoundTag();
            one.putLongArray("Cells", set.cells.stream().mapToLong(BlockPos::asLong).toArray());
            one.putLong("Until", set.until);
            list.add(one);
        }
        tag.put("Sets", list);
        return tag;
    }
}
