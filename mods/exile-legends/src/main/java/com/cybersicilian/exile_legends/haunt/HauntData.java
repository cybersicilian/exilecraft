package com.cybersicilian.exile_legends.haunt;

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
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Saved state for active and cleared Haunt runs in {@code exile_legends:delves} (#3240): allocated plot slots,
 * each run's site/depth/band/omens/heart room/lantern position, and each player's return point back to the surface.
 */
public final class HauntData extends SavedData {
    private static final String NAME = "exile_legends_haunts";

    public record Run(int plot, int site, int depth, int band, List<String> omens,
                      BlockPos lanternPos, boolean cleared, int heartRoom, long layoutSeed) {
        public Run {
            omens = omens == null ? List.of() : List.copyOf(omens);
            lanternPos = lanternPos.immutable();
        }

        public Run asCleared() {
            return new Run(plot, site, depth, band, omens, lanternPos, true, heartRoom, layoutSeed);
        }
    }

    public record Back(String dimension, double x, double y, double z, float yaw, int plot) {
    }

    private int nextSlot = 0;
    private final Map<Integer, Run> runs = new LinkedHashMap<>();
    private final Map<UUID, Back> returns = new HashMap<>();

    public static HauntData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(HauntData::new, HauntData::load, null), NAME);
    }

    public int allocateSlot() {
        int slot = nextSlot++;
        setDirty();
        return slot;
    }

    public void putRun(Run run) {
        runs.put(run.plot(), run);
        setDirty();
    }

    public Optional<Run> runAtPlot(int plot) {
        return Optional.ofNullable(runs.get(plot));
    }

    public void markCleared(int plot) {
        Run existing = runs.get(plot);
        if (existing != null && !existing.cleared()) {
            runs.put(plot, existing.asCleared());
            setDirty();
        }
    }

    public void went(UUID player, Back back) {
        returns.put(player, back);
        setDirty();
    }

    public Optional<Back> returnOf(UUID player) {
        return Optional.ofNullable(returns.get(player));
    }

    public Optional<Back> back(UUID player) {
        Back b = returns.remove(player);
        if (b != null) setDirty();
        return Optional.ofNullable(b);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("next_slot", nextSlot);
        ListTag runList = new ListTag();
        for (Run r : runs.values()) {
            CompoundTag t = new CompoundTag();
            t.putInt("plot", r.plot());
            t.putInt("site", r.site());
            t.putInt("depth", r.depth());
            t.putInt("band", r.band());
            ListTag omens = new ListTag();
            for (String o : r.omens()) omens.add(StringTag.valueOf(o));
            t.put("omens", omens);
            t.putInt("lx", r.lanternPos().getX());
            t.putInt("ly", r.lanternPos().getY());
            t.putInt("lz", r.lanternPos().getZ());
            t.putBoolean("cleared", r.cleared());
            t.putInt("heart_room", r.heartRoom());
            t.putLong("seed", r.layoutSeed());
            runList.add(t);
        }
        tag.put("runs", runList);

        ListTag retList = new ListTag();
        returns.forEach((uuid, b) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("player", uuid);
            t.putString("dim", b.dimension());
            t.putDouble("x", b.x());
            t.putDouble("y", b.y());
            t.putDouble("z", b.z());
            t.putFloat("yaw", b.yaw());
            t.putInt("plot", b.plot());
            retList.add(t);
        });
        tag.put("returns", retList);
        return tag;
    }

    private static HauntData load(CompoundTag tag, HolderLookup.Provider registries) {
        HauntData d = new HauntData();
        d.nextSlot = Math.max(0, tag.getInt("next_slot"));
        ListTag runList = tag.getList("runs", Tag.TAG_COMPOUND);
        for (int i = 0; i < runList.size(); i++) {
            CompoundTag t = runList.getCompound(i);
            List<String> omens = new ArrayList<>();
            ListTag ol = t.getList("omens", Tag.TAG_STRING);
            for (int j = 0; j < ol.size(); j++) omens.add(ol.getString(j));
            Run r = new Run(
                    t.getInt("plot"),
                    t.getInt("site"),
                    t.getInt("depth"),
                    t.getInt("band"),
                    omens,
                    new BlockPos(t.getInt("lx"), t.getInt("ly"), t.getInt("lz")),
                    t.getBoolean("cleared"),
                    t.getInt("heart_room"),
                    t.getLong("seed")
            );
            d.runs.put(r.plot(), r);
        }
        ListTag retList = tag.getList("returns", Tag.TAG_COMPOUND);
        for (int i = 0; i < retList.size(); i++) {
            CompoundTag t = retList.getCompound(i);
            if (!t.hasUUID("player")) continue;
            d.returns.put(t.getUUID("player"), new Back(
                    t.getString("dim"),
                    t.getDouble("x"),
                    t.getDouble("y"),
                    t.getDouble("z"),
                    t.getFloat("yaw"),
                    t.getInt("plot")
            ));
        }
        return d;
    }
}
