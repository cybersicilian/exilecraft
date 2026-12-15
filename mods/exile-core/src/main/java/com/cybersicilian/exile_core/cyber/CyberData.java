package com.cybersicilian.exile_core.cyber;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What Cyberspace keeps with the world (#2375), for each player: where their floor stands (set once, the first time
 * the Virtual Machine brings them in), where to put them back when they jack out, their store's goods, and the bays
 * their spatial cells' rooms stand in ({@link CyberBays}, by AE2's plot id). The
 * goods are kept as the network wrote them (a tag a kind, with its count), so this class needs none of AE2's
 * classes and a world saved with AE2 loads without it.
 */
public final class CyberData extends SavedData {
    private static final String NAME = "exile_core_cyberspace";

    /** Where a player stood when they jacked in: the level and the spot they come back to. */
    public record Return(ResourceLocation dimension, double x, double y, double z, float yaw) {}

    /** One kind in a store: the network's own tag for it, and how many. */
    public record Held(CompoundTag kind, long count) {}

    private final Map<UUID, BlockPos> anchors = new HashMap<>();
    private final Map<UUID, Return> returns = new HashMap<>();
    private final Map<UUID, List<Held>> stores = new HashMap<>();
    private final Map<Integer, CyberBays.Bay> bays = new LinkedHashMap<>();

    public static CyberData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(CyberData::new, CyberData::load, null), NAME);
    }

    /** The middle of a player's floor in Cyberspace; empty until the Virtual Machine has brought them in once. */
    public Optional<BlockPos> anchor(UUID player) {
        return Optional.ofNullable(anchors.get(player));
    }

    /** Sets a player's floor where they stand, the first time only. */
    public boolean anchorOnce(UUID player, BlockPos at) {
        if (anchors.containsKey(player)) return false;
        anchors.put(player, at.immutable());
        setDirty();
        return true;
    }

    public Optional<Return> returnPoint(UUID player) {
        return Optional.ofNullable(returns.get(player));
    }

    public void jackedIn(UUID player, Return from) {
        returns.put(player, from);
        setDirty();
    }

    public void jackedOut(UUID player) {
        if (returns.remove(player) != null) setDirty();
    }

    /** A store's goods as they were last written. */
    public List<Held> store(UUID owner) {
        return stores.getOrDefault(owner, List.of());
    }

    public void store(UUID owner, List<Held> held) {
        if (held.isEmpty()) stores.remove(owner);
        else stores.put(owner, List.copyOf(held));
        setDirty();
    }

    /** The bay a spatial plot's room stands in; empty for a plot that is not in Cyberspace. */
    public Optional<CyberBays.Bay> bay(int plot) {
        return Optional.ofNullable(bays.get(plot));
    }

    /**
     * Gives a plot its bay on its owner's plot, once: a plot that has one keeps it. Empty when the owner has no floor
     * yet (the Virtual Machine has never brought them in) or their rows are full.
     */
    public Optional<CyberBays.Bay> bayFor(int plot, UUID owner, BlockPos size) {
        CyberBays.Bay have = bays.get(plot);
        if (have != null) return Optional.of(have);
        Optional<BlockPos> anchor = anchor(owner);
        if (anchor.isEmpty()) return Optional.empty();
        return CyberBays.place(anchor.get(), baysOf(owner), size).map(origin -> {
            CyberBays.Bay bay = new CyberBays.Bay(owner, origin, size.immutable());
            bays.put(plot, bay);
            setDirty();
            return bay;
        });
    }

    /** The bays an owner's cells already stand in. */
    public List<CyberBays.Bay> baysOf(UUID owner) {
        return bays.values().stream().filter(b -> b.owner().equals(owner)).toList();
    }

    /** Frees a plot's bay (its plot was deleted): the place is open for the owner's next cell. */
    public void freeBay(int plot) {
        if (bays.remove(plot) != null) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag a = new CompoundTag();
        anchors.forEach((player, at) -> a.put(player.toString(), NbtUtils.writeBlockPos(at)));
        tag.put("anchors", a);
        CompoundTag r = new CompoundTag();
        returns.forEach((player, from) -> {
            CompoundTag t = new CompoundTag();
            t.putString("dimension", from.dimension().toString());
            t.putDouble("x", from.x());
            t.putDouble("y", from.y());
            t.putDouble("z", from.z());
            t.putFloat("yaw", from.yaw());
            r.put(player.toString(), t);
        });
        tag.put("returns", r);
        CompoundTag s = new CompoundTag();
        stores.forEach((owner, held) -> {
            ListTag list = new ListTag();
            for (Held h : held) {
                CompoundTag t = new CompoundTag();
                t.put("kind", h.kind());
                t.putLong("count", h.count());
                list.add(t);
            }
            s.put(owner.toString(), list);
        });
        tag.put("stores", s);
        CompoundTag b = new CompoundTag();
        bays.forEach((plot, bay) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("owner", bay.owner());
            t.put("origin", NbtUtils.writeBlockPos(bay.origin()));
            t.put("size", NbtUtils.writeBlockPos(bay.size()));
            b.put(Integer.toString(plot), t);
        });
        tag.put("bays", b);
        return tag;
    }

    static CyberData load(CompoundTag tag, HolderLookup.Provider registries) {
        CyberData d = new CyberData();
        CompoundTag a = tag.getCompound("anchors");
        for (String player : a.getAllKeys()) {
            NbtUtils.readBlockPos(a, player).ifPresent(at -> d.anchors.put(UUID.fromString(player), at));
        }
        CompoundTag r = tag.getCompound("returns");
        for (String player : r.getAllKeys()) {
            CompoundTag t = r.getCompound(player);
            ResourceLocation dimension = ResourceLocation.tryParse(t.getString("dimension"));
            if (dimension == null) continue;
            d.returns.put(UUID.fromString(player), new Return(dimension, t.getDouble("x"), t.getDouble("y"),
                    t.getDouble("z"), t.getFloat("yaw")));
        }
        CompoundTag s = tag.getCompound("stores");
        for (String owner : s.getAllKeys()) {
            List<Held> held = new ArrayList<>();
            ListTag list = s.getList(owner, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag t = list.getCompound(i);
                held.add(new Held(t.getCompound("kind"), t.getLong("count")));
            }
            d.stores.put(UUID.fromString(owner), held);
        }
        CompoundTag b = tag.getCompound("bays");
        for (String plot : b.getAllKeys()) {
            CompoundTag t = b.getCompound(plot);
            Optional<BlockPos> origin = NbtUtils.readBlockPos(t, "origin");
            Optional<BlockPos> size = NbtUtils.readBlockPos(t, "size");
            if (!t.hasUUID("owner") || origin.isEmpty() || size.isEmpty()) continue;
            try {
                d.bays.put(Integer.parseInt(plot), new CyberBays.Bay(t.getUUID("owner"), origin.get(), size.get()));
            } catch (NumberFormatException ignored) {
                // A key that is not a plot id is not ours.
            }
        }
        return d;
    }
}
