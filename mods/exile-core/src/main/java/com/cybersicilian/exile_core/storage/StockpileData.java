package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Stockpiles;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every stockpile in one dimension, saved with the level ({@code data/exile_core_stockpiles.dat}). Each keeps its
 * live height ({@code h}, re-measured by {@link StockpileWatcher}) and the cap it may grow back to ({@code cap}, the
 * marker's Construction allowance). Saves from before the cap existed read their height as the cap.
 */
public final class StockpileData extends SavedData {
    private static final String NAME = "exile_core_stockpiles";
    private static final Factory<StockpileData> FACTORY = new Factory<>(StockpileData::new, StockpileData::load);

    private final List<Stockpiles.Area> areas = new ArrayList<>();
    private final Map<Long, Stockpiles.Area> byStake = new HashMap<>();
    /** The height cap per stockpile, keyed by its first stake. */
    private final Map<Long, Integer> caps = new HashMap<>();
    /** Stockpiles a multiblock owns (a storehouse), keyed by its controller: how many of one block a cell holds. */
    private final Map<Long, Integer> fixedPerCell = new HashMap<>();
    /** Player UUID that roped a stockpile, if any; null for town yards and storehouses. */
    private final Map<Long, java.util.UUID> owners = new HashMap<>();

    public static StockpileData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public static Pos pos(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }

    public static BlockPos block(Pos p) { return new BlockPos(p.x(), p.y(), p.z()); }

    public List<Stockpiles.Area> all() { return List.copyOf(areas); }

    /** The live list, read-only, for the block-update path (no copy per update). */
    List<Stockpiles.Area> view() { return Collections.unmodifiableList(areas); }

    /** Stockpiles by the chunks their ground overlaps, built on first use after a change (#2261: block updates ask). */
    private Map<Long, List<Stockpiles.Area>> byChunk;

    /** The stockpiles whose ground overlaps the chunk holding block column (x, z); empty for most of the world. */
    List<Stockpiles.Area> near(int x, int z) {
        if (areas.isEmpty()) return List.of();
        if (byChunk == null) {
            Map<Long, List<Stockpiles.Area>> index = new HashMap<>();
            for (Stockpiles.Area a : areas) {
                for (int cx = a.minX() >> 4; cx <= a.maxX() >> 4; cx++) {
                    for (int cz = a.minZ() >> 4; cz <= a.maxZ() >> 4; cz++) {
                        index.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(cx, cz), k -> new ArrayList<>(1)).add(a);
                    }
                }
            }
            byChunk = index;
        }
        return byChunk.getOrDefault(net.minecraft.world.level.ChunkPos.asLong(x >> 4, z >> 4), List.of());
    }

    private static long key(Stockpiles.Area a) { return block(a.stakeA()).asLong(); }

    /** How high this stockpile may grow when nothing is overhead. */
    public int cap(Stockpiles.Area a) { return caps.getOrDefault(key(a), a.height()); }

    /** How many of one block a cell of this stockpile holds: a storehouse's own density, else the table's {@code per_cell}. */
    public int perCell(Stockpiles.Area a) { return fixedPerCell.getOrDefault(key(a), StockpileSizeTable.INSTANCE.perCell()); }

    /** Whether a multiblock (not posts and rope) owns this stockpile; its footprint is saved as it is. */
    public boolean isFixed(Stockpiles.Area a) { return fixedPerCell.containsKey(key(a)); }

    /** Assigns or clears the player owner of {@code area}. */
    public void setOwner(Stockpiles.Area area, @Nullable java.util.UUID owner) {
        if (owner == null) owners.remove(key(area));
        else owners.put(key(area), owner);
        setDirty();
    }

    /** Player UUID owning {@code area}, or null when unowned (e.g. a town's roped yard). */
    @Nullable
    public java.util.UUID owner(Stockpiles.Area area) {
        return owners.get(key(area));
    }

    /**
     * Registers (or re-registers) the stockpile a formed multiblock makes of its floor. {@code controller} stands in for
     * both stakes: it owns the stockpile and is outside its footprint. {@code cap} is the most layers it may hold.
     */
    public Stockpiles.Area addFixed(BlockPos controller, int minX, int minZ, int maxX, int maxZ, int y, int cap, int perCell) {
        removeByStake(controller);
        Pos c = pos(controller);
        Stockpiles.Area area = new Stockpiles.Area(minX, minZ, maxX, maxZ, y, Math.max(1, cap), c, c);
        add(area, cap);
        fixedPerCell.put(key(area), Math.max(1, perCell));
        return area;
    }

    @Nullable
    public Stockpiles.Area byStake(BlockPos stake) { return byStake.get(stake.asLong()); }

    /** The stockpile with a corner post (or, for the old form, a stake) at {@code p}, or null. */
    @Nullable
    public Stockpiles.Area byCorner(BlockPos p) {
        Stockpiles.Area hit = byStake(p);
        if (hit != null) return hit;
        for (Stockpiles.Area a : areas) {
            if (a.stakesOutside() && p.getY() == a.y() && (p.getX() == a.minX() - 1 || p.getX() == a.maxX() + 1)
                    && (p.getZ() == a.minZ() - 1 || p.getZ() == a.maxZ() + 1)) return a;
        }
        return null;
    }

    /** The four corner posts of a stockpile with posts outside: (min, min), (max, min), (max, max), (min, max). */
    public static java.util.List<BlockPos> corners(Stockpiles.Area a) {
        int x0 = a.minX() - 1, x1 = a.maxX() + 1, z0 = a.minZ() - 1, z1 = a.maxZ() + 1;
        return java.util.List.of(new BlockPos(x0, a.y(), z0), new BlockPos(x1, a.y(), z0), new BlockPos(x1, a.y(), z1), new BlockPos(x0, a.y(), z1));
    }

    public void add(Stockpiles.Area area) { add(area, area.height()); }

    public void add(Stockpiles.Area area, int cap) {
        areas.add(area);
        byChunk = null;
        caps.put(key(area), Math.max(1, cap));
        byStake.put(block(area.stakeA()).asLong(), area);
        byStake.put(block(area.stakeB()).asLong(), area);
        setDirty();
    }

    /** Forgets the stockpile this stake marks; returns it, or null. The blocks stay where they are. */
    @Nullable
    public Stockpiles.Area removeByStake(BlockPos stake) {
        Stockpiles.Area a = byStake.get(stake.asLong());
        if (a == null) return null;
        areas.remove(a);
        byChunk = null;
        byStake.remove(block(a.stakeA()).asLong());
        byStake.remove(block(a.stakeB()).asLong());
        caps.remove(key(a));
        fixedPerCell.remove(key(a));
        owners.remove(key(a));
        setDirty();
        return a;
    }

    /** Swaps a stockpile for its re-measured self (same stakes, new height); false when it is gone. */
    boolean replace(Stockpiles.Area old, Stockpiles.Area now) {
        int i = areas.indexOf(old);
        if (i < 0) return false;
        areas.set(i, now);
        byChunk = null;
        byStake.put(block(now.stakeA()).asLong(), now);
        byStake.put(block(now.stakeB()).asLong(), now);
        setDirty();
        return true;
    }

    /**
     * Stockpiles whose volume at its full cap touches the box from {@code min} to {@code max}, inclusive. The cap
     * rather than the live height, so no new stockpile is marked where an old one would grow back into.
     */
    public List<Stockpiles.Area> touching(BlockPos min, BlockPos max) {
        Pos lo = pos(min), hi = pos(max);
        List<Stockpiles.Area> out = new ArrayList<>();
        for (Stockpiles.Area a : areas) {
            int top = a.y() + Math.max(cap(a), a.height()) - 1;
            if (a.maxX() >= lo.x() && a.minX() <= hi.x() && a.maxZ() >= lo.z() && a.minZ() <= hi.z()
                    && top >= lo.y() && a.y() <= hi.y()) out.add(a);
        }
        return out;
    }

    @Nullable
    public Stockpiles.Area containing(BlockPos p) {
        for (Stockpiles.Area a : areas) if (a.holds(p.getX(), p.getY(), p.getZ())) return a;
        return null;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Stockpiles.Area a : areas) {
            CompoundTag t = new CompoundTag();
            t.putLong("a", block(a.stakeA()).asLong());
            t.putLong("b", block(a.stakeB()).asLong());
            t.putInt("h", a.height());
            t.putInt("cap", cap(a));
            if (a.stakesOutside()) t.putBoolean("outside", true);
            if (isFixed(a)) {
                t.putIntArray("fp", new int[] {a.minX(), a.minZ(), a.maxX(), a.maxZ(), a.y()});
                t.putInt("per", perCell(a));
            }
            java.util.UUID owner = owner(a);
            if (owner != null) t.putUUID("owner", owner);
            list.add(t);
        }
        tag.put("stockpiles", list);
        return tag;
    }

    private static StockpileData load(CompoundTag tag, HolderLookup.Provider registries) {
        StockpileData d = new StockpileData();
        ListTag list = tag.getList("stockpiles", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            int h = Math.max(1, t.getInt("h"));
            Pos sa = pos(BlockPos.of(t.getLong("a"))), sb = pos(BlockPos.of(t.getLong("b")));
            int[] fp = t.getIntArray("fp");
            if (fp.length == 5) {   // a storehouse: its footprint was fixed by the structure, not by two posts
                BlockPos controller = BlockPos.of(t.getLong("a"));
                d.addFixed(controller, fp[0], fp[1], fp[2], fp[3], fp[4], t.contains("cap") ? t.getInt("cap") : h, t.getInt("per"));
                Stockpiles.Area saved = d.byStake(controller);
                if (saved != null && h != saved.height()) d.replace(saved, saved.withHeight(h));
                if (saved != null && t.hasUUID("owner")) d.setOwner(saved, t.getUUID("owner"));
                continue;
            }
            // Stockpiles marked before stakes went outside keep their old form (stakes in the footprint).
            Stockpiles.Area area = t.getBoolean("outside") ? Stockpiles.Area.inside(sa, sb, h) : Stockpiles.Area.between(sa, sb, h);
            d.add(area, t.contains("cap") ? t.getInt("cap") : h);
            if (t.hasUUID("owner")) d.setOwner(area, t.getUUID("owner"));
        }
        d.setDirty(false);
        return d;
    }
}
