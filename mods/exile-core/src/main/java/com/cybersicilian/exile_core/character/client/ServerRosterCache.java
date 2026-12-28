package com.cybersicilian.exile_core.character.client;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/** The last roster received over a play connection, keyed by exact server address and local account. */
final class ServerRosterCache {
    private ServerRosterCache() {}

    static @Nullable CompoundTag find(CompoundTag cache, String address, UUID account) {
        CompoundTag entries = cache.getCompound(address);
        CompoundTag seen = entries.hasUUID("account") ? entries : entries.getCompound(account.toString());
        if (!seen.hasUUID("account") || !account.equals(seen.getUUID("account"))
                || !seen.contains("roster", Tag.TAG_COMPOUND)) return null;
        CompoundTag roster = seen.getCompound("roster");
        if (!roster.contains("sleepers", Tag.TAG_LIST)) return null;
        ListTag lines = (ListTag) roster.get("sleepers");
        if (!lines.isEmpty() && lines.getElementType() != Tag.TAG_COMPOUND) return null;
        if (lines.size() > 8 || (roster.contains("slots") && !roster.contains("slots", Tag.TAG_INT))) return null;
        if (roster.contains("slots", Tag.TAG_INT) && (roster.getInt("slots") < 1 || roster.getInt("slots") > 8)) return null;
        if (roster.contains("awake") && !roster.hasUUID("awake")) return null;
        for (Tag line : lines) if (!((CompoundTag) line).hasUUID("id")) return null;
        return roster;
    }

    static void put(CompoundTag cache, String address, UUID account, CompoundTag roster) {
        CompoundTag entries = cache.getCompound(address);
        if (entries.hasUUID("account")) {
            CompoundTag legacy = entries;
            entries = new CompoundTag();
            entries.put(legacy.getUUID("account").toString(), legacy);
        }
        CompoundTag seen = new CompoundTag();
        seen.putUUID("account", account);
        seen.put("roster", roster.copy());
        entries.put(account.toString(), seen);
        cache.put(address, entries);
    }
}
