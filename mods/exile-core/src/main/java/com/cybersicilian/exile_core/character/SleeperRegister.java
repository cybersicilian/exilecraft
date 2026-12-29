package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.character.Roster;
import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile_core.skills.SkillTable;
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
 *
 * <p>The saved file doubles as the world list's view of a save ({@code character/client/DoorSlots}): each line carries
 * the sleeper's look, the clothes it wore last ({@link SleeperClothes}) and the names of its species and background,
 * and the file the world's sleeper count, so the title screen can draw an account's characters without starting the
 * world.
 */
public final class SleeperRegister extends SavedData {
    /** The file's name under {@code <world>/data/}. */
    public static final String NAME = "exile_core_sleepers";

    private final Map<UUID, Roster> rosters = new HashMap<>();
    private final Map<UUID, Long> pendingDraws = new HashMap<>();

    long drawSeed(UUID account) {
        return pendingDraws.computeIfAbsent(account, key -> {
            setDirty();
            return java.util.concurrent.ThreadLocalRandom.current().nextLong();
        });
    }

    void finishDraw(UUID account) {
        pendingDraws.remove(account);
        setDirty();
    }

    /** What each character last wore in its vanity places ({@link SleeperClothes}), saved on its line for the door cards. */
    private final Map<UUID, CompoundTag> clothes = new HashMap<>();
    /** How many sleepers an account may keep here, as the server config stood when last seen. */
    private int slots = 3;

    // Keep this out of view() and roster packets. The server can recognise a name without reading a body file.
    private final java.util.Set<UUID> protectedNames = new java.util.HashSet<>();

    void gossipProof(UUID id, boolean protect) {
        if (protect ? protectedNames.add(id) : protectedNames.remove(id)) setDirty();
    }

    public boolean protectedSubject(java.util.function.Predicate<Roster.Sleeper> mentioned) {
        if (protectedNames.isEmpty()) return false;
        for (var roster : rosters.values())
            for (var sleeper : roster.sleepers())
                if (protectedNames.contains(sleeper.id()) && mentioned.test(sleeper)) return true;
        return false;
    }

    public static SleeperRegister get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SleeperRegister::new, SleeperRegister::load, null), NAME);
    }

    /** Every account's roster (the realm turn reports every character, #2309). */
    public java.util.Collection<Roster> rosters() { return java.util.Collections.unmodifiableCollection(rosters.values()); }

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

    /** Notes what a character wears now, as its line will show it on the world and server lists' cards. */
    void dress(UUID character, CompoundTag worn) {
        if (worn.equals(clothes.get(character))) return;
        if (worn.isEmpty()) clothes.remove(character);
        else clothes.put(character, worn);
        setDirty();
    }

    /** Notes the sleeper count (the server config) for the world list. */
    void slots(int count) {
        if (count == slots) return;
        slots = count;
        setDirty();
    }

    /**
     * One account's roster as the world and server lists read it: the sleeper count, who is awake and every line.
     * The same shape is saved per account (with its {@code account}) and sent to the client ({@code CharacterNet.Slots}).
     */
    public CompoundTag view(UUID account) {
        Roster roster = rosters.get(account);
        CompoundTag r = roster == null ? new CompoundTag() : rosterTag(roster);
        r.putInt("slots", slots);
        return r;
    }

    private CompoundTag rosterTag(Roster roster) {
        CompoundTag r = new CompoundTag();
        if (roster.awake() != null) r.putUUID("awake", roster.awake());
        ListTag sleepers = new ListTag();
        for (Roster.Sleeper s : roster.sleepers()) {
            CompoundTag line = write(s);
            CompoundTag worn = clothes.get(s.id());
            if (worn != null) line.put("clothes", worn.copy());
            sleepers.add(line);
        }
        r.put("sleepers", sleepers);
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        rosters.forEach((account, roster) -> {
            CompoundTag r = rosterTag(roster);
            r.putUUID("account", account);
            Long draw = pendingDraws.get(account);
            if (draw != null) r.putLong("trait_draw", draw);
            list.add(r);
        });
        tag.put("rosters", list);
        var names = new ListTag();
        for (var id : protectedNames) names.add(net.minecraft.nbt.NbtUtils.createUUID(id));
        tag.put("protected_names", names);
        tag.putInt("slots", slots);
        return tag;
    }

    private static SleeperRegister load(CompoundTag tag, HolderLookup.Provider registries) {
        SleeperRegister reg = new SleeperRegister();
        for (var id : tag.getList("protected_names", Tag.TAG_INT_ARRAY))
            if (((net.minecraft.nbt.IntArrayTag) id).size() == 4) reg.protectedNames.add(net.minecraft.nbt.NbtUtils.loadUUID(id));
        if (tag.contains("slots", Tag.TAG_INT)) reg.slots = tag.getInt("slots");
        for (Tag t : tag.getList("rosters", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) t;
            Roster roster = new Roster();
            for (Tag s : r.getList("sleepers", Tag.TAG_COMPOUND)) {
                Roster.Sleeper line = read((CompoundTag) s);
                roster.put(line);
                CompoundTag worn = ((CompoundTag) s).getCompound("clothes");
                if (!worn.isEmpty()) reg.clothes.put(line.id(), worn);
            }
            if (r.hasUUID("awake")) roster.wake(r.getUUID("awake"));
            reg.rosters.put(r.getUUID("account"), roster);
            if (r.contains("trait_draw", Tag.TAG_LONG)) reg.pendingDraws.put(r.getUUID("account"), r.getLong("trait_draw"));
        }
        return reg;
    }

    public static CompoundTag write(Roster.Sleeper s) {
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
        if (!s.look().own()) t.put("look", CharacterData.lookTag(s.look()));
        // Names for the world list, which can't read the server's tables: as they stood when this was written.
        Species sp = CharacterTable.species().get(s.species());
        Background bg = SkillTable.backgrounds().get(s.background());
        if (sp != null) t.putString("species_name", sp.name());
        if (bg != null) t.putString("background_name", bg.name());
        return t;
    }

    public static Roster.Sleeper read(CompoundTag t) {
        int[] pos = t.getIntArray("pos");
        return new Roster.Sleeper(t.getUUID("id"), t.getString("name"), t.getString("species"), t.getString("background"),
                t.getInt("level"), t.getString("dim"), pos.length > 0 ? pos[0] : 0, pos.length > 1 ? pos[1] : 0,
                pos.length > 2 ? pos[2] : 0, t.getLong("last"), t.getBoolean("created"), CharacterData.lookIn(t));
    }
}
