package com.cybersicilian.exile_command.squad;

import com.cybersicilian.exile.rules.command.SquadUpkeep;
import com.cybersicilian.exile.rules.command.Squads;
import com.cybersicilian.exile.rules.work.Wages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every town's squads and their soldiers' upkeep, saved with the world (#1049). A town is keyed by
 * {@link SquadTowns#key}: its Commons settlement, else one key per dimension. Squads live here, not in the client,
 * so they outlive the view and a relog, every commander of the town shares them, and members stay members while
 * unloaded. Upkeep is kept per soldier while it is in any squad.
 */
public final class SquadData extends SavedData {
    private static final String NAME = "exile_command_squads";

    private final Map<UUID, Squads> towns = new HashMap<>();
    private final Map<UUID, SquadUpkeep> upkeep = new HashMap<>();

    public static SquadData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(SquadData::new, SquadData::load, null), NAME);
    }

    /** The town's squads, made empty on first use (callers that change them call {@link #setDirty}). */
    public Squads squads(UUID town) {
        return towns.computeIfAbsent(town, k -> new Squads());
    }

    /** Every town with squads, by key. */
    public Map<UUID, Squads> towns() {
        return java.util.Collections.unmodifiableMap(towns);
    }

    /** The town and squad a unit serves in, if any. */
    public Optional<Map.Entry<UUID, Squads.Squad>> find(UUID member) {
        for (Map.Entry<UUID, Squads> t : towns.entrySet()) {
            Optional<Squads.Squad> s = t.getValue().of(member);
            if (s.isPresent()) return Optional.of(Map.entry(t.getKey(), s.get()));
        }
        return Optional.empty();
    }

    /** A soldier's upkeep; a soldier with none (just joined) starts owing today. */
    public SquadUpkeep upkeep(UUID member, long day) {
        return upkeep.computeIfAbsent(member, k -> SquadUpkeep.joined(day));
    }

    public Optional<SquadUpkeep> upkeepIfAny(UUID member) {
        return Optional.ofNullable(upkeep.get(member));
    }

    public void upkeep(UUID member, SquadUpkeep u) {
        upkeep.put(member, u);
        setDirty();
    }

    /** Takes a unit out of whatever squad it is in, and forgets its upkeep. True when it was in one. */
    public boolean leave(UUID member) {
        boolean left = false;
        for (Squads s : towns.values()) left |= s.leave(member);
        if (upkeep.remove(member) != null || left) setDirty();
        return left;
    }

    /** Takes a unit out of any other town's squads, keeping its upkeep (it is joining one of {@code town}'s). */
    public void leaveOtherTowns(UUID town, UUID member) {
        towns.forEach((id, s) -> {
            if (!id.equals(town) && s.leave(member)) setDirty();
        });
    }

    /** Drops the upkeep of anyone no longer in a squad (after a disband, split or refill). */
    public void tidy() {
        java.util.Set<UUID> serving = new java.util.HashSet<>();
        for (Squads s : towns.values()) serving.addAll(s.members());
        if (upkeep.keySet().retainAll(serving)) setDirty();
    }

    // --- saving ---

    static SquadData load(CompoundTag tag, HolderLookup.Provider registries) {
        SquadData d = new SquadData();
        for (Tag t : tag.getList("towns", Tag.TAG_COMPOUND)) {
            CompoundTag town = (CompoundTag) t;
            Squads squads = d.squads(town.getUUID("id"));
            for (Tag q : town.getList("squads", Tag.TAG_COMPOUND)) squads.restore(squad((CompoundTag) q));
        }
        for (Tag t : tag.getList("upkeep", Tag.TAG_COMPOUND)) {
            CompoundTag u = (CompoundTag) t;
            d.upkeep.put(u.getUUID("id"), new SquadUpkeep(account(u.getCompound("food")), account(u.getCompound("pay"))));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        towns.forEach((id, squads) -> {
            if (squads.isEmpty()) return;
            CompoundTag town = new CompoundTag();
            town.putUUID("id", id);
            ListTag qs = new ListTag();
            for (Squads.Squad s : squads.all()) qs.add(squad(s));
            town.put("squads", qs);
            list.add(town);
        });
        tag.put("towns", list);
        ListTag ups = new ListTag();
        upkeep.forEach((id, u) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id);
            c.put("food", account(u.food()));
            c.put("pay", account(u.pay()));
            ups.add(c);
        });
        tag.put("upkeep", ups);
        return tag;
    }

    static CompoundTag squad(Squads.Squad s) {
        CompoundTag c = new CompoundTag();
        c.putInt("n", s.number());
        c.putString("name", s.name());
        ListTag members = new ListTag();
        for (UUID m : s.members()) members.add(NbtUtils.createUUID(m));
        c.put("members", members);
        s.supply().ifPresent(p -> c.putLong("supply", p));
        return c;
    }

    static Squads.Squad squad(CompoundTag c) {
        List<UUID> members = new ArrayList<>();
        for (Tag m : c.getList("members", Tag.TAG_INT_ARRAY)) members.add(NbtUtils.loadUUID(m));
        return new Squads.Squad(c.getInt("n"), c.getString("name"), members,
                c.contains("supply") ? OptionalLong.of(c.getLong("supply")) : OptionalLong.empty());
    }

    private static CompoundTag account(Wages.Account a) {
        CompoundTag c = new CompoundTag();
        c.putLong("paid", a.paidDay());
        c.putLong("missed", a.missedDay());
        c.putInt("streak", a.unpaidStreak());
        return c;
    }

    private static Wages.Account account(CompoundTag c) {
        return new Wages.Account(c.getLong("paid"), c.getLong("missed"), c.getInt("streak"));
    }
}
