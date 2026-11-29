package com.cybersicilian.exile_legends.roads;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Everyone on the roads, saved with the overworld (the pattern of Commons' SettlementData). */
public final class RoadsData extends SavedData {
    private static final String NAME = "exile_legends_roads";

    public final List<Traveler> travelers = new ArrayList<>();
    /** Town to the day it last sent refugees. */
    public final Map<UUID, Long> lastRefugees = new HashMap<>();
    public long lastDay = -1;

    public static RoadsData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(RoadsData::new, RoadsData::load, null), NAME);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Traveler t : travelers) {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", t.id);
            c.putString("role", t.role.name());
            c.putUUID("from", t.from);
            if (t.to != null) c.putUUID("to", t.to);
            c.putString("fromName", t.fromName);
            c.putString("toName", t.toName);
            c.putString("dim", t.dimension);
            c.putDouble("fx", t.fromX);
            c.putDouble("fz", t.fromZ);
            c.putDouble("tx", t.toX);
            c.putDouble("tz", t.toZ);
            c.putDouble("depart", t.departDay);
            c.putDouble("days", t.travelDays);
            c.putInt("people", t.people);
            c.putLong("purse", t.purse);
            c.putLong("landmark", t.landmarkEntry);
            c.putString("status", t.status.name());
            CompoundTag cargo = new CompoundTag();
            t.cargo.forEach(cargo::putInt);
            c.put("cargo", cargo);
            CompoundTag company = new CompoundTag();
            t.company.forEach((k, v) -> company.putInt(k.toString(), v));
            c.put("company", company);
            ListTag folk = new ListTag();
            for (UUID u : t.folk) {
                CompoundTag f = new CompoundTag();
                f.putUUID("u", u);
                folk.add(f);
            }
            c.put("folk", folk);
            list.add(c);
        }
        tag.put("travelers", list);
        CompoundTag refugees = new CompoundTag();
        lastRefugees.forEach((k, v) -> refugees.putLong(k.toString(), v));
        tag.put("lastRefugees", refugees);
        tag.putLong("lastDay", lastDay);
        return tag;
    }

    private static RoadsData load(CompoundTag tag, HolderLookup.Provider registries) {
        RoadsData d = new RoadsData();
        for (Tag raw : tag.getList("travelers", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) raw;
            Traveler.Role role;
            try {
                role = Traveler.Role.valueOf(c.getString("role"));
            } catch (IllegalArgumentException e) {
                continue;
            }
            Traveler t = new Traveler(c.getUUID("id"), role, c.getUUID("from"), c.hasUUID("to") ? c.getUUID("to") : null,
                    c.getString("fromName"), c.getString("toName"), c.getString("dim"), c.getDouble("fx"),
                    c.getDouble("fz"), c.getDouble("tx"), c.getDouble("tz"), c.getDouble("depart"), c.getDouble("days"));
            t.people = c.getInt("people");
            t.purse = c.getLong("purse");
            t.landmarkEntry = c.getLong("landmark");
            try {
                t.status = Traveler.Status.valueOf(c.getString("status"));
            } catch (IllegalArgumentException e) {
                t.status = Traveler.Status.ON_ROAD;
            }
            CompoundTag cargo = c.getCompound("cargo");
            for (String k : cargo.getAllKeys()) t.cargo.put(k, cargo.getInt(k));
            CompoundTag company = c.getCompound("company");
            for (String k : company.getAllKeys()) t.company.put(UUID.fromString(k), company.getInt(k));
            for (Tag f : c.getList("folk", Tag.TAG_COMPOUND)) t.folk.add(((CompoundTag) f).getUUID("u"));
            d.travelers.add(t);
        }
        CompoundTag refugees = tag.getCompound("lastRefugees");
        for (String k : refugees.getAllKeys()) d.lastRefugees.put(UUID.fromString(k), refugees.getLong(k));
        d.lastDay = tag.contains("lastDay") ? tag.getLong("lastDay") : -1;
        return d;
    }
}
