package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile_command.compat.CoreStores;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Spots in a town waiting for a block, each with the state that goes there, which menders fill from the town's stores:
 * what mobs, blasts and fire took out ({@link DamageLedger}) and what a commander planned from the post
 * ({@link PlanBook}). Nothing is ever set without its block taken from the stores. One book of each per dimension,
 * capped, oldest dropped.
 */
public abstract class GapBook extends SavedData {
    /**
     * How far round a gap's cell menders look for the block to fill it: as far as a town counts its stores from its hall
     * when it picks what to raise ({@code TownGrowth.STORES}), so it does not start a building its builders can't supply.
     */
    public static final int STORES = 64;
    /** Ground that only silk touch picks up whole (grass, podzol, mycelium): a mender fills it with dirt, which greens. */
    public static final TagKey<Block> MENDED_WITH_DIRT = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_command", "mended_with_dirt"));

    /** One spot: where, the state that goes there, and the game time it was written down. */
    public record Gap(BlockPos pos, BlockState state, long time) {
        /**
         * The item a mender needs to fill it, as plain goods ({@link PlainGoods}); AIR when the other half of something it
         * already paid for (a door's top, a bed's head), and for ground and growth nobody builds with
         * ({@link DamageLedger#NOT_MENDED}: a trodden path, farmland, leaves, flowers), which a town never asks for.
         */
        public Item cost() {
            if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                    && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) return Items.AIR;
            if (state.hasProperty(BlockStateProperties.BED_PART)
                    && state.getValue(BlockStateProperties.BED_PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD) return Items.AIR;
            if (state.is(MENDED_WITH_DIRT)) return Items.DIRT;
            return state.is(DamageLedger.NOT_MENDED) ? Items.AIR : PlainGoods.of(state.getBlock());
        }

        /** The state a mender sets: the one written down, or plain dirt where that was ground silk touch alone keeps. */
        public BlockState mended() {
            return state.is(MENDED_WITH_DIRT) ? Blocks.DIRT.defaultBlockState() : state;
        }
    }

    private final Map<Long, Gap> entries = new LinkedHashMap<>();
    private final int cap;

    protected GapBook(int cap) {
        this.cap = cap;
    }

    /** Writes a gap down unless its spot already has one (the first state wins); drops the oldest past the cap. */
    protected boolean put(Gap gap) {
        long key = gap.pos().asLong();
        if (entries.containsKey(key)) return false;
        entries.put(key, gap);
        while (entries.size() > cap) {
            Iterator<Long> it = entries.keySet().iterator();
            it.next();
            it.remove();
        }
        setDirty();
        return true;
    }

    public Optional<Gap> at(BlockPos pos) {
        return Optional.ofNullable(entries.get(pos.asLong()));
    }

    public void clear(BlockPos pos) {
        if (entries.remove(pos.asLong()) != null) setDirty();
    }

    /** Gaps within {@code radius} (horizontal) of {@code near}, nearest first. */
    public List<Gap> within(BlockPos near, int radius) {
        List<Gap> out = new ArrayList<>();
        long r2 = (long) radius * radius;
        for (Gap d : entries.values()) {
            long dx = d.pos().getX() - near.getX(), dz = d.pos().getZ() - near.getZ();
            if (dx * dx + dz * dz <= r2) out.add(d);
        }
        out.sort(Comparator.comparingDouble(d -> d.pos().distSqr(near)));
        return out;
    }

    public int size() {
        return entries.size();
    }

    /**
     * Where a mender looks for a gap's block: the stores within {@link #STORES} of the centre of the gap's 8-block
     * cell. The panel scans one box per cell ({@link #lacking}) and menders search the same box, so what the panel says
     * is lacking is what menders can't reach (#899).
     */
    public static BlockPos storesCentre(BlockPos gap) {
        return new BlockPos((gap.getX() & ~7) + 4, (gap.getY() & ~7) + 4, (gap.getZ() & ~7) + 4);
    }

    /** What the stores menders can reach from this book's gaps within {@code radius} of {@code near} lack, by item id. */
    public Map<ResourceLocation, Integer> missing(ServerLevel level, BlockPos near, int radius) {
        return lacking(level, within(near, radius));
    }

    /**
     * What the stores menders can reach from {@code gaps} lack, by item id: each cell's needs against its own box
     * ({@link #storesCentre}). A store two cells share counts for both, so it can show less lacking than menders will
     * find once one cell has emptied it.
     */
    public static Map<ResourceLocation, Integer> lacking(ServerLevel level, Collection<Gap> gaps) {
        Map<BlockPos, Map<Item, Integer>> needs = new LinkedHashMap<>();
        for (Gap d : gaps) {
            if (d.cost() != Items.AIR) needs.computeIfAbsent(storesCentre(d.pos()), k -> new HashMap<>()).merge(d.cost(), 1, Integer::sum);
        }
        Map<ResourceLocation, Integer> out = new LinkedHashMap<>();
        needs.forEach((centre, need) -> {
            Map<ResourceLocation, Long> stores = CoreStores.contents(level, centre, STORES);
            need.forEach((item, n) -> {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                long have = stores.getOrDefault(id, 0L);
                if (have < n) out.merge(id, (int) (n - have), Integer::sum);
            });
        });
        return out;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Gap d : entries.values()) {
            CompoundTag c = new CompoundTag();
            c.putLong("pos", d.pos().asLong());
            c.put("state", NbtUtils.writeBlockState(d.state()));
            c.putLong("time", d.time());
            list.add(c);
        }
        tag.put("entries", list);
        return tag;
    }

    /** Reads saved gaps into a new, empty book. */
    protected static <B extends GapBook> B read(B into, CompoundTag tag, HolderLookup.Provider registries) {
        for (Tag t : tag.getList("entries", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            BlockPos pos = BlockPos.of(c.getLong("pos"));
            BlockState s = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), c.getCompound("state"));
            ((GapBook) into).entries.put(pos.asLong(), new Gap(pos, s, c.getLong("time")));
        }
        return into;
    }
}
