package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.character.Roster;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.character.SleeperArrival;
import com.cybersicilian.exile_core.character.SleeperClothes;
import com.cybersicilian.exile_core.character.SleeperRegister;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelSummary;
import org.jetbrains.annotations.Nullable;

/**
 * The client's half of the door (docs/characters.md § The door): what the world and server lists know of the account's
 * characters in each place, the choice a click on one makes, kept until the server asks who arrives, and the
 * characters deleted from a list, carried out by that place at the next join.
 *
 * <p>A save is read from its own register file ({@code <save>/data/exile_core_sleepers.dat}), so it is always true. A
 * server can't be read before joining, so the roster it sends at every login and change ({@link CharacterNet.Slots})
 * is kept in {@code exile_core/sleeper_slots.dat} under the server's address and shown until the next visit. Deletions
 * wait in {@code exile_core/sleeper_retiring.dat}, by account and place, and the lists leave them out.
 */
public final class DoorSlots {
    /** A sleeper as a list shows it: the register's line, the names of its species and background, and its clothes. */
    public record Card(Roster.Sleeper line, String speciesName, String backgroundName, Map<Place, ItemStack> clothes) {}

    /**
     * An account's characters in one place ({@code save:<folder>} or {@code server:<address>}): how many it may keep,
     * who was awake last, and each kept one in the order they were made. {@code known} is false for a server never
     * visited (nothing to show yet).
     */
    public record View(String place, int slots, @Nullable UUID awake, List<Card> cards, boolean known) {
        static final int DEFAULT_SLOTS = 3;

        static View unknown(String place) { return new View(place, 1, null, List.of(), false); }

        static View empty(String place) { return new View(place, DEFAULT_SLOTS, null, List.of(), true); }

        /** What clicking slot {@code i} asks for: whoever is there, or a new character in an empty slot. */
        SleeperArrival.Choice choice(int i) {
            if (i >= cards.size()) return known ? new SleeperArrival.Choice(SleeperArrival.Kind.NEW, null) : SleeperArrival.Choice.KEEP;
            Roster.Sleeper s = cards.get(i).line();
            if (s.id().equals(awake) || !s.created()) return SleeperArrival.Choice.KEEP;
            return new SleeperArrival.Choice(SleeperArrival.Kind.WAKE, s.id());
        }
    }

    private static final String CACHE = "sleeper_slots.dat", RETIRING = "sleeper_retiring.dat";
    /** Saves read since the world list opened, by folder. */
    private static final Map<String, View> WORLDS = new HashMap<>();
    private static @Nullable CompoundTag servers, retiring;
    private static volatile SleeperArrival.Choice chosen = SleeperArrival.Choice.KEEP;

    private DoorSlots() {}

    /** The character a click chose, for the connection about to start. */
    static void choose(SleeperArrival.Choice choice) { chosen = choice; }

    /**
     * The door's answer: the choice made, once, and the characters deleted here since the last join. A plain join (the
     * play arrow, a double click) keeps whoever was awake, or, if they were deleted, the one awake before them.
     */
    public static CharacterNet.Arrival answer() {
        SleeperArrival.Choice c = chosen;
        chosen = SleeperArrival.Choice.KEEP;
        String place = joining();
        List<UUID> gone = place == null ? List.of() : List.copyOf(retiring(place));
        if (!gone.isEmpty()) {
            mine().remove(place);   // handed to the place: its register is the truth from here
            saveRetiring();
        }
        return new CharacterNet.Arrival(c, gone);
    }

    /** A list opened (or came back from a failed join): no choice stands, and saves are read afresh. */
    public static void reset() {
        chosen = SleeperArrival.Choice.KEEP;
        WORLDS.clear();
    }

    /** Deletes a character from a list: it is gone from the lists now and from the place at the next join. */
    static void retire(View v, UUID sleeper) {
        CompoundTag mine = mine();
        ListTag list = mine.getList(v.place(), Tag.TAG_INT_ARRAY);
        list.add(NbtUtils.createUUID(sleeper));
        mine.put(v.place(), list);
        saveRetiring();
        WORLDS.clear();
    }

    private static UUID me() { return Minecraft.getInstance().getUser().getProfileId(); }

    /** The place a connection now starting goes to: the save the integrated server runs, or the server's address. */
    private static @Nullable String joining() {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer local = mc.getSingleplayerServer();
        if (local != null) return "save:" + local.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        ServerData server = mc.getCurrentServer();
        return server == null ? null : "server:" + server.ip;
    }

