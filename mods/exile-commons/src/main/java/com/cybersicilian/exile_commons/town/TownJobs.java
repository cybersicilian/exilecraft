package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.work.job.JobBook;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * A town's job book in its save (docs/townsfolk-jobs.md): the posts, closed trades, pins and switched-off tasks its
 * keeper set from the Command Post. The rules are {@link JobBook} and {@code Staffing}; this only saves and loads.
 */
public final class TownJobs {
    private TownJobs() {}

    public static CompoundTag save(JobBook book) {
        CompoundTag out = new CompoundTag();
        CompoundTag posts = new CompoundTag();
        book.posts().forEach(posts::putInt);
        out.put("posts", posts);
        out.put("closed", strings(book.closed()));
        out.put("off", strings(book.off()));
        CompoundTag pins = new CompoundTag();
        book.pins().forEach((person, trade) -> pins.putString(person.toString(), trade));
        out.put("pins", pins);
        return out;
    }

    /** Loads {@code tag} into {@code book}; a pin whose key is no id is dropped. */
    public static void load(CompoundTag tag, JobBook book) {
        CompoundTag posts = tag.getCompound("posts");
        for (String trade : posts.getAllKeys()) book.posts(trade, posts.getInt(trade));
        for (Tag t : tag.getList("closed", Tag.TAG_STRING)) book.close(t.getAsString(), true);
        for (Tag t : tag.getList("off", Tag.TAG_STRING)) book.off(t.getAsString(), true);
        CompoundTag pins = tag.getCompound("pins");
        for (String person : pins.getAllKeys()) {
            try {
                book.pin(java.util.UUID.fromString(person), pins.getString(person));
            } catch (IllegalArgumentException ignored) {
                // not an id: a hand-edited save
            }
        }
    }

    public static CompoundTag saveCrew(FoundingCrew crew) {
        CompoundTag out = new CompoundTag();
        out.putBoolean("active", crew.active());
        out.putBoolean("directed", crew.directed());
        out.putBoolean("homestead", crew.homestead());
        out.putBoolean("recruiting", crew.recruiting());
        out.putBoolean("scouting", crew.scouting());
        out.putLong("revision", crew.revision());
        ListTag ids = new ListTag();
        for (var id : crew.arrivals()) ids.add(net.minecraft.nbt.NbtUtils.createUUID(id));
        out.put("arrivals", ids);
        return out;
    }

    public static void loadCrew(CompoundTag tag, FoundingCrew crew) {
        var ids = new java.util.ArrayList<java.util.UUID>();
        for (Tag t : tag.getList("arrivals", Tag.TAG_INT_ARRAY)) {
            if (t instanceof net.minecraft.nbt.IntArrayTag raw && raw.size() == 4) ids.add(net.minecraft.nbt.NbtUtils.loadUUID(t));
            if (ids.size() == FoundingCrew.LIMIT) break;
        }
        crew.restore(tag.getBoolean("active"), tag.getBoolean("directed"), tag.getLong("revision"), ids,
                tag.getBoolean("homestead"), tag.getBoolean("recruiting"), tag.getBoolean("scouting"));
    }

    private static ListTag strings(java.util.Collection<String> values) {
        ListTag out = new ListTag();
        values.forEach(v -> out.add(StringTag.valueOf(v)));
        return out;
    }
}
