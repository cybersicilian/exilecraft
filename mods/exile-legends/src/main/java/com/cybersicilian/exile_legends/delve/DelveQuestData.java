package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.Deed;
import com.cybersicilian.exile.rules.story.delve.Restless;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Saved state of each delve's Skald quest ({@code tools/skald/samples/delve.skald}, #2391): the cast roles resolved
 * from {@link DelvePlanned} and {@code SiteAccount}, the room ids each beat is anchored to, which beats have played,
 * and which road ended the quest with its {@link Deed.Kind} ({@code DEAD_LAID} or {@code SITE_PLUNDERED}).
 */
public final class DelveQuestData extends SavedData {
    private static final String NAME = "exile_legends_delve_quests";

    /** The road taken out of {@code choose}, or {@code OPEN} / {@code LAPSED}. */
    public enum Road { OPEN, REST, PLUNDER, LAPSED }

    /** One cast instance of {@code restless_dead} for a delve site. */
    public static final class Quest {
        final UUID recallToken = UUID.randomUUID(); // invalidates old choices after recast, undo or reload
        public final int site;
        public final int thresholdRoom;
        public final int storyRoom;
        public final int burialRoom;
        public final int hoardRoom;
        public final String siteName;
        public final String keeper;
        public final String scarLine;
        public final String storyLine;
        public final String deadName;
        public final Restless.Wrath wrath;
        public final int prizeArtifact;
        public final String kinHouse;
        public final long startedDay;

        // Retain the original site summary for saves and quest inspection. It never proves who read a line.
        final DelveReadings readings = new DelveReadings();
        @Nullable DelvePlanned checkedPlan; // local to this load, never saved
        boolean thresholdSeen;
        boolean storySeen;
        boolean burialSeen;
        boolean deadSlain;
        Road road = Road.OPEN;
        @Nullable Deed.Kind deed;

        public Quest(int site, int thresholdRoom, int storyRoom, int burialRoom, int hoardRoom,
                     String siteName, String keeper, String scarLine, String storyLine,
                     String deadName, Restless.Wrath wrath, int prizeArtifact, String kinHouse, long startedDay) {
            this.site = site;
            this.thresholdRoom = thresholdRoom;
            this.storyRoom = storyRoom;
            this.burialRoom = burialRoom;
            this.hoardRoom = hoardRoom;
            this.siteName = siteName;
            this.keeper = keeper;
            this.scarLine = scarLine;
            this.storyLine = storyLine;
            this.deadName = deadName;
            this.wrath = wrath;
            this.prizeArtifact = prizeArtifact;
            this.kinHouse = kinHouse;
            this.startedDay = startedDay;
        }

        Quest withPrize(int room, int artifact) {
            if (!open() || (hoardRoom == room && prizeArtifact == artifact)) return this;
            Quest next = new Quest(site, thresholdRoom, storyRoom, burialRoom, room, siteName, keeper,
                    scarLine, storyLine, deadName, wrath, artifact, kinHouse, startedDay);
            next.thresholdSeen = thresholdSeen;
            next.storySeen = storySeen;
            next.burialSeen = burialSeen;
            next.deadSlain = deadSlain;
            readings.copyWithoutHoard(next.readings);
            return next;
        }

        public boolean hasPrize() { return prizeArtifact >= 0 && hoardRoom >= 0; }

        public boolean hasKin() { return !kinHouse.isEmpty(); }

        public boolean open() { return road == Road.OPEN; }

        public boolean thresholdSeen() { return thresholdSeen; }

        public boolean storySeen() { return storySeen; }

        public boolean burialSeen() { return burialSeen; }

        public boolean deadSlain() { return deadSlain; }

        public Road road() { return road; }

        public Optional<Deed.Kind> deed() { return Optional.ofNullable(deed); }
    }

    private final Map<Integer, Quest> quests = new HashMap<>();

    public static DelveQuestData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(DelveQuestData::new, DelveQuestData::load, null), NAME);
    }

    public Optional<Quest> of(int site) {
        return Optional.ofNullable(quests.get(site));
    }

    public Collection<Quest> all() {
        return quests.values();
    }

    public Quest put(Quest quest) {
        quests.put(quest.site, quest);
        setDirty();
        return quest;
    }

    public void markChanged() {
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Quest q : quests.values()) {
            CompoundTag t = new CompoundTag();
            t.putInt("site", q.site);
            t.putInt("thresholdRoom", q.thresholdRoom);
            t.putInt("storyRoom", q.storyRoom);
            t.putInt("burialRoom", q.burialRoom);
            t.putInt("hoardRoom", q.hoardRoom);
            t.putString("siteName", q.siteName);
            t.putString("keeper", q.keeper);
            t.putString("scarLine", q.scarLine);
            t.putString("storyLine", q.storyLine);
            t.putString("deadName", q.deadName);
            t.putString("wrath", q.wrath.name());
            t.putInt("prizeArtifact", q.prizeArtifact);
            t.putString("kinHouse", q.kinHouse);
            t.putLong("startedDay", q.startedDay);
            t.put("readings", q.readings.save());
            t.putBoolean("thresholdSeen", q.thresholdSeen);
            t.putBoolean("storySeen", q.storySeen);
            t.putBoolean("burialSeen", q.burialSeen);
            t.putBoolean("deadSlain", q.deadSlain);
            t.putString("road", q.road.name());
            if (q.deed != null) t.putString("deed", q.deed.name());
            list.add(t);
        }
        tag.put("quests", list);
        return tag;
    }

    static DelveQuestData load(CompoundTag tag, HolderLookup.Provider registries) {
        DelveQuestData data = new DelveQuestData();
        for (Tag raw : tag.getList("quests", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            Restless.Wrath wrath = parseWrath(t.getString("wrath"));
            Quest q = new Quest(
                    t.getInt("site"),
                    t.getInt("thresholdRoom"),
                    t.getInt("storyRoom"),
                    t.getInt("burialRoom"),
                    t.getInt("hoardRoom"),
                    t.getString("siteName"),
                    t.getString("keeper"),
                    t.getString("scarLine"),
                    t.getString("storyLine"),
                    t.getString("deadName"),
                    wrath,
                    t.contains("prizeArtifact", Tag.TAG_INT) ? t.getInt("prizeArtifact") : -1,
                    t.getString("kinHouse"),
                    t.getLong("startedDay"));
            q.readings.load(t.getList("readings", Tag.TAG_COMPOUND)); // absent on old sites
            q.thresholdSeen = t.getBoolean("thresholdSeen");
            q.storySeen = t.getBoolean("storySeen");
            q.burialSeen = t.getBoolean("burialSeen");
            q.deadSlain = t.getBoolean("deadSlain");
            q.road = parseRoad(t.getString("road"));
            if (t.contains("deed", Tag.TAG_STRING)) q.deed = parseDeed(t.getString("deed"));
            data.quests.put(q.site, q);
        }
        return data;
    }

    private static Restless.Wrath parseWrath(String s) {
        try {
            return Restless.Wrath.valueOf(s);
        } catch (IllegalArgumentException ignored) {
            return Restless.Wrath.RESTLESS;
        }
    }

    private static Road parseRoad(String s) {
        try {
            return Road.valueOf(s);
        } catch (IllegalArgumentException ignored) {
            return Road.OPEN;
        }
    }

    private static @Nullable Deed.Kind parseDeed(String s) {
        try {
            return Deed.Kind.valueOf(s);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
