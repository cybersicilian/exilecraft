package io.github.stainlessstasis.manifold.research;

import io.github.stainlessstasis.manifold.Manifold;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The world's research on the engine (#1145; docs/simulation-engine.md, "Research"): one {@link ResearchQueue} for the
 * whole server, saved with the overworld. Labs ({@code Consumer}s marked lab) feed it the kits they finish, loaded or
 * not, and a line replayed elsewhere feeds what it ate there. What a finished technology unlocks goes to the installed
 * {@link Unlocks} sink: Manifold keeps no recipe book of its own, and the pack's sink (exile-compat) writes the unlocks
 * into Exile Core's learned patterns for every character. Server thread only.
 */
public final class ManifoldResearch extends SavedData {
    /** Receives a finished technology. */
    @FunctionalInterface
    public interface Unlocks {
        void unlocked(MinecraftServer server, ResourceLocation id, Technology technology);
    }

    public static final Unlocks NONE = (server, id, technology) -> {};
    private static final String NAME = "manifold_research";
    private static volatile Unlocks sink = NONE;

    private final ResearchQueue state = new ResearchQueue();

    /** Installs the sink; null puts back {@link #NONE}. */
    public static void install(Unlocks newSink) {
        sink = newSink == null ? NONE : newSink;
    }

    public static ManifoldResearch get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ManifoldResearch::new, ManifoldResearch::load, null), NAME);
    }

    public ResearchQueue state() {
        return state;
    }

    /** Whether a lab should take {@code kit} now: some queued technology costs it. False with no server up. */
    public static boolean wants(ResourceLocation kit) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server != null && get(server).state.wants(kit, ManifoldTechnologies::get);
    }

    /** A lab finished {@code n} of {@code kit}. Banks them, spends what it can and hands on what finished. */
    public static void fed(ResourceLocation kit, int n) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || n <= 0) return;
        ManifoldResearch research = get(server);
        List<ResourceLocation> finished = research.state.feed(kit, n, ManifoldTechnologies::get);
        research.setDirty();
        research.unlock(server, finished);
    }

    /** Queues {@code id} and its missing prerequisites; returns what was added. */
    public List<ResourceLocation> enqueue(MinecraftServer server, ResourceLocation id) {
        List<ResourceLocation> added = state.enqueue(id, ManifoldTechnologies::get);
        if (!added.isEmpty()) {
            setDirty();
            unlock(server, state.advance(ManifoldTechnologies::get));
        }
        return added;
    }

    /** Takes {@code id} off the queue; units done on it are kept, and the next queued tech advances if kits wait. */
    public boolean dequeue(MinecraftServer server, ResourceLocation id) {
        if (!state.dequeue(id)) return false;
        setDirty();
        unlock(server, state.advance(ManifoldTechnologies::get));
        return true;
    }

    /** Finishes {@code id} without kits (operators, tests). */
    public boolean grant(MinecraftServer server, ResourceLocation id) {
        Technology tech = ManifoldTechnologies.get(id);
        if (tech == null || !state.grant(id)) return false;
        setDirty();
        unlock(server, List.of(id));
        unlock(server, state.advance(ManifoldTechnologies::get));
        return true;
    }

    /** Every id the finished technologies unlock, for a sink that hands them out again (a character new to the world). */
    public Set<ResourceLocation> unlocked() {
        Set<ResourceLocation> all = new LinkedHashSet<>();
        for (ResourceLocation id : state.done()) {
            Technology tech = ManifoldTechnologies.get(id);
            if (tech != null) all.addAll(tech.unlocks());
        }
        return all;
    }

    private void unlock(MinecraftServer server, List<ResourceLocation> finished) {
        for (ResourceLocation id : finished) {
            Technology tech = ManifoldTechnologies.get(id);
            if (tech == null) continue;
            Manifold.LOGGER.info("Research finished: {}", id);
            sink.unlocked(server, id, tech);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag queue = new ListTag();
        state.queue().forEach(id -> queue.add(StringTag.valueOf(id.toString())));
        tag.put("queue", queue);
        ListTag done = new ListTag();
        state.done().forEach(id -> done.add(StringTag.valueOf(id.toString())));
        tag.put("done", done);
        tag.put("bank", counts(state.bank()));
        tag.put("units", counts(state.units()));
        return tag;
    }

    private static CompoundTag counts(Map<ResourceLocation, Integer> map) {
        CompoundTag t = new CompoundTag();
        map.forEach((id, n) -> t.putInt(id.toString(), n));
        return t;
    }

    private static Map<ResourceLocation, Integer> counts(CompoundTag t) {
        Map<ResourceLocation, Integer> map = new HashMap<>();
        for (String key : t.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && t.getInt(key) > 0) map.put(id, t.getInt(key));
        }
        return map;
    }

    private static List<ResourceLocation> ids(ListTag list) {
        List<ResourceLocation> ids = new ArrayList<>();
        list.forEach(s -> {
            ResourceLocation id = ResourceLocation.tryParse(s.getAsString());
            if (id != null) ids.add(id);
        });
        return ids;
    }

    private static ManifoldResearch load(CompoundTag tag, HolderLookup.Provider registries) {
        ManifoldResearch research = new ManifoldResearch();
        research.state.restore(ids(tag.getList("queue", Tag.TAG_STRING)), counts(tag.getCompound("bank")),
                counts(tag.getCompound("units")), ids(tag.getList("done", Tag.TAG_STRING)));
        return research;
    }
}
