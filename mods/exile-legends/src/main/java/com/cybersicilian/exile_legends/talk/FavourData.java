package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile_legends.talk.FavourBook.Job;
import com.cybersicilian.exile_legends.talk.FavourBook.Promise;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Receipts are the source of truth. Rebuild the renown index once at load. */
final class FavourData extends SavedData {
    private final Map<UUID, FavourBook> books = new HashMap<>();

    static FavourData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(FavourData::new, FavourData::read, null), "exile_legends_favours");
    }

    FavourBook book(UUID who) { return books.computeIfAbsent(who, ignored -> new FavourBook()); }

    private static CompoundTag row(UUID town, UUID giver, Job job, UUID seat) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Town", town);
        tag.putUUID("Giver", giver);
        tag.putString("Job", job.name());
        if (seat != null) tag.putUUID("Seat", seat);
        return tag;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag players = new ListTag();
        books.forEach((who, book) -> {
            ListTag done = new ListTag();
            book.history().forEach((key, receipt) -> {
                CompoundTag entry = row(key.town(), receipt.giver(), key.job(), receipt.seat());
                entry.putBoolean("Donated", receipt.donated());
                done.add(entry);
            });
            Promise active = book.active();
            if (done.isEmpty() && active == null) return;
            CompoundTag player = new CompoundTag();
            player.putUUID("Who", who);
            player.put("Done", done);
            if (active != null) {
                CompoundTag entry = row(active.town(), active.giver(), active.job(), active.seat());
                entry.putString("Name", active.name());
                entry.putInt("Stage", active.stage());
                player.put("Active", entry);
            }
            players.add(player);
        });
        tag.put("Players", players);
        return tag;
    }

    static FavourData read(CompoundTag tag, HolderLookup.Provider lookup) {
        FavourData data = new FavourData();
        for (Tag raw : tag.getList("Players", Tag.TAG_COMPOUND)) {
            CompoundTag player = (CompoundTag) raw;
            if (!player.hasUUID("Who")) continue;
            FavourBook book = data.book(player.getUUID("Who"));
            for (Tag done : player.getList("Done", Tag.TAG_COMPOUND)) restore(book, (CompoundTag) done, false);
            if (player.contains("Active", Tag.TAG_COMPOUND)) restore(book, player.getCompound("Active"), true);
        }
        return data;
    }

    private static void restore(FavourBook book, CompoundTag tag, boolean active) {
        if (!tag.hasUUID("Town") || !tag.hasUUID("Giver")) return;
        UUID town = tag.getUUID("Town"), giver = tag.getUUID("Giver");
        UUID seat = tag.hasUUID("Seat") ? tag.getUUID("Seat") : null;
        try {
            Job job = Job.valueOf(tag.getString("Job"));
            if (active) book.start(new Promise(town, giver, tag.getString("Name"), job, seat, tag.getInt("Stage")));
            else book.record(new FavourBook.Key(town, job), new FavourBook.Receipt(giver, seat, tag.getBoolean("Donated")));
        } catch (IllegalArgumentException badRow) {
            com.mojang.logging.LogUtils.getLogger().warn("Skipping invalid town favour {}", tag.getString("Job"));
        }
    }
}
