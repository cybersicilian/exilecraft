package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile_legends.delve.DelveQuestData.Quest;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Per character and site. A reading records no roles, inventory, words, tags or entitlement to a deed. */
final class DelveReadings {
    static final int SCAR = 1, STORY = 2, BURIAL = 4, KIN = 8, AFTER = 16, PENDING = 32, HOARD = 64;
    private static final int VISITED = 128, RETURNED = 256;
    private static final int SHARED = SCAR | STORY;
    private static final int PERSONAL = SHARED | BURIAL | KIN | AFTER | PENDING | HOARD;
    private static final int ALL = PERSONAL | VISITED | RETURNED;
    private final Map<UUID, Integer> seen = new HashMap<>();

    /** Record an entry, treating pre-existing readings as evidence of an earlier visit. */
    boolean visit(UUID who) {
        int old = seen.getOrDefault(who, 0);
        boolean returning = old != 0;
        seen.put(who, old | VISITED | (returning ? RETURNED : 0));
        return returning;
    }

    boolean returned(UUID who) { return (seen.getOrDefault(who, 0) & RETURNED) != 0; }

    int lines(UUID who) { return seen.getOrDefault(who, 0) & PERSONAL; }

    /** Shared lore cannot testify on another officer's behalf. */
    boolean canTestify(UUID who) {
        return (lines(who) & SHARED) == SHARED;
    }

    /** Only the public room accounts are shared; kinship and other personal readings stay private. */
    int sharedLines() {
        int shared = 0;
        for (int flags : seen.values()) shared |= flags & SHARED;
        return shared;
    }

    /** The new lines at this visit. Never offer an interaction with a closed site or the slain. */
    int enter(UUID who, Quest q, int room, boolean kin) {
        if (room < 0) return 0;
        int here = 0;
        if (room == q.thresholdRoom) here |= SCAR;
        if (room == q.storyRoom) here |= STORY;
        if (room == q.burialRoom) {
            if (q.open() && !q.deadSlain()) {
                here |= BURIAL;
                if (kin) here |= KIN;
            } else {
                here |= q.open() ? PENDING : AFTER;
            }
        }
        if (room == q.hoardRoom && q.open() && q.deadSlain() && q.hasPrize()) here |= HOARD;
        if (here == 0) return 0;
        int old = seen.getOrDefault(who, 0);
        int fresh = here & ~old;
        if (fresh != 0) seen.put(who, old | here);
        return fresh;
    }

    /** Carry the witnesses' history forward. Only the clue to a changed prize needs to be read again. */
    void copyWithoutHoard(DelveReadings target) {
        seen.forEach((reader, flags) -> {
            if ((flags & ~HOARD) != 0) target.seen.put(reader, flags & ~HOARD);
        });
    }

    ListTag save() {
        ListTag entries = new ListTag();
        seen.forEach((id, flags) -> {
            CompoundTag row = new CompoundTag();
            row.putUUID("reader", id);
            row.putInt("lines", flags);
            entries.add(row);
        });
        return entries;
    }

    void load(ListTag entries) {
        for (Tag entry : entries) {
            if (!(entry instanceof CompoundTag row) || !row.hasUUID("reader")) continue;
            int flags = row.getInt("lines") & ALL;
            if (flags != 0) seen.merge(row.getUUID("reader"), flags, (a, b) -> a | b);
        }
    }
}
