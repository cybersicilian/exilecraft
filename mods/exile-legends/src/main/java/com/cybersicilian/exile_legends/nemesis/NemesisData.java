package com.cybersicilian.exile_legends.nemesis;

import com.cybersicilian.exile.rules.NemesisRules.Rank;
import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.story.Bond;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Saved state for named Hollowed/bandit nemesis killers (#3376): tracks each killer's Peoples name, rank, kill
 * count, entity type, the character it killed and hunts (bonded via {@link Bond.Kind#NEMESIS}), the item it took,
 * and whether it has been slain.
 */
public final class NemesisData extends SavedData {
    private static final String NAME = "exile_legends_nemeses";

    public static final class Record {
        public final UUID nemesisId;
        public final int personId;
        public String name;
        public Rank rank;
        public int kills;
        public String entityTypeId;
        public final UUID targetCharacterId;
        public String targetCharacterName;
        public CompoundTag takenItemTag;
        public String takenItemName;
        public long killedDay;
        public int turn;
        public boolean defeated;

        public Record(UUID nemesisId, int personId, String name, Rank rank, int kills, String entityTypeId,
                      UUID targetCharacterId, String targetCharacterName, CompoundTag takenItemTag,
                      String takenItemName, long killedDay, int turn, boolean defeated) {
            this.nemesisId = nemesisId;
            this.personId = personId;
            this.name = name;
            this.rank = rank;
            this.kills = Math.max(1, kills);
            this.entityTypeId = entityTypeId;
            this.targetCharacterId = targetCharacterId;
            this.targetCharacterName = targetCharacterName == null ? "" : targetCharacterName;
            this.takenItemTag = takenItemTag == null ? new CompoundTag() : takenItemTag.copy();
            this.takenItemName = takenItemName == null ? "" : takenItemName;
            this.killedDay = killedDay;
            this.turn = turn;
            this.defeated = defeated;
        }

        /** The Legends story {@link Bond} tying this nemesis to the victim character. */
        public Bond bond() {
            return new Bond(targetCharacterId, new Ids.PersonId(personId), Bond.Kind.NEMESIS, "nemesis",
                    entityTypeId, turn);
        }

        public ItemStack takenStack(HolderLookup.Provider registries) {
            return takenItemTag.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(registries, takenItemTag);
        }
    }

    private int nextPersonId = 1;
    private final Map<UUID, Record> records = new LinkedHashMap<>();

    public static NemesisData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(NemesisData::new, NemesisData::load, null), NAME);
    }

    public int allocatePersonId() {
        int id = nextPersonId++;
        setDirty();
        return id;
    }

    public void put(Record record) {
        records.put(record.nemesisId, record);
        setDirty();
    }

    public Optional<Record> get(UUID nemesisId) {
        return nemesisId == null ? Optional.empty() : Optional.ofNullable(records.get(nemesisId));
    }

    /** All nemeses recorded against {@code characterId}, active ones first then newest day first. */
    public List<Record> forCharacter(UUID characterId) {
        if (characterId == null) return List.of();
        List<Record> out = new ArrayList<>();
        for (Record r : records.values()) {
            if (r.targetCharacterId.equals(characterId)) out.add(r);
        }
        out.sort(Comparator.comparing((Record r) -> r.defeated)
                .thenComparing(Comparator.comparingLong((Record r) -> r.killedDay).reversed()));
        return out;
    }

    /** Clears stored entries (for isolated GameTests). */
    public void clearForTest() {
        records.clear();
        nextPersonId = 1;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("nextPersonId", nextPersonId);
        ListTag list = new ListTag();
        for (Record r : records.values()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("nemesisId", r.nemesisId);
            c.putInt("personId", r.personId);
            c.putString("name", r.name);
            c.putString("rank", r.rank.name());
            c.putInt("kills", r.kills);
            c.putString("entityType", r.entityTypeId);
            c.putUUID("targetChar", r.targetCharacterId);
            c.putString("targetName", r.targetCharacterName);
            c.put("takenItem", r.takenItemTag);
            c.putString("takenName", r.takenItemName);
            c.putLong("killedDay", r.killedDay);
            c.putInt("turn", r.turn);
            c.putBoolean("defeated", r.defeated);
            list.add(c);
        }
        tag.put("records", list);
        return tag;
    }

    private static NemesisData load(CompoundTag tag, HolderLookup.Provider registries) {
        NemesisData d = new NemesisData();
        d.nextPersonId = Math.max(1, tag.getInt("nextPersonId"));
        ListTag list = tag.getList("records", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            Rank rank = parseRank(c.getString("rank"));
            Record r = new Record(
                    c.getUUID("nemesisId"),
                    c.getInt("personId"),
                    c.getString("name"),
                    rank,
                    c.getInt("kills"),
                    c.getString("entityType"),
                    c.getUUID("targetChar"),
                    c.getString("targetName"),
                    c.getCompound("takenItem"),
                    c.getString("takenName"),
                    c.getLong("killedDay"),
                    c.getInt("turn"),
                    c.getBoolean("defeated"));
            d.records.put(r.nemesisId, r);
        }
        return d;
    }

    private static Rank parseRank(String name) {
        try {
            return Rank.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Rank.TRACKER;
        }
    }
}
