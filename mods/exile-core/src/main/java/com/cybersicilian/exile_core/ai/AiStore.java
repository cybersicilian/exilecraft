package com.cybersicilian.exile_core.ai;

import com.cybersicilian.exile.rules.ai.Answers;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import com.cybersicilian.exile.rules.ai.Budget;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The writer's answer store in the world save (docs/exile-ai.md rule 5, #1656): {@code data/exile_core_ai.dat} of the
 * overworld holds the text kept for each request hash and how many writer calls the world has spent. A request whose
 * hash is here is never asked again, so a world reads the same on every load. It also keeps the world's bible (#3464),
 * the writer's cached prefix, kept once and never replaced, so it is the same bytes for the world's whole life. Written
 * from the writer's threads, so the map is concurrent and the save reads a snapshot.
 */
public final class AiStore extends SavedData implements Answers {
    private static final String NAME = "exile_core_ai";
    private static final Factory<AiStore> FACTORY = new Factory<>(AiStore::new, AiStore::load);

    private final Map<String, String> kept = new ConcurrentHashMap<>();
    private record Pending(String hash, String template) {}
    private final Map<java.util.concurrent.CompletableFuture<?>, Pending> inFlight = new ConcurrentHashMap<>();
    private volatile Budget.Usage usage = new Budget.Usage(Long.MIN_VALUE, 0, 0);
    private volatile String bible = "";
    private volatile Supplier<Budget.Usage> live;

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

    /** Save pending drafts as templates only in snapshots. A live service outage can still be retried. */
    @Override
    public void pending(String hash, String template, java.util.concurrent.CompletableFuture<?> result) {
        inFlight.put(result, new Pending(hash, template));
        setDirty();
        result.whenComplete((ignored, error) -> {
            inFlight.remove(result);
            setDirty();
        });
    }

    /** Writer calls this world had spent when it was loaded. */
    public int calls() {
        return usage.world();
    }

    public Budget.Usage usage() {
        return usage;
    }

    /** The running budget's world count, read at each save. */
    public void count(Supplier<Budget.Usage> usedInWorld) {
        live = usedInWorld;
    }

    /** The world's bible, empty until one is kept. */
    public String bible() {
        return bible;
    }

    /** Keeps the world's bible if it has none yet; a kept bible is never replaced. True when this one was kept. */
    public synchronized boolean keepBible(String text) {
        if (!bible.isEmpty() || text == null || text.isBlank()) return false;
        bible = text;
        setDirty();
        return true;
    }

    /** How many answers are kept. */
    public int size() {
        return kept.size();
    }

    private static AiStore load(CompoundTag tag, HolderLookup.Provider registries) {
        AiStore store = new AiStore();
        store.usage = new Budget.Usage(tag.getLong("day"), tag.getInt("today"), tag.getInt("calls"));
        store.bible = tag.getString("bible");
        CompoundTag answers = tag.getCompound("answers");
        for (String hash : answers.getAllKeys()) store.kept.put(hash, answers.getString(hash));
        return store;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        Supplier<Budget.Usage> now = live;
        if (now != null) usage = now.get();
        tag.putInt("calls", usage.world());
        tag.putLong("day", usage.day());
        tag.putInt("today", usage.today());
        if (!bible.isEmpty()) tag.putString("bible", bible);
        CompoundTag answers = new CompoundTag();
        inFlight.values().forEach(p -> answers.putString(p.hash(), p.template()));
        kept.forEach(answers::putString); // A checked result always wins, even if cleanup is still running.
        tag.put("answers", answers);
        return tag;
    }
}
