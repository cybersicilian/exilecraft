package com.jamming_dino.jd_resource_nodes.world;

import com.jamming_dino.jd_resource_nodes.strain.Purity;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every node a level has loaded, by position, with what it yields and its purity: one per dimension, saved with it.
 * A node's block entity adds itself when it loads (so nodes are known once their chunk has been loaded, and stay known
 * while it is unloaded) and removes itself when it leaves the world other than by unloading. Readers go through
 * {@link com.jamming_dino.jd_resource_nodes.api.NodeFinder}, which also drops entries a loaded chunk no longer holds.
 * Nothing here loads or scans a chunk. Friendsgiving fork (FORK.md, change 9).
 */
public final class NodeIndex extends SavedData {
    private static final String DATA_ID = "jd_resource_nodes_index";

    public record Entry(ResourceLocation item, Purity purity) {}

    private final Long2ObjectOpenHashMap<Entry> nodes = new Long2ObjectOpenHashMap<>();

    public static NodeIndex get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(NodeIndex::new, NodeIndex::load), DATA_ID);
    }

    public void put(BlockPos pos, Entry entry) {
        if (!entry.equals(nodes.put(pos.asLong(), entry))) setDirty();
    }

    public void remove(BlockPos pos) {
        if (nodes.remove(pos.asLong()) != null) setDirty();
    }

    /** Packed positions to entries; read only (change through {@link #put} and {@link #remove}). */
    public Long2ObjectMap<Entry> entries() {
        return Long2ObjectMaps.unmodifiable(nodes);
    }

    private static NodeIndex load(CompoundTag tag, HolderLookup.Provider provider) {
        NodeIndex index = new NodeIndex();
        ListTag list = tag.getList("Nodes", Tag.TAG_COMPOUND);
        Purity[] purities = Purity.values();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag n = list.getCompound(i);
            ResourceLocation item = ResourceLocation.tryParse(n.getString("Item"));
            int purity = n.getByte("Purity");
            if (item != null && purity >= 0 && purity < purities.length) {
                index.nodes.put(n.getLong("Pos"), new Entry(item, purities[purity]));
            }
        }
        return index;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Long2ObjectMap.Entry<Entry> e : nodes.long2ObjectEntrySet()) {
            CompoundTag n = new CompoundTag();
            n.putLong("Pos", e.getLongKey());
            n.putString("Item", e.getValue().item().toString());
            n.putByte("Purity", (byte) e.getValue().purity().ordinal());
            list.add(n);
        }
        tag.put("Nodes", list);
        return tag;
    }
}
