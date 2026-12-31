package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.folk.WordHooks;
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

    final RoadMemory memory = new RoadMemory();
    public final List<Traveler> travelers = new ArrayList<>();
    /** The travelling merchants who work the roads, on a leg or at a stay. */
    public final List<Merchant> merchants = new ArrayList<>();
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
            if (t.caravan != null) continue; // the economy database's: read back from its rows, never saved here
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
            if (t.merchant != null) c.putUUID("merchant", t.merchant);
            if (t.walker != null) c.putString("walker", t.walker);
            if (t.carrier != null) c.putUUID("carrier", t.carrier);
            if (t.owed > 0) c.putLong("owed", t.owed);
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
                Townsperson p = t.records.get(u);
                if (p != null) f.put("record", SettlementData.savePerson(p));
                folk.add(f);
            }
            c.put("folk", folk);
            list.add(c);
        }
        memory.save(tag);
        tag.put("travelers", list);
        ListTag merchants = new ListTag();
        for (Merchant m : this.merchants) merchants.add(saveMerchant(m));
        tag.put("merchants", merchants);
        CompoundTag refugees = new CompoundTag();
        lastRefugees.forEach((k, v) -> refugees.putLong(k.toString(), v));
        tag.put("lastRefugees", refugees);
        tag.putLong("lastDay", lastDay);
        return tag;
    }

    private static RoadsData load(CompoundTag tag, HolderLookup.Provider registries) {
        RoadsData d = new RoadsData();
        d.memory.load(tag);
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
            for (Tag raw2 : c.getList("folk", Tag.TAG_COMPOUND)) {
                CompoundTag f = (CompoundTag) raw2;
                t.folk.add(f.getUUID("u"));
                if (f.contains("record", Tag.TAG_COMPOUND)) t.records.put(f.getUUID("u"), SettlementData.loadPerson(f.getCompound("record")));
            }
            if (c.contains("walker")) t.walker = c.getString("walker");
            if (c.hasUUID("merchant")) t.merchant = c.getUUID("merchant");
            if (c.hasUUID("carrier")) t.carrier = c.getUUID("carrier");
            t.owed = c.getLong("owed");
            d.travelers.add(t);
        }
        for (Tag m : tag.getList("merchants", Tag.TAG_COMPOUND)) d.merchants.add(loadMerchant((CompoundTag) m));
        CompoundTag refugees = tag.getCompound("lastRefugees");
        for (String k : refugees.getAllKeys()) d.lastRefugees.put(UUID.fromString(k), refugees.getLong(k));
        d.lastDay = tag.contains("lastDay") ? tag.getLong("lastDay") : -1;
        return d;
    }

    private static CompoundTag saveMerchant(Merchant m) {
        CompoundTag c = new CompoundTag();
        c.putUUID("id", m.id);
        c.putString("name", m.name);
        c.putString("dim", m.dimension);
        c.putLong("purse", m.purse);
        c.putUUID("town", m.town);
        c.putString("townName", m.townName);
        if (m.leg != null) c.putUUID("leg", m.leg);
        c.putDouble("stayUntil", m.stayUntil);
        c.putInt("trips", m.trips);
        ListTag recent = new ListTag();
        for (UUID u : m.recent) {
            CompoundTag r = new CompoundTag();
            r.putUUID("u", u);
            recent.add(r);
        }
        c.put("recent", recent);
        CompoundTag regard = new CompoundTag();
        m.regard.forEach((k, v) -> regard.putInt(k.toString(), v));
        c.put("regard", regard);
        if (!m.words.isEmpty()) c.put("words", WordHooks.save(m.words));
        return c;
    }

    private static Merchant loadMerchant(CompoundTag c) {
        Merchant m = new Merchant(c.getUUID("id"), c.getString("name"), c.getString("dim"), c.getUUID("town"),
                c.getString("townName"), c.getLong("purse"));
        m.leg = c.hasUUID("leg") ? c.getUUID("leg") : null;
        m.stayUntil = c.getDouble("stayUntil");
        m.trips = c.getInt("trips");
        for (Tag r : c.getList("recent", Tag.TAG_COMPOUND)) m.recent.addLast(((CompoundTag) r).getUUID("u"));
        CompoundTag regard = c.getCompound("regard");
        for (String k : regard.getAllKeys()) m.regard.put(UUID.fromString(k), regard.getInt(k));
        m.words = WordHooks.load(c.getList("words", Tag.TAG_COMPOUND));
        return m;
    }
}
