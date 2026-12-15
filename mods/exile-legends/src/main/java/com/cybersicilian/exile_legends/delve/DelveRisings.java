package com.cybersicilian.exile_legends.delve;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Where each delve room's rising stands ({@link DelveRising}), saved with the overworld: a room not yet entered has no
 * entry; a rising under way keeps how many of its dead still walk and who has stood in the delve since it woke; a laid
 * room is kept laid for good (rule 5: finite, as a spent trial spawner was).
 */
public final class DelveRisings extends SavedData {
    private static final String NAME = "exile_legends_delve_risings";

    /** A room of a delve. */
    public record At(int site, int room) {
    }

    /** A rising under way: dead still walking, and the players owed a key when it is laid. */
    static final class Under {
        int walking;
        final Set<UUID> fought = new LinkedHashSet<>();
    }

    private final Map<At, Under> under = new HashMap<>();
    private final Set<At> laid = new LinkedHashSet<>();
    /** Sites whose puzzle gate was forced: the din is made once (#3158). */
    private final Set<Integer> forced = new LinkedHashSet<>();

    public static DelveRisings get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(DelveRisings::new, DelveRisings::load, null), NAME);
    }

    /** True while nobody has yet woken this room. */
    boolean untouched(At at) {
        return !under.containsKey(at) && !laid.contains(at);
    }

    public boolean laid(At at) {
        return laid.contains(at);
    }

    /** A site's puzzle gate is being forced; true the first time only. */
    boolean force(int site) {
        if (!forced.add(site)) return false;
        setDirty();
        return true;
    }

    /** True when every restless room of {@code planned} has been laid (or the delve had no restless dead, #3240). */
    public boolean isCleared(int site, DelvePlanned planned) {
        if (planned.risen().isEmpty()) return true;
        return planned.risen().stream().mapToInt(r -> r.room()).distinct()
                .allMatch(room -> laid.contains(new At(site, room)));
    }

    /** Marks every restless room of {@code site} laid when the dead are laid to rest peacefully (#2391). */
    void layAll(int site, DelvePlanned planned) {
        boolean changed = false;
        for (int room : planned.risen().stream().mapToInt(r -> r.room()).distinct().toArray()) {
            At at = new At(site, room);
            if (under.remove(at) != null) changed = true;
            if (laid.add(at)) changed = true;
        }
        if (changed) setDirty();
    }

    /** The room's dead have risen: {@code walking} of them, before {@code players}. */
    void rose(At at, int walking, Collection<UUID> players) {
        Under u = new Under();
        u.walking = walking;
        u.fought.addAll(players);
        if (walking <= 0) laid.add(at);
        else under.put(at, u);
        setDirty();
    }

    /** Players standing in a delve join every rising under way there. */
    void stood(int site, Collection<UUID> players) {
        under.forEach((at, u) -> {
            if (at.site() == site && u.fought.addAll(players)) setDirty();
        });
    }

    /** One of the room's dead lies down; the players owed a key once the last one does, else nothing. */
    Set<UUID> fell(At at) {
        Under u = under.get(at);
        if (u == null) return Set.of();
        u.walking--;
        setDirty();
        if (u.walking > 0) return Set.of();
        under.remove(at);
        laid.add(at);
        return Set.copyOf(u.fought);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag going = new ListTag();
        under.forEach((at, u) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("site", at.site());
            t.putInt("room", at.room());
            t.putInt("walking", u.walking);
            ListTag who = new ListTag();
            u.fought.forEach(id -> who.add(NbtUtils.createUUID(id)));
            t.put("fought", who);
            going.add(t);
        });
        tag.put("under", going);
        ListTag done = new ListTag();
        laid.forEach(at -> {
            CompoundTag t = new CompoundTag();
            t.putInt("site", at.site());
            t.putInt("room", at.room());
            done.add(t);
        });
        tag.put("laid", done);
        tag.putIntArray("forced", forced.stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }

    private static DelveRisings load(CompoundTag tag, HolderLookup.Provider registries) {
        DelveRisings d = new DelveRisings();
        tag.getList("under", Tag.TAG_COMPOUND).forEach(x -> {
            CompoundTag t = (CompoundTag) x;
            Under u = new Under();
            u.walking = t.getInt("walking");
            t.getList("fought", Tag.TAG_INT_ARRAY).forEach(id -> u.fought.add(NbtUtils.loadUUID(id)));
            d.under.put(new At(t.getInt("site"), t.getInt("room")), u);
        });
        tag.getList("laid", Tag.TAG_COMPOUND).forEach(x -> {
            CompoundTag t = (CompoundTag) x;
            d.laid.add(new At(t.getInt("site"), t.getInt("room")));
        });
        for (int site : tag.getIntArray("forced")) d.forced.add(site);
        return d;
    }
}
