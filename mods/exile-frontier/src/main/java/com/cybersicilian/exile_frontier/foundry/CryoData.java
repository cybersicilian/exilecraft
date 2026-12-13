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
 * The Wake Hall's cryopods and their sleepers: where each pod is, which pod is whose, each player's
 * Iteration (1 on their first waking, one more for every death since), and the name each woke under (the Archive's
 * ledger lists them, {@link ElevenNames}).
 */
public final class CryoData extends SavedData {
    private static final String NAME = "exile_frontier_cryo";

    /** A pod: its lower block (where its sleeper stands) and the way its door faces. */
    public record Pod(BlockPos at, Direction out) {
    }

    private final List<Pod> pods = new ArrayList<>();
    private final Map<UUID, Integer> podOf = new HashMap<>();
    private final Map<UUID, Integer> iteration = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();

    /** A sleeper who has woken: their pod's place in the row (0 first; -1 with none), their name and Iteration. */
    public record Sleeper(UUID id, int pod, String name, int iteration) {
    }

    public static CryoData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CryoData::new, CryoData::load, null), NAME);
    }

    void recordPods(List<Pod> built) {
        pods.clear();
        pods.addAll(built);
        setDirty();
    }

    public List<Pod> pods() {
        return pods;
    }

    /** 0 until the player first wakes, then their current Iteration. Public for other mods (Legends' Chronicle). */
    public int iteration(UUID player) {
        return iteration.getOrDefault(player, 0);
    }

    /** Notes the name a sleeper goes by, each time they wake (a character can be renamed between). */
    void named(UUID player, String name) {
        if (!name.isEmpty() && !name.equals(names.put(player, name))) {
            setDirty();
        }
    }

    /** Everyone who has woken here, in pod order (those with no pod last); a name is empty if none was noted. */
    public List<Sleeper> sleepers() {
        List<Sleeper> out = new ArrayList<>();
        for (Map.Entry<UUID, Integer> e : iteration.entrySet()) {
            if (e.getValue() > 0) {
                out.add(new Sleeper(e.getKey(), podOf.getOrDefault(e.getKey(), -1), names.getOrDefault(e.getKey(), ""),
                        e.getValue()));
            }
        }
        out.sort(java.util.Comparator.<Sleeper>comparingInt(s -> s.pod() < 0 ? Integer.MAX_VALUE : s.pod())
                .thenComparing(Sleeper::id));
        return out;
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
            if (names.containsKey(e.getKey())) {
                s.putString("Name", names.get(e.getKey()));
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
            if (s.contains("Name")) {
                data.names.put(id, s.getString("Name"));
            }
        }
        return data;
    }
}
