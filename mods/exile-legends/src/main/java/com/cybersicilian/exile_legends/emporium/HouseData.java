package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_legends.emporium.HouseRules.Step;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Journeys belong to bodies, cases to characters. An interrupted performance is never resumed. */
final class HouseData extends SavedData {
    record Journey(String dimension, BlockPos from, float yaw, BlockPos door) {}
    static final class File {
        Docket docket = new Docket();
        BoulCity.Ward origin;
        boolean fromStreet;
        Step step = Step.BLANK;
        String town = "";
        final long[] days = new long[HouseRules.CASES.size()];
        void advance(Step next, long day) {
            if (next.chapter > step.chapter) days[step.chapter] = day;
            step = next;
        }
    }

    BlockPos arch;
    boolean archUpgraded;
    final ArchSearch search = new ArchSearch();
    boolean furnished;
    long invitation;
    boolean spent;
    PrivateFunction performance;
    final Map<UUID, Journey> visits = new HashMap<>();
    final Map<UUID, File> files = new HashMap<>();

    void departed(UUID id) {
        if (visits.remove(id) != null) setDirty();
    }

    boolean rescue(UUID id, BlockPos pos) {
        if (performance != null && performance.witness.equals(id)) return false;
        Journey trip = visits.get(id);
        return trip == null || trip.door != null || pos.getY() < 63
                || !HouseRooms.ARCHIVE.closerThan(pos, 25);
    }

    static HouseData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(HouseData::new, HouseData::load, null), "exile_legends_house_of_boul");
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        if (arch != null) tag.putLong("arch", arch.asLong());
        tag.putBoolean("arch_upgraded", archUpgraded);
        tag.putBoolean("furnished", furnished);
        tag.putLong("invitation", invitation);
        tag.putBoolean("spent", spent);
        ListTag bodies = new ListTag();
        visits.forEach((id, trip) -> {
            CompoundTag row = new CompoundTag();
            row.putUUID("player", id);
            row.putString("dimension", trip.dimension);
            row.putLong("from", trip.from.asLong());
            row.putFloat("yaw", trip.yaw);
            if (trip.door != null) row.putLong("door", trip.door.asLong());
            bodies.add(row);
        });
        tag.put("visits", bodies);
        ListTag cases = new ListTag();
        files.forEach((id, file) -> {
            CompoundTag row = new CompoundTag();
            row.putUUID("character", id);
            row.putString("step", file.step.name());
            row.put("motions",file.docket.save());
            row.putString("town", file.town);
            if (file.origin!=null) {
                row.putString("ward",file.origin.name());
                if (file.fromStreet) row.putBoolean("street",true);
            }
            row.putLongArray("days", file.days);
            cases.add(row);
        });
        tag.put("files", cases);
        return tag;
    }

    static HouseData load(CompoundTag tag, HolderLookup.Provider lookup) {
        HouseData data = new HouseData();
        if (tag.contains("arch")) data.arch = BlockPos.of(tag.getLong("arch"));
        data.archUpgraded = tag.getBoolean("arch_upgraded");
        data.furnished = tag.getBoolean("furnished");
        data.invitation = tag.getLong("invitation");
        data.spent = tag.getBoolean("spent");
        for (Tag raw : tag.getList("visits", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag) raw;
            if (!row.hasUUID("player")) continue;
            data.visits.put(row.getUUID("player"), new Journey(row.getString("dimension"),
                    BlockPos.of(row.getLong("from")), row.getFloat("yaw"),
                    row.contains("door") ? BlockPos.of(row.getLong("door")) : null));
        }
        for (Tag raw : tag.getList("files", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag) raw;
            if (!row.hasUUID("character")) continue;
            File file = new File();
            try { file.step = Step.valueOf(row.getString("step")); }
            catch (IllegalArgumentException unknown) { continue; }
            file.docket = Docket.read(row.getCompound("motions"));
            file.town = row.getString("town");
            if (row.contains("ward")) file.origin=WardRooms.saved(row.getString("ward"));
            file.fromStreet=file.origin!=null && row.getBoolean("street");
            long[] days = row.getLongArray("days");
            System.arraycopy(days, 0, file.days, 0, Math.min(days.length, file.days.length));
            data.files.put(row.getUUID("character"), file);
        }
        return data;
    }
}
