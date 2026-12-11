package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.Folk;
import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Home settlements (docs/characters.md § Home settlements): with its species, a new character picks one of three places
 * in the world where a decent share of the folk are its kind ({@link Folk#offer}). The places come from other mods
 * ({@link Source}: Exile Commons' towns, Exile Legends' settlements of the history). Every character still wakes at the
 * Wake Hall; the home is where it is from. Its folk start friendly (Commons' {@code TownFolk}), and it is written into the
 * character's record of places, so the map, the compass bar and the Ledger show it. Kept per character id.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class Homes {
    /** A character's home: the place's key and name and where it stands. */
    public record Home(String key, String name, String dimension, int x, int z) {}

    /** Where homes come from. */
    @FunctionalInterface
    public interface Source {
        /** The places this source knows of now, each with its folk. */
        List<Folk.Place> places(MinecraftServer server);

        /** A character took one of this source's places as its home (a settlement still to be raised can be planned). */
        default void chosen(MinecraftServer server, Folk.Place place) {}
    }

    /** The key a home has in the record of places the map reads ({@code exile_wilderness:landmarks}). */
    static final String RECORD = "exile_wilderness:landmarks", MARK = "exile_core:home";
    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();
    /** The home each account asked for with its last sheet, until the character it made wakes. */
    private static final Map<UUID, String> PENDING = new ConcurrentHashMap<>();

    private Homes() {}

    public static void register(Source source) {
        SOURCES.add(source);
    }

    /** A character's home, awake or asleep; empty for one made without (before homes, or in a world with no towns). */
    public static Optional<Home> of(MinecraftServer server, UUID character) {
        return Optional.ofNullable(Data.get(server).homes.get(character));
    }

    /** Every place the sources know, by key. */
    private static Map<String, Folk.Place> places(MinecraftServer server) {
        Map<String, Folk.Place> out = new LinkedHashMap<>();
        for (Source s : SOURCES) {
            try {
                for (Folk.Place p : s.places(server)) out.putIfAbsent(p.key(), p);
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("A source of home settlements failed", ex);
            }
        }
        return out;
    }

    /** The three homes the sheet offers each species to this account's next character: the same each time it opens. */
    static Map<String, List<Folk.Place>> offers(ServerPlayer p) {
        Map<String, Folk.Place> places = places(p.getServer());
        Map<String, List<Folk.Place>> out = new HashMap<>();
        long seed = seed(p);
        BlockPos hall = p.getServer().overworld().getSharedSpawnPos();
        String overworld = Level.OVERWORLD.location().toString();
        // Nearest the hall first: a species no place holds is still offered the closest homes, to live as a stranger.
        List<Folk.Place> nearest = places.values().stream()
                .sorted(java.util.Comparator.comparingDouble((Folk.Place pl) -> pl.dimension().equals(overworld)
                        ? Math.hypot(pl.x() - hall.getX(), pl.z() - hall.getZ()) : Double.MAX_VALUE).thenComparing(Folk.Place::key))
                .toList();
        for (Species s : CharacterTable.species().values()) {
            List<Folk.Place> offered = new ArrayList<>(Folk.offer(places.values(), s.id(), seed, Folk.OFFERED));
            for (Folk.Place pl : nearest) {
                if (offered.size() >= Folk.OFFERED) break;
                if (!offered.contains(pl)) offered.add(pl);
            }
            out.put(s.id(), List.copyOf(offered));
        }
        return out;
    }

    private static long seed(ServerPlayer p) {
        UUID account = p.getUUID();
        com.cybersicilian.exile.rules.character.Roster roster = SleeperRegister.get(p.getServer()).find(account);
        int made = roster == null ? 0 : roster.sleepers().size();
        return Folk.seed(p.getServer().overworld().getSeed(), account.getMostSignificantBits() ^ account.getLeastSignificantBits() ^ made * 31L);
    }

    /** The home the account's sheet chose ("" for none), taken when the character it makes wakes. */
    static void ask(ServerPlayer p, String key) {
        if (key.isEmpty()) PENDING.remove(p.getUUID());
        else PENDING.put(p.getUUID(), key);
    }

    @SubscribeEvent
    public static void onWoke(SleeperWokeEvent e) {
        String key = PENDING.remove(e.player().getUUID());
        if (!e.fresh() || key == null) return;
        ServerPlayer p = e.player();
        Species species = Characters.species(p);
        if (species == null) return;
        MinecraftServer server = p.getServer();
        for (Source source : SOURCES) {
            Optional<Folk.Place> place = source.places(server).stream()
                    .filter(pl -> pl.key().equals(key)).findFirst();   // a stranger's home too (offers tops up)
            if (place.isEmpty()) continue;
            settle(p, e.character(), place.get());
            source.chosen(server, place.get());
            return;
        }
        ExileCore.LOGGER.warn("{}'s home {} is no longer among the places", p.getGameProfile().getName(), key);
    }

    /** Makes a place the character's home and marks it in the character's record of places. */
    private static void settle(ServerPlayer p, UUID character, Folk.Place place) {
        Data data = Data.get(p.getServer());
        data.homes.put(character, new Home(place.key(), place.name(), place.dimension(), place.x(), place.z()));
        data.setDirty();
        CompoundTag all = p.getPersistentData().getCompound(RECORD);
        CompoundTag entry = new CompoundTag();
        entry.putString("name", place.name());
        entry.putString("kind", "village");
        entry.putBoolean("home", true);
        entry.putInt("x", place.x());
        entry.putInt("y", p.serverLevel().getSeaLevel());
        entry.putInt("z", place.z());
        entry.putLong("day", p.level().getDayTime() / 24000L);
        // The record's dimension, absent in the overworld (#2760): a home below is drawn on that dimension's maps.
        if (!place.dimension().equals(Level.OVERWORLD.location().toString())) entry.putString("dim", place.dimension());
        all.put(MARK, entry);
        p.getPersistentData().put(RECORD, all);
    }

    /** How far a place is from the Wake Hall (the world spawn), in blocks; -1 in another dimension. */
    static int distance(MinecraftServer server, Folk.Place place) {
        if (!place.dimension().equals(Level.OVERWORLD.location().toString())) return -1;
        BlockPos hall = server.overworld().getSharedSpawnPos();
        return (int) Math.round(Math.hypot(place.x() - hall.getX(), place.z() - hall.getZ()));
    }

    /** Which way a place lies from the Wake Hall, as a compass point ("n", "ne", ... "nw"). */
    static String bearing(MinecraftServer server, Folk.Place place) {
        BlockPos hall = server.overworld().getSharedSpawnPos();
        double deg = Math.toDegrees(Math.atan2(place.x() - hall.getX(), hall.getZ() - place.z()));
        String[] points = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        return points[(int) Math.floorMod(Math.round(deg / 45.0), 8L)];
    }

    /** Each character's home, by character id. */
    static final class Data extends SavedData {
        private static final String NAME = "exile_core_homes";
        final Map<UUID, Home> homes = new HashMap<>();

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null), NAME);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag all = new CompoundTag();
            homes.forEach((id, h) -> {
                CompoundTag t = new CompoundTag();
                t.putString("key", h.key());
                t.putString("name", h.name());
                t.putString("dim", h.dimension());
                t.putInt("x", h.x());
                t.putInt("z", h.z());
                all.put(id.toString(), t);
            });
            tag.put("homes", all);
            return tag;
        }

        private static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            CompoundTag all = tag.getCompound("homes");
            for (String id : all.getAllKeys()) {
                CompoundTag t = all.getCompound(id);
                d.homes.put(UUID.fromString(id), new Home(t.getString("key"), t.getString("name"), t.getString("dim"), t.getInt("x"), t.getInt("z")));
            }
            return d;
        }
    }

    /** For the sheet: every offer as lines, one per species and place. */
    static List<CharacterNet.HomeLine> lines(ServerPlayer p) {
        List<CharacterNet.HomeLine> out = new ArrayList<>();
        MinecraftServer server = p.getServer();
        offers(p).forEach((species, places) -> places.forEach(pl -> out.add(new CharacterNet.HomeLine(species, pl.key(),
                pl.name(), distance(server, pl), bearing(server, pl), pl.folk()))));
        return out;
    }
}
