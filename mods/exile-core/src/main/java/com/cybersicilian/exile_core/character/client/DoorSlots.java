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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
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
 *
 * <p>A save's register is read and decompressed on {@link #READER}, never on the render thread: a row shows a pending
 * strip until its read lands, and the read is published on the client thread only if that row's entry is still the one
 * that asked. Entries are keyed by folder and stamped with the account and the save's last-played time, so a save that
 * was played, or a switched account, is read again and the rest stay cached (#3081).
 */
public final class DoorSlots {
    /** A sleeper as a list shows it: the register's line, the names of its species and background, and its clothes. */
    public record Card(Roster.Sleeper line, String speciesName, String backgroundName, Map<Place, ItemStack> clothes) {}

    /**
     * An account's characters in one place ({@code save:<folder>} or {@code server:<address>}): how many it may keep,
     * who was awake last, and each kept one in the order they were made. {@code known} is false for a server never
     * visited (nothing to show yet).
     */
    public record View(String place, int slots, @Nullable UUID awake, List<Card> cards, boolean known, boolean pending) {
        static final int DEFAULT_SLOTS = 3;

        View(String place, int slots, @Nullable UUID awake, List<Card> cards, boolean known) {
            this(place, slots, awake, cards, known, false);
        }

        static View unknown(String place) { return new View(place, 1, null, List.of(), false); }

        static View empty(String place) { return new View(place, DEFAULT_SLOTS, null, List.of(), true); }

        /** A save whose register is still being read: blank slots that choose nothing. */
        static View pending(String place) { return new View(place, DEFAULT_SLOTS, null, List.of(), false, true); }

        /** What clicking slot {@code i} asks for: whoever is there, or a new character in an empty slot. */
        SleeperArrival.Choice choice(int i) {
            if (pending) return SleeperArrival.Choice.KEEP;
            if (i >= cards.size()) return known ? new SleeperArrival.Choice(SleeperArrival.Kind.NEW, null) : SleeperArrival.Choice.KEEP;
            Roster.Sleeper s = cards.get(i).line();
            if (s.id().equals(awake) || !s.created()) return SleeperArrival.Choice.KEEP;
            return new SleeperArrival.Choice(SleeperArrival.Kind.WAKE, s.id());
        }
    }

    /** A save's register as read from disk: its slot count and this account's roster, or null when it has none. */
    private record Read(String place, int slots, @Nullable CompoundTag roster) {}

    /** A save's cached rows: the stamp they were read under, the raw read once it lands, and the view drawn now. */
    private static final class Entry {
        final String stamp;
        @Nullable Read read;
        View view;

        Entry(String stamp, View view) {
            this.stamp = stamp;
            this.view = view;
        }
    }

    private static final String CACHE = "sleeper_slots.dat", RETIRING = "sleeper_retiring.dat";
    /** Saves read or being read, by folder; touched only on the client thread. */
    private static final Map<String, Entry> WORLDS = new HashMap<>();
    /** One daemon thread reads save registers in the order rows asked; only visible rows ask. */
    private static final ExecutorService READER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Exile save roster reader");
        t.setDaemon(true);
        return t;
    });
    private static @Nullable CompoundTag servers, retiring;
    private static volatile SleeperArrival.Choice chosen = SleeperArrival.Choice.KEEP;
    /** The place the last join went to, so the list drops only that save's rows when it opens again. */
    private static volatile @Nullable String left;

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
        if (place != null) left = place;
        List<UUID> gone = place == null ? List.of() : List.copyOf(retiring(place));
        if (!gone.isEmpty()) {
            mine().remove(place);   // handed to the place: its register is the truth from here
            saveRetiring();
        }
        return new CharacterNet.Arrival(c, gone);
    }

    /**
     * A list opened (or came back from a failed join): no choice stands, and the save last joined is read afresh. Other
     * saves keep their rows; one played elsewhere since carries a new last-played stamp and is read again anyway.
     */
    public static void reset() {
        chosen = SleeperArrival.Choice.KEEP;
        String place = left;
        left = null;
        if (place != null && place.startsWith("save:")) WORLDS.remove(place.substring("save:".length()));
    }

    /** Deletes a character from a list: it is gone from the lists now and from the place at the next join. */
    static void retire(View v, UUID sleeper) {
        CompoundTag mine = mine();
        ListTag list = mine.getList(v.place(), Tag.TAG_INT_ARRAY);
        list.add(NbtUtils.createUUID(sleeper));
        mine.put(v.place(), list);
        saveRetiring();
        if (!v.place().startsWith("save:")) return;
        Entry e = WORLDS.get(v.place().substring("save:".length()));
        if (e != null && e.read != null) e.view = show(e.read);   // only this save, from the read already in hand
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

    /**
     * The account's characters in a save, from its register file: pending until the read on {@link #READER} lands. Called
     * on the client thread for each visible row, every frame; only a new folder, account or last-played time reads.
     */
    static View world(LevelSummary save) {
        String folder = save.getLevelId();
        UUID account = me();
        String stamp = account + "@" + save.getLastPlayed();
        Entry e = WORLDS.get(folder);
        if (e != null && e.stamp.equals(stamp)) return e.view;
        String place = "save:" + folder;
        Entry asked = new Entry(stamp, View.pending(place));
        WORLDS.put(folder, asked);
        Path file = Minecraft.getInstance().getLevelSource().getBaseDir().resolve(folder).resolve("data")
                .resolve(SleeperRegister.NAME + ".dat");
        CompletableFuture.supplyAsync(() -> readWorld(place, file, account), READER).thenAcceptAsync(read -> {
            if (WORLDS.get(folder) != asked) return;   // reset, replaced or re-stamped meanwhile: a stale read
            asked.read = read;
            asked.view = show(read);
        }, Minecraft.getInstance());
        return asked.view;
    }

    /** Off the render thread: the register's slot count and the account's roster. A missing or unreadable file is empty. */
    private static Read readWorld(String place, Path file, UUID account) {
        if (!Files.isRegularFile(file)) return new Read(place, View.DEFAULT_SLOTS, null);
        try {
            CompoundTag data = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("data");
            int slots = data.contains("slots", Tag.TAG_INT) ? data.getInt("slots") : View.DEFAULT_SLOTS;
            for (Tag t : data.getList("rosters", Tag.TAG_COMPOUND)) {
                CompoundTag r = (CompoundTag) t;
                if (r.hasUUID("account") && r.getUUID("account").equals(account)) return new Read(place, slots, r);
            }
            return new Read(place, slots, null);
        } catch (IOException | RuntimeException e) {
            ExileCore.LOGGER.warn("Could not read the sleepers of {}: {}", place, e.toString());
            return new Read(place, View.DEFAULT_SLOTS, null);
        }
    }

    /** On the client thread: a read as the list shows it, less the characters deleted here. */
    private static View show(Read read) {
        return read.roster() == null ? new View(read.place(), read.slots(), null, List.of(), true)
                : view(read.place(), read.roster(), read.slots());
    }

    /** The account's characters on a server, as it last told us. */
    static View server(ServerData server) {
        String place = "server:" + server.ip;
        try {
            CompoundTag seen = servers().getCompound(server.ip);
            CompoundTag account = seen.getCompound(me().toString());
            if (account.hasUUID("account")) seen = account;
            if (!seen.hasUUID("account") || !seen.getUUID("account").equals(me())) return View.unknown(place);
            CompoundTag r = seen.getCompound("roster");
            return view(place, r, r.contains("slots", Tag.TAG_INT) ? r.getInt("slots") : View.DEFAULT_SLOTS);
        } catch (RuntimeException e) {
            ExileCore.LOGGER.warn("Could not display cached sleepers of {}: {}", place, e.toString());
            return View.unknown(place);
        }
    }

    /** Keeps the roster a server just sent under its address (a save is read from disk instead). */
    public static void remember(CompoundTag roster) {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        if (server == null || Minecraft.getInstance().isLocalServer()) return;
        CompoundTag seen = new CompoundTag();
        seen.putUUID("account", me());
        seen.put("roster", roster);
        CompoundTag byAccount = servers().getCompound(server.ip);
        // Preserve the old single-account cache when upgrading it.
        if (byAccount.hasUUID("account")) {
            CompoundTag legacy = byAccount;
            byAccount = new CompoundTag();
            byAccount.put(legacy.getUUID("account").toString(), legacy);
        }
        byAccount.put(me().toString(), seen);
        servers().put(server.ip, byAccount);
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
        } catch (IOException | RuntimeException e) {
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
