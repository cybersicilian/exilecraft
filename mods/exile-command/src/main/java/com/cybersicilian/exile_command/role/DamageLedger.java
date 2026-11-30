package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.ModList;

/**
 * The blocks mobs and explosions took out of a town, so menders can put them back: position, the state that stood
 * there and when it went. Players' own breaking is never recorded, and a player placing a block on a recorded spot
 * clears it. Not recorded: blocks with block entities (their contents are gone), air and fluids, and
 * {@code #exile_command:not_mended} (leaves, crops, plants, snow, fire). One per dimension, capped, oldest dropped.
 */
public final class DamageLedger extends SavedData {
    private static final String NAME = "exile_command_damage";
    public static final int CAP = 4096;
    public static final TagKey<Block> NOT_MENDED = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_command", "not_mended"));
    /** Ground that only silk touch picks up whole (grass, podzol, mycelium): a mender fills it with dirt, which greens. */
    public static final TagKey<Block> MENDED_WITH_DIRT = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_command", "mended_with_dirt"));

    public record Damage(BlockPos pos, BlockState state, long time) {
        /** The item a mender needs to put it back; AIR when the other half of something it already paid for. */
        public Item cost() {
            if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                    && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) return Items.AIR;
            if (state.is(MENDED_WITH_DIRT)) return Items.DIRT;
            return state.getBlock().asItem();
        }

        /** The state a mender sets: what stood there, or plain dirt where that was ground silk touch alone keeps. */
        public BlockState mended() {
            return state.is(MENDED_WITH_DIRT) ? net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState() : state;
        }
    }

    private final Map<Long, Damage> entries = new LinkedHashMap<>();

    public static DamageLedger get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(DamageLedger::new, DamageLedger::load, null), NAME);
    }

    /** Whether a block standing here now would be recorded if a mob or blast took it. */
    public static boolean worthMending(ServerLevel level, BlockPos pos, BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity() || s.is(NOT_MENDED)) return false;
        if (s.getBlock().asItem() == Items.AIR && !s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return false;
        return ModList.get().isLoaded("exile_commons") && CommonsRoles.inTown(level, pos);
    }

    /** Records what stands at {@code pos} before a mob or explosion removes it. */
    public void record(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!worthMending(level, pos, s)) return;
        long key = pos.asLong();
        if (entries.containsKey(key)) return; // the first state wins: a wall broken twice is still a wall
        entries.put(key, new Damage(pos.immutable(), s, level.getGameTime()));
        while (entries.size() > CAP) {
            Iterator<Long> it = entries.keySet().iterator();
            it.next();
            it.remove();
        }
        setDirty();
    }

    public java.util.Optional<Damage> at(BlockPos pos) {
        return java.util.Optional.ofNullable(entries.get(pos.asLong()));
    }

    public void clear(BlockPos pos) {
        if (entries.remove(pos.asLong()) != null) setDirty();
    }

    /** Waiting repairs within {@code radius} (horizontal) of {@code near}, nearest first. */
    public List<Damage> within(BlockPos near, int radius) {
        List<Damage> out = new ArrayList<>();
        long r2 = (long) radius * radius;
        for (Damage d : entries.values()) {
            long dx = d.pos.getX() - near.getX(), dz = d.pos.getZ() - near.getZ();
            if (dx * dx + dz * dz <= r2) out.add(d);
        }
        out.sort(Comparator.comparingDouble(d -> d.pos.distSqr(near)));
        return out;
    }

    /** What the stores around waiting repairs lack, by item id. */
    public Map<ResourceLocation, Integer> missing(ServerLevel level, BlockPos near, int radius) {
        Map<Item, Integer> need = new HashMap<>();
        for (Damage d : within(near, radius)) if (d.cost() != Items.AIR) need.merge(d.cost(), 1, Integer::sum);
        Map<ResourceLocation, Integer> out = new LinkedHashMap<>();
        if (need.isEmpty()) return out;
        Map<ResourceLocation, Long> stores = CoreStores.contents(level, near, radius);
        need.forEach((item, n) -> {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            long have = stores.getOrDefault(id, 0L);
            if (have < n) out.put(id, (int) (n - have));
        });
        return out;
    }

    public int size() {
        return entries.size();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Damage d : entries.values()) {
            CompoundTag c = new CompoundTag();
            c.putLong("pos", d.pos.asLong());
            c.put("state", NbtUtils.writeBlockState(d.state));
            c.putLong("time", d.time);
            list.add(c);
        }
        tag.put("entries", list);
        return tag;
    }

    private static DamageLedger load(CompoundTag tag, HolderLookup.Provider registries) {
        DamageLedger l = new DamageLedger();
        for (Tag t : tag.getList("entries", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            BlockPos pos = BlockPos.of(c.getLong("pos"));
            BlockState s = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), c.getCompound("state"));
            l.entries.put(pos.asLong(), new Damage(pos, s, c.getLong("time")));
        }
        return l;
    }
}
