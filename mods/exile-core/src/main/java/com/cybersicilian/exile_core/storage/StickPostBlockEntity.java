package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * A stick post: the ropes tied to it (at most two, each also recorded on the post at its other end), and, on the
 * corner post that owns a stockpile (its north-west corner), a copy of the stockpile's ground, live height and tally
 * for the client to draw the floor and the slate. {@link StockpileData} and the blocks themselves are the record.
 */
@KeepsState.Exempt("A post is a planted stick: breaking it gives the stick back and drops its ropes' cordage, and the stockpile copy is a client mirror of StockpileData.")
public final class StickPostBlockEntity extends BlockEntity {
    /** A rope to another post, what it cost, and in what, so cutting it gives the same cordage back. */
    public record Rope(BlockPos to, int cost, Item cordage) {}

    /** One line of the slate: a kind of block and how many are stored. */
    public record TallyLine(Item item, int count) {}

    public static final int MAX_ROPES = 2, SLATE_LINES = 3;

    private final List<Rope> ropes = new ArrayList<>();
    // The owning corner's copy of its stockpile (none when owner is false).
    private boolean owner;
    private int minX, minZ, maxX, maxZ, height;
    private int used, capacity, kinds;
    private List<TallyLine> lines = List.of();

    public StickPostBlockEntity(BlockPos pos, BlockState state) {
        super(StockpileRegistry.STICK_POST_BE.get(), pos, state);
    }

    public List<Rope> ropes() { return List.copyOf(ropes); }

    @Nullable
    public Rope ropeTo(BlockPos other) {
        for (Rope r : ropes) if (r.to().equals(other)) return r;
        return null;
    }

    void addRope(Rope r) {
        ropes.add(r);
        changed();
    }

    @Nullable
    Rope removeRope(BlockPos other) {
        Rope r = ropeTo(other);
        if (r != null) {
            ropes.remove(r);
            changed();
        }
        return r;
    }

    /** Whether this post carries its stockpile's slate and floor. */
    public boolean owner() { return owner; }

    public int height() { return height; }

    public int used() { return used; }

    public int capacity() { return capacity; }

    public int kinds() { return kinds; }

    public List<TallyLine> lines() { return lines; }

    /** The stockpile's ground in world space (cells, from the floor up its live height), or null when not the owner. */
    @Nullable
    public AABB ground() {
        if (!owner) return null;
        int y = worldPosition.getY();
        return new AABB(minX, y, minZ, maxX + 1, y + Math.max(1, height), maxZ + 1);
    }

    /** The watcher's re-measure, on the owning corner. Sends an update only when something changed. */
    void sync(Stockpiles.Area a, int used, int capacity, int kinds, List<TallyLine> lines) {
        List<TallyLine> top = lines.size() > SLATE_LINES ? List.copyOf(lines.subList(0, SLATE_LINES)) : List.copyOf(lines);
        if (owner && a.minX() == minX && a.minZ() == minZ && a.maxX() == maxX && a.maxZ() == maxZ && a.height() == height
                && used == this.used && capacity == this.capacity && kinds == this.kinds && top.equals(this.lines)) return;
        owner = true;
        minX = a.minX();
        minZ = a.minZ();
        maxX = a.maxX();
        maxZ = a.maxZ();
        height = a.height();
        this.used = used;
        this.capacity = capacity;
        this.kinds = kinds;
        this.lines = top;
        changed();
    }

    /** The stockpile is gone: no more slate or floor. */
    void clearStockpile() {
        if (!owner) return;
        owner = false;
        used = capacity = kinds = height = 0;
        lines = List.of();
        changed();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        // Blocks may have changed while this chunk was unloaded; re-measure once it is back.
        if (owner && level instanceof net.minecraft.server.level.ServerLevel sl) StockpileWatcher.schedule(sl, worldPosition);
        StockpileMirror.loaded(this);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (Rope r : ropes) {
            CompoundTag t = new CompoundTag();
            t.putLong("to", r.to().asLong());
            t.putInt("cost", r.cost());
            t.putString("item", BuiltInRegistries.ITEM.getKey(r.cordage()).toString());
            list.add(t);
        }
        tag.put("ropes", list);
        if (owner) {
            tag.putIntArray("stockpile", new int[] {minX, minZ, maxX, maxZ, height});
            tag.putInt("tally_used", used);
            tag.putInt("tally_capacity", capacity);
            tag.putInt("tally_kinds", kinds);
            ListTag tl = new ListTag();
            for (TallyLine l : lines) {
                CompoundTag t = new CompoundTag();
                t.putString("id", BuiltInRegistries.ITEM.getKey(l.item()).toString());
                t.putInt("n", l.count());
                tl.add(t);
            }
            tag.put("tally", tl);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ropes.clear();
        ListTag list = tag.getList("ropes", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size() && ropes.size() < MAX_ROPES; i++) {
            CompoundTag t = list.getCompound(i);
            ropes.add(new Rope(BlockPos.of(t.getLong("to")), Math.max(0, t.getInt("cost")), item(t.getString("item"))));
        }
        int[] s = tag.getIntArray("stockpile");
        owner = s.length == 5;
        if (owner) {
            minX = s[0];
            minZ = s[1];
            maxX = s[2];
            maxZ = s[3];
            height = s[4];
        }
        used = tag.getInt("tally_used");
        capacity = tag.getInt("tally_capacity");
        kinds = tag.getInt("tally_kinds");
        List<TallyLine> read = new ArrayList<>();
        ListTag tl = tag.getList("tally", Tag.TAG_COMPOUND);
        for (int i = 0; i < tl.size() && read.size() < SLATE_LINES; i++) {
            CompoundTag t = tl.getCompound(i);
            Item it = item(t.getString("id"));
            if (it != Items.AIR) read.add(new TallyLine(it, t.getInt("n")));
        }
        lines = List.copyOf(read);
    }

    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Items.AIR : BuiltInRegistries.ITEM.get(rl);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        StockpileMirror.unloaded(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        StockpileMirror.unloaded(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
