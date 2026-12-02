package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.Roster;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The Wake Hall's register (docs/characters.md): each account's {@link Roster} of sleepers, kept by the world so it
 * survives every swap of the body. The sleepers' bodies themselves are files ({@link SleeperStore}).
 */
public final class SleeperRegister extends SavedData {
    private static final String NAME = "exile_core_sleepers";

    private final Map<UUID, Roster> rosters = new HashMap<>();

    public static SleeperRegister get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SleeperRegister::new, SleeperRegister::load, null), NAME);
    }

    /** The account's roster, or null when it has never been given one. */
    public Roster find(UUID account) { return rosters.get(account); }

    /** A character's line in whichever register holds it. */
    public java.util.Optional<Roster.Sleeper> sleeper(UUID character) {
        for (Roster r : rosters.values()) {
            java.util.Optional<Roster.Sleeper> s = r.find(character);
            if (s.isPresent()) return s;
        }
        return java.util.Optional.empty();
    }

    /** The account whose register holds this character, or the id itself when none does. */
    public UUID accountOf(UUID character) {
        if (rosters.containsKey(character)) return character;
        for (Map.Entry<UUID, Roster> e : rosters.entrySet()) if (e.getValue().find(character).isPresent()) return e.getKey();
        return character;
    }

    /** The account's roster, made empty when it has none yet. */
    public Roster of(UUID account) {
        setDirty();
        return rosters.computeIfAbsent(account, a -> new Roster());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        rosters.forEach((account, roster) -> {
            CompoundTag r = new CompoundTag();
            r.putUUID("account", account);
            if (roster.awake() != null) r.putUUID("awake", roster.awake());
            ListTag sleepers = new ListTag();
            for (Roster.Sleeper s : roster.sleepers()) sleepers.add(write(s));
            r.put("sleepers", sleepers);
            list.add(r);
        });
        tag.put("rosters", list);
        return tag;
    }

    private static SleeperRegister load(CompoundTag tag, HolderLookup.Provider registries) {
        SleeperRegister reg = new SleeperRegister();
        for (Tag t : tag.getList("rosters", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) t;
            Roster roster = new Roster();
            for (Tag s : r.getList("sleepers", Tag.TAG_COMPOUND)) roster.put(read((CompoundTag) s));
            if (r.hasUUID("awake")) roster.wake(r.getUUID("awake"));
            reg.rosters.put(r.getUUID("account"), roster);
        }
        return reg;
    }

    static CompoundTag write(Roster.Sleeper s) {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", s.id());
        t.putString("name", s.name());
        t.putString("species", s.species());
        t.putString("background", s.background());
        t.putInt("level", s.level());
        t.putString("dim", s.dimension());
        t.putIntArray("pos", new int[]{s.x(), s.y(), s.z()});
        t.putLong("last", s.lastAwake());
        t.putBoolean("created", s.created());
        return t;
    }

    static Roster.Sleeper read(CompoundTag t) {
        int[] pos = t.getIntArray("pos");
        return new Roster.Sleeper(t.getUUID("id"), t.getString("name"), t.getString("species"), t.getString("background"),
                t.getInt("level"), t.getString("dim"), pos.length > 0 ? pos[0] : 0, pos.length > 1 ? pos[1] : 0,
                pos.length > 2 ? pos[2] : 0, t.getLong("last"), t.getBoolean("created"));
    }
}
