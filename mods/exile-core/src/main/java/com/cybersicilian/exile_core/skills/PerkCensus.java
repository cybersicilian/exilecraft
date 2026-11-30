package com.cybersicilian.exile_core.skills;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every perk and feat card any player in this world has kept (as {@link com.cybersicilian.exile.rules.Draft.Card}
 * keys), so the level-up draft can lean toward what nobody has found yet. Kept on the overworld.
 */
public final class PerkCensus extends SavedData {
    static final String NAME = "exile_core_perk_census";

    private final Set<String> picked = new LinkedHashSet<>();

    public static PerkCensus get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(PerkCensus::new, PerkCensus::load, null), NAME);
    }

    public Set<String> picked() { return Collections.unmodifiableSet(picked); }

    void record(Collection<String> keys) {
        if (picked.addAll(keys)) setDirty();
    }

    static PerkCensus load(CompoundTag tag, HolderLookup.Provider provider) {
        PerkCensus c = new PerkCensus();
        ListTag list = tag.getList("picked", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) c.picked.add(list.getString(i));
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (String k : picked) list.add(StringTag.valueOf(k));
        tag.put("picked", list);
        return tag;
    }
}
