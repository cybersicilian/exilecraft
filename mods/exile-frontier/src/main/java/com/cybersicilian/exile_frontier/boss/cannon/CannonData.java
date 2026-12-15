package com.cybersicilian.exile_frontier.boss.cannon;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The Stellar Cannon's state, kept with the overworld (the Cannon stands at the overworld's south pole): each
 * charger's cradle (woken, and the key it holds) and when the gun last fired. The frame keeps its own lens in its
 * block state ({@link CannonFrameBlock#LENS}). The Vigil's roll of its dead is kept here too.
 */
public final class CannonData extends SavedData {
    private static final String NAME = "exile_frontier_stellar_cannon";

    /** One charger: woken by star matter, then loaded with a key. */
    public record Charger(boolean awake, Optional<CannonKey> key) {
        static final Charger DORMANT = new Charger(false, Optional.empty());

        public boolean loaded() {
            return key.isPresent();
        }
    }

    private final Map<Long, Charger> chargers = new HashMap<>();
    private long lastFired = Long.MIN_VALUE;
    private int shots;
    /** The Vigil's roll (#1961, {@link VigilDead}): the places its dead hold. */
    private final Set<Integer> vigil = new HashSet<>();

    public static CannonData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CannonData::new, CannonData::load, null), NAME);
    }

    public Charger charger(BlockPos cradle) {
        return chargers.getOrDefault(cradle.asLong(), Charger.DORMANT);
    }

    /** Wakes a charger; false when it was awake already. */
    public boolean wake(BlockPos cradle) {
        Charger c = charger(cradle);
        if (c.awake()) {
            return false;
        }
        chargers.put(cradle.asLong(), new Charger(true, c.key()));
        setDirty();
        return true;
    }

    /** Sets a key in an awake, empty charger; false when it is asleep or holds one already. */
    public boolean load(BlockPos cradle, CannonKey key) {
        Charger c = charger(cradle);
        if (!c.awake() || c.loaded()) {
            return false;
        }
        chargers.put(cradle.asLong(), new Charger(true, Optional.of(key)));
        setDirty();
        return true;
    }

    /** Takes the key back out (the charger stays awake); the key taken, if any. */
    public Optional<CannonKey> unload(BlockPos cradle) {
        Charger c = charger(cradle);
        if (c.loaded()) {
            chargers.put(cradle.asLong(), new Charger(c.awake(), Optional.empty()));
            setDirty();
        }
        return c.key();
    }

    /** Forgets a charger (its cradle was broken); the key it held, if any. */
    public Optional<CannonKey> forget(BlockPos cradle) {
        Charger c = chargers.remove(cradle.asLong());
        if (c == null) {
            return Optional.empty();
        }
        setDirty();
        return c.key();
    }

    /** The loaded chargers within {@code reach} blocks (horizontally) of a point, by cradle. */
    public Map<BlockPos, CannonKey> loadedNear(BlockPos at, int reach) {
        Map<BlockPos, CannonKey> out = new HashMap<>();
        chargers.forEach((p, c) -> {
            BlockPos pos = BlockPos.of(p);
            int dx = pos.getX() - at.getX();
            int dz = pos.getZ() - at.getZ();
            if (c.loaded() && dx * dx + dz * dz <= reach * reach) {
                out.put(pos, c.key().get());
            }
        });
        return out;
    }

    /** The distinct keys among those chargers. */
    public static Set<CannonKey> keys(Map<BlockPos, CannonKey> loaded) {
        Set<CannonKey> out = EnumSet.noneOf(CannonKey.class);
        out.addAll(loaded.values());
        return out;
    }

    /** Whether one of the Vigil's dead holds this place on the roll. */
    public boolean vigilTaken(int slot) {
        return vigil.contains(slot);
    }

    void vigilTake(int slot) {
        if (vigil.add(slot)) {
            setDirty();
        }
    }

    void vigilFree(int slot) {
        if (vigil.remove(slot)) {
            setDirty();
        }
    }

    public long lastFired() {
        return lastFired;
    }

    public int shots() {
        return shots;
    }

    void fired(long gameTime) {
        lastFired = gameTime;
        shots++;
        setDirty();
    }

    /** Clears every charger and the shot record (GameTests and the stage functions). */
    public void reset() {
        chargers.clear();
        lastFired = Long.MIN_VALUE;
        shots = 0;
        setDirty();
    }

    private static CannonData load(CompoundTag tag, HolderLookup.Provider registries) {
        CannonData d = new CannonData();
        for (Tag t : tag.getList("chargers", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            d.chargers.put(c.getLong("pos"), new Charger(c.getBoolean("awake"),
                    c.contains("key") ? CannonKey.byWord(c.getString("key")) : Optional.empty()));
        }
        d.lastFired = tag.contains("last_fired") ? tag.getLong("last_fired") : Long.MIN_VALUE;
        d.shots = tag.getInt("shots");
        for (int slot : tag.getIntArray("vigil")) {
            d.vigil.add(slot);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        chargers.forEach((p, c) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("pos", p);
            e.putBoolean("awake", c.awake());
            c.key().ifPresent(k -> e.putString("key", k.word()));
            list.add(e);
        });
        tag.put("chargers", list);
        if (lastFired != Long.MIN_VALUE) {
            tag.putLong("last_fired", lastFired);
        }
        tag.putInt("shots", shots);
        tag.putIntArray("vigil", vigil.stream().sorted().mapToInt(Integer::intValue).toArray());
        return tag;
    }
}
