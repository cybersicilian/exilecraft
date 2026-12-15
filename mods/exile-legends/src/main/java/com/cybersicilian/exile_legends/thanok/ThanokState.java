package com.cybersicilian.exile_legends.thanok;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * How the rising stands in this world's Thanok (#2267): how many gangs have been unchained, which characters did it
 * (the overseers know them), who has heard the collared hands' plan, and how it ended: Thanok free, or the rising sold
 * to the overseers by one who heard it (#3460). One per world, kept with the overworld.
 */
public final class ThanokState extends SavedData {
    static final String NAME = "exile_legends_thanok";
    private static final Factory<ThanokState> FACTORY = new Factory<>(ThanokState::new, ThanokState::load, null);

    private boolean free;
    private boolean sold;
    @Nullable private UUID informer;
    private int unchained;
    private final Set<UUID> rebels = new HashSet<>();
    private final Set<UUID> heard = new HashSet<>();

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

    /** Whether the rising was sold to the overseers: the gangs are back in their chains and will not stand again. */
    public boolean sold() {
        return sold;
    }

    /** Whether the rising has ended, either way. */
    public boolean over() {
        return free || sold;
    }

    public boolean rebel(UUID character) {
        return rebels.contains(character);
    }

    /** Whether a collared hand has told this character what the posts are for. */
    public boolean heard(UUID character) {
        return heard.contains(character);
    }

    /** Whether this character is the one who sold the rising. */
    public boolean informer(UUID character) {
        return character.equals(informer);
    }

    void hear(UUID character) {
        if (heard.add(character)) setDirty();
    }

    /** The rising is sold by {@code character}: no gang is up any more. */
    void sell(UUID character) {
        sold = true;
        informer = character;
        unchained = 0;
        setDirty();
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
        sold = false;
        informer = null;
        unchained = 0;
        rebels.clear();
        heard.clear();
        setDirty();
    }

    private static ThanokState load(CompoundTag tag, HolderLookup.Provider registries) {
        ThanokState s = new ThanokState();
        s.free = tag.getBoolean("free");
        s.unchained = tag.getInt("unchained");
        for (Tag t : tag.getList("rebels", Tag.TAG_INT_ARRAY)) s.rebels.add(NbtUtils.loadUUID(t));
        s.sold = tag.getBoolean("sold");
        if (tag.hasUUID("informer")) s.informer = tag.getUUID("informer");
        for (Tag t : tag.getList("heard", Tag.TAG_INT_ARRAY)) s.heard.add(NbtUtils.loadUUID(t));
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("free", free);
        tag.putInt("unchained", unchained);
        ListTag list = new ListTag();
        for (UUID id : rebels) list.add(NbtUtils.createUUID(id));
        tag.put("rebels", list);
        tag.putBoolean("sold", sold);
        if (informer != null) tag.putUUID("informer", informer);
        ListTag told = new ListTag();
        for (UUID id : heard) told.add(NbtUtils.createUUID(id));
        tag.put("heard", told);
        return tag;
    }
}
