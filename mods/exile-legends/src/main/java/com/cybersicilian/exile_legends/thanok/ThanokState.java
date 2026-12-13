package com.cybersicilian.exile_legends.thanok;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * How the rising stands in this world's Thanok (#2267): how many gangs have been unchained, which characters did it
 * (the overseers know them), and whether Thanok is free. One per world, kept with the overworld.
 */
public final class ThanokState extends SavedData {
    static final String NAME = "exile_legends_thanok";
    private static final Factory<ThanokState> FACTORY = new Factory<>(ThanokState::new, ThanokState::load, null);

    private boolean free;
    private int unchained;
    private final Set<UUID> rebels = new HashSet<>();

    public static ThanokState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** Whether the rising has been won: the forges are free and the overseers gone. */
    public boolean free() {
        return free;
    }

    /** Gangs unchained so far (a gang freed by one of its own kin counts twice). */
    public int unchained() {
        return unchained;
    }

    public boolean rebel(UUID character) {
        return rebels.contains(character);
    }

    void unchain(UUID character, int gangs) {
        unchained += gangs;
        rebels.add(character);
        setDirty();
    }

    void setFree() {
        free = true;
        setDirty();
    }

    /** Back to a Thanok nobody has touched (tests). */
    void reset() {
        free = false;
        unchained = 0;
        rebels.clear();
        setDirty();
    }

    private static ThanokState load(CompoundTag tag, HolderLookup.Provider registries) {
        ThanokState s = new ThanokState();
        s.free = tag.getBoolean("free");
        s.unchained = tag.getInt("unchained");
        for (Tag t : tag.getList("rebels", Tag.TAG_INT_ARRAY)) s.rebels.add(NbtUtils.loadUUID(t));
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("free", free);
        tag.putInt("unchained", unchained);
        ListTag list = new ListTag();
        for (UUID id : rebels) list.add(NbtUtils.createUUID(id));
        tag.put("rebels", list);
        return tag;
    }
}
