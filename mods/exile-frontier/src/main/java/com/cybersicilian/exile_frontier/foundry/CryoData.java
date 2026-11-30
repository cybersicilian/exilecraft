package com.cybersicilian.exile_frontier.foundry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The Wake Hall's cryopods and their sleepers: where each pod is, which pod is whose, and each player's
 * Iteration (1 on their first waking, one more for every death since).
 */
public final class CryoData extends SavedData {
    private static final String NAME = "exile_frontier_cryo";

    /** A pod: its lower block (where its sleeper stands) and the way its door faces. */
    public record Pod(BlockPos at, Direction out) {
    }

    private final List<Pod> pods = new ArrayList<>();
    private final Map<UUID, Integer> podOf = new HashMap<>();
    private final Map<UUID, Integer> iteration = new HashMap<>();

    public static CryoData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CryoData::new, CryoData::load, null), NAME);
    }

    void recordPods(List<Pod> built) {
        pods.clear();
        pods.addAll(built);
        setDirty();
    }

    List<Pod> pods() {
        return pods;
    }

    /** 0 until the player first wakes, then their current Iteration. Public for other mods (Legends' Chronicle). */
    public int iteration(UUID player) {
        return iteration.getOrDefault(player, 0);
    }

    /** Moves the player on to their next Iteration and returns it. */
    int nextIteration(UUID player) {
        int next = iteration(player) + 1;
        iteration.put(player, next);
        setDirty();
        return next;
    }

    /** The player's own pod, given out in order the first time they wake; late arrivals share. */
    Pod podFor(UUID player) {
        if (pods.isEmpty()) {
            return null;
        }
        Integer index = podOf.get(player);
        if (index == null || index >= pods.size()) {
            index = podOf.size() < pods.size() ? podOf.size() : Math.floorMod(player.hashCode(), pods.size());
            podOf.put(player, index);
            setDirty();
        }
        return pods.get(index);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Pod pod : pods) {
            CompoundTag p = new CompoundTag();
            p.putLong("At", pod.at().asLong());
            p.putInt("Out", pod.out().get2DDataValue());
            list.add(p);
        }
        tag.put("Pods", list);
        ListTag sleepers = new ListTag();
        for (Map.Entry<UUID, Integer> e : iteration.entrySet()) {
            CompoundTag s = new CompoundTag();
            s.putUUID("Id", e.getKey());
            s.putInt("Iteration", e.getValue());
            if (podOf.containsKey(e.getKey())) {
                s.putInt("Pod", podOf.get(e.getKey()));
            }
            sleepers.add(s);
        }
        tag.put("Sleepers", sleepers);
        return tag;
    }

    private static CryoData load(CompoundTag tag, HolderLookup.Provider registries) {
        CryoData data = new CryoData();
        for (Tag t : tag.getList("Pods", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) t;
            data.pods.add(new Pod(BlockPos.of(p.getLong("At")), Direction.from2DDataValue(p.getInt("Out"))));
        }
        for (Tag t : tag.getList("Sleepers", Tag.TAG_COMPOUND)) {
            CompoundTag s = (CompoundTag) t;
            UUID id = s.getUUID("Id");
            data.iteration.put(id, s.getInt("Iteration"));
            if (s.contains("Pod")) {
                data.podOf.put(id, s.getInt("Pod"));
            }
        }
        return data;
    }
}
