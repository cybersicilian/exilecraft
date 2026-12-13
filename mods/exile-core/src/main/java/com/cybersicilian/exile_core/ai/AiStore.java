package com.cybersicilian.exile_core.ai;

import com.cybersicilian.exile.rules.ai.Answers;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntSupplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The writer's answer store in the world save (docs/exile-ai.md rule 5, #1656): {@code data/exile_core_ai.dat} of the
 * overworld holds the text kept for each request hash and how many writer calls the world has spent. A request whose
 * hash is here is never asked again, so a world reads the same on every load. Written from the writer's threads, so
 * the map is concurrent and the save reads a snapshot.
 */
public final class AiStore extends SavedData implements Answers {
    private static final String NAME = "exile_core_ai";
    private static final Factory<AiStore> FACTORY = new Factory<>(AiStore::new, AiStore::load);

    private final Map<String, String> kept = new ConcurrentHashMap<>();
    private volatile int calls;
    private volatile IntSupplier live;

    public static AiStore get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    @Override
    public Optional<String> get(String hash) {
        return Optional.ofNullable(kept.get(hash));
    }

    @Override
    public void put(String hash, String text) {
        kept.put(hash, text);
        setDirty();
    }

    /** Writer calls this world had spent when it was loaded. */
    public int calls() {
        return calls;
    }

    /** The running budget's world count, read at each save. */
    public void count(IntSupplier usedInWorld) {
        live = usedInWorld;
    }

    /** How many answers are kept. */
    public int size() {
        return kept.size();
    }

    private static AiStore load(CompoundTag tag, HolderLookup.Provider registries) {
        AiStore store = new AiStore();
        store.calls = tag.getInt("calls");
        CompoundTag answers = tag.getCompound("answers");
        for (String hash : answers.getAllKeys()) store.kept.put(hash, answers.getString(hash));
        return store;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        IntSupplier now = live;
        if (now != null) calls = Math.max(calls, now.getAsInt());
        tag.putInt("calls", calls);
        CompoundTag answers = new CompoundTag();
        kept.forEach(answers::putString);
        tag.put("answers", answers);
        return tag;
    }
}