    /** The account's characters in a save, from its register file. */
    static View world(LevelSummary save) { return WORLDS.computeIfAbsent(save.getLevelId(), DoorSlots::readWorld); }

    private static View readWorld(String folder) {
        String place = "save:" + folder;
        Path file = Minecraft.getInstance().getLevelSource().getBaseDir().resolve(folder).resolve("data")
                .resolve(SleeperRegister.NAME + ".dat");
        if (!Files.isRegularFile(file)) return View.empty(place);
        try {
            CompoundTag data = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("data");
            int slots = data.contains("slots", Tag.TAG_INT) ? data.getInt("slots") : View.DEFAULT_SLOTS;
            for (Tag t : data.getList("rosters", Tag.TAG_COMPOUND)) {
                CompoundTag r = (CompoundTag) t;
                if (r.hasUUID("account") && r.getUUID("account").equals(me())) return view(place, r, slots);
            }
            return new View(place, slots, null, List.of(), true);
        } catch (IOException | RuntimeException e) {
            ExileCore.LOGGER.warn("Could not read the sleepers of save {}: {}", folder, e.toString());
            return View.empty(place);
        }
    }

    /** The account's characters on a server, as it last told us. */
    static View server(ServerData server) {
        String place = "server:" + server.ip;
        CompoundTag seen = servers().getCompound(server.ip);
        if (!seen.hasUUID("account") || !seen.getUUID("account").equals(me())) return View.unknown(place);
        CompoundTag r = seen.getCompound("roster");
        return view(place, r, r.contains("slots", Tag.TAG_INT) ? r.getInt("slots") : View.DEFAULT_SLOTS);
    }

    /** Keeps the roster a server just sent under its address (a save is read from disk instead). */
    public static void remember(CompoundTag roster) {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        if (server == null || Minecraft.getInstance().isLocalServer()) return;
        CompoundTag seen = new CompoundTag();
        seen.putUUID("account", me());
        seen.put("roster", roster);
        servers().put(server.ip, seen);
        write(servers(), CACHE);
    }

    private static Path file(String name) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve(ExileCore.MODID).resolve(name);
    }

    private static void write(CompoundTag tag, String name) {
        try {
            Path file = file(name);
            Files.createDirectories(file.getParent());
            NbtIo.writeCompressed(tag, file);
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Could not write {}: {}", name, e.toString());
        }
    }

    private static CompoundTag read(String name) {
        Path file = file(name);
        try {
            return Files.isRegularFile(file) ? NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()) : new CompoundTag();
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Could not read {}: {}", name, e.toString());
            return new CompoundTag();
        }
    }

    private static CompoundTag servers() {
        if (servers == null) servers = read(CACHE);
        return servers;
    }

    /** This account's deletions waiting for their place's next join, by place. */
    private static CompoundTag mine() {
        if (retiring == null) retiring = read(RETIRING);
        String account = me().toString();
        if (!retiring.contains(account, Tag.TAG_COMPOUND)) retiring.put(account, new CompoundTag());
        return retiring.getCompound(account);
    }

    private static void saveRetiring() { if (retiring != null) write(retiring, RETIRING); }

    private static Set<UUID> retiring(String place) {
        Set<UUID> ids = new LinkedHashSet<>();
        for (Tag t : mine().getList(place, Tag.TAG_INT_ARRAY)) ids.add(NbtUtils.loadUUID(t));
        return ids;
    }

    /** A roster in the register's shape ({@link SleeperRegister#view}), less the characters deleted here. */
    private static View view(String place, CompoundTag r, int slots) {
        Set<UUID> gone = retiring(place);
        List<Card> cards = new ArrayList<>();
        for (Tag t : r.getList("sleepers", Tag.TAG_COMPOUND)) {
            CompoundTag s = (CompoundTag) t;
            Roster.Sleeper line = SleeperRegister.read(s);
            if (!gone.contains(line.id())) cards.add(new Card(line, s.getString("species_name"), s.getString("background_name"),
                    SleeperClothes.stacks(s.getCompound("clothes"))));
        }
        UUID awake = r.hasUUID("awake") && !gone.contains(r.getUUID("awake")) ? r.getUUID("awake") : null;
        return new View(place, Math.max(Math.max(1, slots), cards.size()), awake, cards, true);
    }
}
