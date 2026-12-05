package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.geo.NameBook;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The world's register of place names (NameBook), saved with the overworld: owner key -> name. Loaded into the
 * server's book when the overworld loads, before anything is named, and saved whenever a new name was claimed, so a
 * place keeps its name across restarts whatever order places are found in.
 */
final class NameLedger extends SavedData {
    private static final String FILE = "exile_wilderness_names";
    private final Map<String, String> saved;
    private volatile NameBook book;

    private NameLedger(Map<String, String> saved) {
        this.saved = saved;
    }

    private static final Factory<NameLedger> FACTORY = new Factory<>(() -> new NameLedger(new LinkedHashMap<>()),
            (tag, registries) -> read(tag.getCompound("names")), null);

    private static NameLedger read(CompoundTag names) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String owner : names.getAllKeys()) {
            m.put(owner, names.getString(owner));
        }
        return new NameLedger(m);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag names = new CompoundTag();
        NameBook b = book;
        (b == null ? saved : b.entries()).forEach(names::putString);
        tag.put("names", names);
        return tag;
    }

    /** Loads the overworld's saved names into the book and keeps them saved from now on. */
    static void attach(ServerLevel overworld, NameBook book) {
        NameLedger ledger = overworld.getDataStorage().computeIfAbsent(FACTORY, FILE);
        book.load(ledger.saved);
        ledger.book = book;
        book.onChange(ledger::setDirty);
    }
}
