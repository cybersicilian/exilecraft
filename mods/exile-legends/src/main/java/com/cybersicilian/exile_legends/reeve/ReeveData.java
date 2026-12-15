package com.cybersicilian.exile_legends.reeve;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Each town's reeve, the asks and bounties on its notice board, and every ask ever met (as ledger objectives). */
public final class ReeveData extends SavedData {
    private static final String NAME = "exile_legends_reeve";

    final Map<UUID, UUID> reeves = new HashMap<>();
    final List<Ask> asks = new ArrayList<>();
    /** The rare-creature bounties standing on the boards (#1177, {@link Bounties}). */
    final List<Bounty> bounties = new ArrayList<>();
    final Set<String> met = new HashSet<>();
    /** Who took each clear-the-lair ask on (#2939, {@link LairAsks}), by its id; the asks themselves are the raid save's. */
    final Map<String, Set<UUID>> lairTakers = new HashMap<>();
    /** Wanted posters each character cleared for each town, keyed "town/character" ({@link Posters}, #1501). */
    final Map<String, Integer> postersCleared = new HashMap<>();
    /** The day each town last paid each such character a retainer (or, before the first, the day of their poster). */
    final Map<String, Long> retainerPaid = new HashMap<>();
    /** The day each town was last struck by each kind of disaster, keyed "town/kind" (relief/ReliefHooks). */
    final Map<String, Long> struck = new HashMap<>();
    long nextId = 1;

