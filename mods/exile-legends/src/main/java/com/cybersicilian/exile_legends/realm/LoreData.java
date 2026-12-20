package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.story.facts.Fleshing.Fleshed;
import com.cybersicilian.exile_legends.ExileLegends;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The story facts the world was fleshed out with (docs/exile-ai.md § Fleshing out the world, #1658), saved with the
 * world: the typed facts as the director made them, and what townsfolk say of each figure, by the figure's id, as it
 * was written once. Kept as bytes, as {@link RealmData} keeps its sites.
 */
public final class LoreData extends SavedData {
    private static final String NAME = "exile_legends_lore";

    private Fleshed facts = Fleshed.NONE;
    private boolean told;
    Runnable onStart;
    RealmLore.Told pending;
    private final Map<Integer, String> talk = new HashMap<>();

    static LoreData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(LoreData::new, LoreData::load, null), NAME);
    }

    /** True once the world has been fleshed out. */
    boolean told() {
        return told;
    }

    Fleshed facts() {
        return pending == null ? facts : pending.facts();
    }

    Optional<String> talk(int person) {
        return Optional.ofNullable((pending == null ? talk : pending.talk()).get(person));
    }

    void keep(Fleshed f, Map<Integer, String> said) {
        facts = f;
        told = true;
        pending = null;
        talk.clear();
        talk.putAll(said);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("told", told);
        // A restart abandons an unfinished batch and keeps its original story, without another submission.
        if (!told && pending != null)
            tag.putByteArray("pending", Json.write(Tree.encode(pending)).getBytes(StandardCharsets.UTF_8));
        tag.putByteArray("facts", Json.write(Tree.encode(facts)).getBytes(StandardCharsets.UTF_8));
        CompoundTag said = new CompoundTag();
        talk.forEach((id, line) -> said.putString(Integer.toString(id), line));
        tag.put("talk", said);
        return tag;
    }

    private static LoreData load(CompoundTag tag, HolderLookup.Provider registries) {
        LoreData d = new LoreData();
        d.told = tag.getBoolean("told");
        CompoundTag said = tag.getCompound("talk");
        for (String id : said.getAllKeys()) d.talk.put(Integer.parseInt(id), said.getString(id));
        if (tag.contains("facts", Tag.TAG_BYTE_ARRAY)) {
            try {
                if (!d.told && tag.contains("pending", Tag.TAG_BYTE_ARRAY))
                    d.pending = (RealmLore.Told) Tree.decode(Json.parse(new String(tag.getByteArray("pending"),
                            StandardCharsets.UTF_8)), RealmLore.Told.class);
                d.facts = (Fleshed) Tree.decode(Json.parse(new String(tag.getByteArray("facts"), StandardCharsets.UTF_8)), Fleshed.class);
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("Can't read the world's story facts", ex);
            }
        }
        return d;
    }
}
