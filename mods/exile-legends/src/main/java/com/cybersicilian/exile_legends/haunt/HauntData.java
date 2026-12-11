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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Saved state for active and cleared Haunt runs in {@code exile_legends:delves} (#3240, #3242): allocated plot slots,
 * each run's site/depth/band/omens/heart room/lantern position/hoard theft state, player return points, and each
 * player's last-death loadout + Iteration counter for {@link FormerSelfEntity}.
 */
public final class HauntData extends SavedData {
    private static final String NAME = "exile_legends_haunts";

    public record Run(int plot, int site, int depth, int band, List<String> omens,
                      BlockPos lanternPos, boolean cleared, int heartRoom, long layoutSeed, boolean hoardStolen) {
        public Run(int plot, int site, int depth, int band, List<String> omens,
                   BlockPos lanternPos, boolean cleared, int heartRoom, long layoutSeed) {
            this(plot, site, depth, band, omens, lanternPos, cleared, heartRoom, layoutSeed, false);
        }

        public Run {
            omens = omens == null ? List.of() : List.copyOf(omens);
            lanternPos = lanternPos.immutable();
        }

        public Run asCleared() {
            return new Run(plot, site, depth, band, omens, lanternPos, true, heartRoom, layoutSeed, hoardStolen);
        }

        public Run withHoardStolen() {
            return new Run(plot, site, depth, band, omens, lanternPos, cleared, heartRoom, layoutSeed, true);
        }
    }

    public record Back(String dimension, double x, double y, double z, float yaw, int plot) {
    }

    /** Snapshot of the gear a player last died in, plus their Iteration count (#3242). */
    public record DeathGear(String playerName, int iteration, List<CompoundTag> slots) {
        public DeathGear {
            playerName = playerName == null ? "" : playerName;
            iteration = Math.max(1, iteration);
            slots = slots == null ? List.of() : List.copyOf(slots);
        }

        public List<ItemStack> toStacks(HolderLookup.Provider registries) {
            List<ItemStack> out = new ArrayList<>(FormerSelfEntity.LOADOUT_SLOTS.length);
            for (int i = 0; i < FormerSelfEntity.LOADOUT_SLOTS.length; i++) {
                CompoundTag t = i < slots.size() ? slots.get(i) : new CompoundTag();
                out.add(t.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(registries, t));
            }
            return out;
        }
    }

    private int nextSlot = 0;
    private final Map<Integer, Run> runs = new LinkedHashMap<>();
    private final Map<UUID, Back> returns = new HashMap<>();
    private final Map<UUID, DeathGear> lastDeaths = new HashMap<>();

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

    public void markHoardStolen(int plot) {
        Run existing = runs.get(plot);
        if (existing != null && !existing.hoardStolen()) {
            runs.put(plot, existing.withHoardStolen());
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

    /** Records a player's equipped gear and advances their Iteration counter on death (#3242). */
    public void recordPlayerDeath(ServerPlayer player) {
        DeathGear prev = lastDeaths.get(player.getUUID());
        int nextIter = prev == null ? 1 : prev.iteration() + 1;
        List<CompoundTag> slots = new ArrayList<>(FormerSelfEntity.LOADOUT_SLOTS.length);
        HolderLookup.Provider reg = player.registryAccess();
        for (EquipmentSlot slot : FormerSelfEntity.LOADOUT_SLOTS) {
            ItemStack s = player.getItemBySlot(slot);
            if (s.isEmpty()) {
                slots.add(new CompoundTag());
            } else {
                Tag saved = s.copyWithCount(1).saveOptional(reg);
                slots.add(saved instanceof CompoundTag ct ? ct : new CompoundTag());
            }
        }
        lastDeaths.put(player.getUUID(), new DeathGear(player.getGameProfile().getName(), nextIter, slots));
        setDirty();
    }

    public Optional<DeathGear> deathGear(UUID player) {
        return Optional.ofNullable(lastDeaths.get(player));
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
            t.putBoolean("hoard_stolen", r.hoardStolen());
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

        ListTag deathList = new ListTag();
        lastDeaths.forEach((uuid, dg) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("player", uuid);
            t.putString("name", dg.playerName());
            t.putInt("iter", dg.iteration());
            ListTag sl = new ListTag();
            for (CompoundTag s : dg.slots()) sl.add(s.copy());
            t.put("slots", sl);
            deathList.add(t);
        });
        tag.put("deaths", deathList);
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
                    t.getLong("seed"),
                    t.getBoolean("hoard_stolen")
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
        ListTag deathList = tag.getList("deaths", Tag.TAG_COMPOUND);
        for (int i = 0; i < deathList.size(); i++) {
            CompoundTag t = deathList.getCompound(i);
            if (!t.hasUUID("player")) continue;
            List<CompoundTag> slots = new ArrayList<>();
            ListTag sl = t.getList("slots", Tag.TAG_COMPOUND);
            for (int j = 0; j < sl.size(); j++) slots.add(sl.getCompound(j).copy());
            d.lastDeaths.put(t.getUUID("player"), new DeathGear(t.getString("name"), t.getInt("iter"), slots));
        }
        return d;
    }
}
