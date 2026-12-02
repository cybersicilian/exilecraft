package com.cybersicilian.exile_legends.world;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.history.History;
import com.cybersicilian.exile_legends.chronicle.Chronicle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The world's {@link Chronicle}, saved with the overworld. Every Legends feature writes through
 * {@link #record(ServerLevel, String, BlockPos, Map, List, boolean)}.
 */
public final class ChronicleData extends SavedData {
    private static final String NAME = "exile_legends_chronicle";

    public final Chronicle chronicle = new Chronicle();

    public static ChronicleData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ChronicleData::new, ChronicleData::load, null), NAME);
    }

    /**
     * The world day Legends' rules count with: overworld day time / 24000 (day 0 is the first wake). Dates shown to
     * players are the calendar's ({@code WorldCalendar}); each entry carries both.
     */
    public static long day(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    /** Records an event where it happened, on today's world day and today's calendar day. */
    public static Chronicle.Entry record(ServerLevel level, String kind, BlockPos at, Map<String, String> args,
                                         List<UUID> people, boolean major) {
        MinecraftServer server = level.getServer();
        ChronicleData data = get(server);
        Chronicle.Entry e = data.chronicle.record(day(server), WorldCalendar.today(server), kind,
                level.dimension().location().toString(), at.getX(), at.getY(), at.getZ(), args, people, major);
        data.setDirty();
        History.happened(server, e);   // who saw it knows it (docs/history-skill.md)
        return e;
    }

    /**
     * Records an event on a given calendar day (docs/calendar.md). The Founding Record writes its sixty years this way,
     * and the calendar its year lines; the world day is the same number shifted by how far the calendar has fallen
     * behind it, so "recent" filters still see a calendar line as today's.
     */
    public static Chronicle.Entry recordOn(MinecraftServer server, long dated, String kind, String dimension,
                                           BlockPos at, Map<String, String> args, List<UUID> people, boolean major) {
        ChronicleData data = get(server);
        long day = dated < 0 ? dated : day(server) + dated - WorldCalendar.today(server);
        Chronicle.Entry e = data.chronicle.record(day, dated, kind, dimension, at.getX(), at.getY(), at.getZ(), args,
                people, major);
        data.setDirty();
        if (dated == WorldCalendar.today(server)) History.happened(server, e);
        return e;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Chronicle.Entry e : chronicle.all()) {
            CompoundTag t = new CompoundTag();
            t.putLong("id", e.id());
            t.putLong("day", e.day());
            t.putLong("dated", e.dated());
            t.putString("kind", e.kind());
            t.putString("dim", e.dimension());
            t.putIntArray("pos", new int[] {e.x(), e.y(), e.z()});
            t.putBoolean("major", e.major());
            CompoundTag args = new CompoundTag();
            e.args().forEach(args::putString);
            t.put("args", args);
            ListTag people = new ListTag();
            for (UUID u : e.people()) {
                CompoundTag p = new CompoundTag();
                p.putUUID("u", u);
                people.add(p);
            }
            t.put("people", people);
            list.add(t);
        }
        tag.put("entries", list);
        return tag;
    }

    private static ChronicleData load(CompoundTag tag, HolderLookup.Provider registries) {
        ChronicleData data = new ChronicleData();
        for (Tag raw : tag.getList("entries", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            int[] pos = t.getIntArray("pos");
            if (pos.length != 3) pos = new int[3];
            Map<String, String> args = new HashMap<>();
            CompoundTag a = t.getCompound("args");
            for (String k : a.getAllKeys()) args.put(k, a.getString(k));
            List<UUID> people = new ArrayList<>();
            for (Tag p : t.getList("people", Tag.TAG_COMPOUND)) people.add(((CompoundTag) p).getUUID("u"));
            long day = t.getLong("day");
            data.chronicle.restore(new Chronicle.Entry(t.getLong("id"), day, t.contains("dated") ? t.getLong("dated") : day,
                    t.getString("kind"),
                    t.getString("dim"), pos[0], pos[1], pos[2], args, people, t.getBoolean("major")));
        }
        return data;
    }
}