    public static ReeveData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ReeveData::new, ReeveData::load, null), NAME);
    }

    @Nullable
    public UUID reeve(UUID town) {
        return reeves.get(town);
    }

    public List<Ask> open(UUID town) {
        return asks.stream().filter(a -> a.town.equals(town)).toList();
    }

    /** The reeve's own asks for a town, without relief. */
    public List<Ask> ordinary(UUID town) {
        return asks.stream().filter(a -> a.town.equals(town) && !a.isRelief()).toList();
    }

    /** The relief asks standing for a town. */
    public List<Ask> relief(UUID town) {
        return asks.stream().filter(a -> a.town.equals(town) && a.isRelief()).toList();
    }

    public List<Ask> asks() {
        return asks;
    }

    /** The bounties standing for a town, oldest first. */
    public List<Bounty> bounties(UUID town) {
        return bounties.stream().filter(b -> b.town.equals(town)).toList();
    }

    public List<Bounty> bounties() {
        return bounties;
    }

    public Map<String, Long> struck() {
        return struck;
    }

    /** For a Commons ServiceGate context: has this ask (by its ledger objective) been met? */
    public boolean objectiveDone(String objective) {
        return met.contains(objective);
    }

    public String newId() {
        setDirty();
        return Long.toString(nextId++, 36);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag r = new CompoundTag();
        reeves.forEach((town, person) -> r.putUUID(town.toString(), person));
        tag.put("reeves", r);
        ListTag list = new ListTag();
        for (Ask a : asks) {
            CompoundTag t = new CompoundTag();
            t.putString("id", a.id);
            t.putUUID("town", a.town);
            t.putString("commodity", a.commodity);
            t.putInt("amount", a.amount);
            t.putInt("delivered", a.delivered);
            t.putLong("posted", a.posted);
            t.putLong("due", a.due);
            if (a.relief != null) t.putString("relief", a.relief);
            CompoundTag g = new CompoundTag();
            a.givers.forEach((who, n) -> g.putInt(who.toString(), n));
            if (!g.isEmpty()) t.put("givers", g);
            ListTag takers = new ListTag();
            a.takers.forEach(who -> takers.add(StringTag.valueOf(who.toString())));
            if (!takers.isEmpty()) t.put("takers", takers);
            list.add(t);
        }
        tag.put("asks", list);
        ListTag hunts = new ListTag();
        for (Bounty b : bounties) {
            CompoundTag t = new CompoundTag();
            t.putString("id", b.id);
            t.putUUID("town", b.town);
            t.putString("species", b.species);
            t.putLong("copper", b.copper);
            t.putLong("posted", b.posted);
            t.putLong("due", b.due);
            if (b.seen != null) t.putLong("seen", b.seen.asLong());
            ListTag takers = new ListTag();
            b.takers.forEach(who -> takers.add(StringTag.valueOf(who.toString())));
            if (!takers.isEmpty()) t.put("takers", takers);
            hunts.add(t);
        }
        tag.put("bounties", hunts);
        CompoundTag lairs = new CompoundTag();
        lairTakers.forEach((id, who) -> {
            ListTag l = new ListTag();
            who.forEach(u -> l.add(StringTag.valueOf(u.toString())));
            if (!l.isEmpty()) lairs.put(id, l);
        });
        tag.put("lairTakers", lairs);
        ListTag done = new ListTag();
        met.forEach(m -> done.add(StringTag.valueOf(m)));
        tag.put("met", done);
        tag.putLong("nextId", nextId);
        CompoundTag st = new CompoundTag();
        struck.forEach(st::putLong);
        tag.put("struck", st);
        CompoundTag cleared = new CompoundTag();
        postersCleared.forEach(cleared::putInt);
        tag.put("postersCleared", cleared);
        CompoundTag retained = new CompoundTag();
        retainerPaid.forEach(retained::putLong);
        tag.put("retainerPaid", retained);
        return tag;
    }

    private static ReeveData load(CompoundTag tag, HolderLookup.Provider registries) {
        ReeveData d = new ReeveData();
        CompoundTag r = tag.getCompound("reeves");
        for (String k : r.getAllKeys()) d.reeves.put(UUID.fromString(k), r.getUUID(k));
        for (Tag raw : tag.getList("asks", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            Ask a = new Ask(t.getString("id"), t.getUUID("town"), t.getString("commodity"), t.getInt("amount"),
                    t.getLong("posted"), t.getLong("due"), t.contains("relief") ? t.getString("relief") : null);
            a.delivered = t.getInt("delivered");
            CompoundTag g = t.getCompound("givers");
            for (String k : g.getAllKeys()) a.givers.put(UUID.fromString(k), g.getInt(k));
            for (Tag who : t.getList("takers", Tag.TAG_STRING)) a.takers.add(UUID.fromString(who.getAsString()));
            d.asks.add(a);
        }
        for (Tag raw : tag.getList("bounties", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            Bounty b = new Bounty(t.getString("id"), t.getUUID("town"), t.getString("species"), t.getLong("copper"),
                    t.getLong("posted"), t.getLong("due"), t.contains("seen") ? BlockPos.of(t.getLong("seen")) : null);
            for (Tag who : t.getList("takers", Tag.TAG_STRING)) b.takers.add(UUID.fromString(who.getAsString()));
            d.bounties.add(b);
        }
        CompoundTag lairs = tag.getCompound("lairTakers");
        for (String id : lairs.getAllKeys()) {
            Set<UUID> who = new java.util.LinkedHashSet<>();
            for (Tag u : lairs.getList(id, Tag.TAG_STRING)) who.add(UUID.fromString(u.getAsString()));
            d.lairTakers.put(id, who);
        }
        for (Tag m : tag.getList("met", Tag.TAG_STRING)) d.met.add(m.getAsString());
        d.nextId = Math.max(1, tag.getLong("nextId"));
        CompoundTag st = tag.getCompound("struck");
        for (String k : st.getAllKeys()) d.struck.put(k, st.getLong(k));
        CompoundTag cleared = tag.getCompound("postersCleared");
        for (String k : cleared.getAllKeys()) d.postersCleared.put(k, cleared.getInt(k));
        CompoundTag retained = tag.getCompound("retainerPaid");
        for (String k : retained.getAllKeys()) d.retainerPaid.put(k, retained.getLong(k));
        return d;
    }
}
