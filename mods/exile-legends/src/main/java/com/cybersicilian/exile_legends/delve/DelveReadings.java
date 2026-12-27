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
    private static final int ALL = SCAR | STORY | BURIAL | KIN | AFTER | PENDING | HOARD;
    private final Map<UUID, Integer> seen = new HashMap<>();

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
            row.putByte("lines", flags.byteValue());
            entries.add(row);
        });
        return entries;
    }

    void load(ListTag entries) {
        for (Tag entry : entries) {
            if (!(entry instanceof CompoundTag row) || !row.hasUUID("reader")) continue;
            int flags = row.getByte("lines") & ALL;
            if (flags != 0) seen.merge(row.getUUID("reader"), flags, (a, b) -> a | b);
        }
    }
}
