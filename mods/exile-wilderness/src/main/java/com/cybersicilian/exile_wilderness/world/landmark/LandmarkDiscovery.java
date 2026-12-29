package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Privileged;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.world.capital.CapitalPiece;
import com.cybersicilian.exile_wilderness.world.capital.CapitalStructure;
import com.cybersicilian.exile_wilderness.world.places.Discoveries;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.cybersicilian.exile_wilderness.world.places.PrivilegedPlaces;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Walking into a landmark (ours, or another mod's structure on the adopted list) for the first time rings a low
 * bell, and records it on the player
 * (persistent data "exile_wilderness:landmarks": origin -> {name, kind, x, y, z, below?, dim?}), which is what the map and the
 * Ledger read to mark discovered places. {@value #DIM} is the dimension a place lies in, written only out of the
 * overworld (#2760): its x, y and z are that dimension's own (the Undergarden's at 1:4 under the globe), so a reader
 * compares a record only with places in the same dimension ({@link #in}).
 */
public final class LandmarkDiscovery {
    public static final String KEY = "exile_wilderness:landmarks";
    /** A record's dimension id; absent in the overworld (#2760). */
    public static final String DIM = "dim";

    private LandmarkDiscovery() {
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 0) {
            return;
        }
        RecordDims.place(player); // records from before #2760 get their dimension, once (#2766)
        ChaosIslands.tick(player); // Draconic Evolution's isles, found by DE's grid (#3293)
        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Map<ResourceLocation, AdoptedLandmarks.Entry> adopted = AdoptedLandmarks.get(level.getServer());
        WalledPlaces.tick(player); // any other structure with walled ground
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            ResourceLocation id = registry.getKey(structure);
            AdoptedLandmarks.Entry entry = id == null ? null : adopted.get(id);
            if (!(structure instanceof LandmarkStructure) && !(structure instanceof CapitalStructure) && entry == null) {
                continue;
            }
            StructureStart start = level.structureManager().getStructureWithPieceAt(pos, structure);
            if (!start.isValid()) {
                continue;
            }
            if (entry != null) {
                discoverAdopted(player, id, entry, start);
                return;
            }
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof LandmarkPiece lp) {
                    discover(player, lp, start.getChunkPos());
                    return;
                }
                if (piece instanceof CapitalPiece cp) {
                    discover(player, Long.toString(cp.origin().asLong()), cp.name(), "capital_" + cp.style(), cp.origin(), start.getChunkPos());
                    return;
                }
            }
        }
    }

    /** Another mod's structure: named from its start and the world seed, so every player sees the same name. */
    static void discoverAdopted(ServerPlayer player, ResourceLocation id, AdoptedLandmarks.Entry entry, StructureStart start) {
        BlockPos at = start.getBoundingBox().getCenter();
        String key = WalledPlaces.key(id, start);
        CompoundTag all = player.getPersistentData().getCompound(KEY);
        if (found(all, key)) {
            return;
        }
        long seed = player.serverLevel().getSeed() ^ start.getChunkPos().toLong() * 0x9E3779B97F4A7C15L ^ id.hashCode();
        RandomSource rnd = RandomSource.create(seed);
        String name = LandmarkNames.claim("landmark:" + key, String.format(entry.titles().get(rnd.nextInt(entry.titles().size())),
                LandmarkNames.name(entry.culture(), rnd)), entry.culture(), entry.titles(), seed);
        record(player, all, key, name, id.toString(), at);
        announce(player, name, Discoveries.credit(player, key, "landmark", at, Component.literal("Landmark")));
    }

    /** The name another mod's structure or a walled place already holds: one that somebody has found. */
    static Optional<String> held(ResourceLocation id, StructureStart start) {
        return Optional.ofNullable(Places.names().held("landmark:" + WalledPlaces.key(id, start)));
    }

    static void discover(ServerPlayer player, LandmarkPiece lp, ChunkPos start) {
        if (!lp.kind().announce) {
            return; // the wayside: found, not mapped
        }
        discover(player, Long.toString(lp.origin().asLong()), lp.name(), lp.kind().id(), lp.origin(), start);
    }

    /** Records and announces a named place the first time this player stands in it (a landmark, a capital). */
    static void discover(ServerPlayer player, String id, String name, String kind, BlockPos origin, ChunkPos start) {
        CompoundTag all = player.getPersistentData().getCompound(KEY);
        if (found(all, id)) {
            return;
        }
        Charting.found(all, start); // a charted entry gives way to the found one
        record(player, all, id, name, kind, origin);
        announce(player, name, Discoveries.credit(player, id, "landmark", origin, Component.literal("Landmark")));
    }

    /** Whether the record holds {@code key} as found: a charted entry (a book's, or a party's welcome) is not found yet. */
    public static boolean found(CompoundTag all, String key) {
        return all.contains(key) && !all.getCompound(key).getBoolean("charted");
    }

    /**
     * Social's Warm Welcome (Exile Core, #2104): the places {@code host} has on their map that {@code joiner} has not
     * go onto the joiner's, charted, so the map and compass bar show them and walking in still finds them.
     */
    public static void share(ServerPlayer host, ServerPlayer joiner) {
        CompoundTag from = host.getPersistentData().getCompound(KEY), to = joiner.getPersistentData().getCompound(KEY);
        boolean any = false;
        for (String key : from.getAllKeys()) {
            CompoundTag entry = from.getCompound(key);
            if (entry.getBoolean("home") || key.equals("exile_core:home")
                    || (!key.startsWith("charted@") && Discoveries.firstBy(host.server, key) == null)) continue;
            if (to.contains(key)) {
                continue;
            }
            CompoundTag e = entry.copy();
            e.putBoolean("charted", true);
            to.put(key, e);
            any = true;
        }
        if (any) {
            joiner.getPersistentData().put(KEY, to);
        }
    }

    /** Records a place on the player under all's key (the map's record): name, kind, position, day. */
    public static void record(ServerPlayer player, CompoundTag all, String key, String name, String kind, BlockPos at) {
        record(player, all, key, name, kind, at, 0);
    }

    /**
     * As {@link #record}, for a place below the ground: {@code at} is its way in and {@code below} how many blocks
     * under it the place lies ("below", read by the map's mark and the Ledger, #2753); 0 for a place on the ground.
     */
    public static void record(ServerPlayer player, CompoundTag all, String key, String name, String kind, BlockPos at, int below) {
        CompoundTag entry = new CompoundTag();
        entry.putString("name", name);
        String in = regionOf(player, at);
        if (in != null) { // places nest: a landmark or village lies in a region
            entry.putString("in", in);
        }
        entry.putString("kind", kind);
        entry.putInt("x", at.getX());
        entry.putInt("y", at.getY());
        entry.putInt("z", at.getZ());
        if (below > 0) {
            entry.putInt("below", below);
        }
        entry.putLong("day", player.level().getDayTime() / 24000L);
        if (player.level().dimension() != Level.OVERWORLD) {
            entry.putString(DIM, player.level().dimension().location().toString());
        }
        all.put(key, entry);
        player.getPersistentData().put(KEY, all);
    }

    /**
     * No title card (#247): a low bell for this player alone, the sound of arriving somewhere. The name and kind are
     * written down by {@link #record} and read where they belong, the map and the Ledger.
     */
    private static void announce(ServerPlayer player) {
        player.playNotifySound(SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 0.6f, 0.7f);
    }

    /**
     * The discovery of a named place (places/PlaceDiscovery). Since #247 there is no title card: the name and kind
     * are recorded, so this only rings the arrival bell; the arguments stay for callers that may show them in the Ledger.
     */
    public static void announce(ServerPlayer player, String name, Component kind) {
        announce(player);
    }

    /**
     * The region a spot lies in, if its name is known yet (it is worked out off-thread), or null where no geography
     * lies under the level (the Welkin's summits lie in the overworld's regions).
     */
    public static String regionOf(ServerPlayer player, BlockPos at) {
        Geography g = Places.under(player.serverLevel());
        if (g == null) {
            return null;
        }
        // A privileged place stands for the region it lies in (docs/grove-of-einhar.md).
        return PrivilegedPlaces.at(at.getX(), at.getZ()).map(Privileged::name)
                .or(() -> g.regionNow(at.getX(), at.getZ()).map(Region::title)).orElse(null);
    }

    /** Whether a record (of places or landmarks) lies in this dimension: one with no {@value #DIM} lies in the overworld. */
    public static boolean in(CompoundTag entry, ResourceKey<Level> level) {
        return entry.contains(DIM) ? entry.getString(DIM).equals(level.location().toString()) : level == Level.OVERWORLD;
    }

    /**
     * A village's key in the record and the server's firsts: {@code village@<chunk>} in the overworld, as it always was,
     * and {@code village@<dimension>@<chunk>} elsewhere, so an Undergarden town never takes the key of an overworld
     * village in the same chunk of its own map (#2760).
     */
    public static String villageKey(ResourceKey<Level> level, ChunkPos start) {
        return level == Level.OVERWORLD ? "village@" + start.toLong() : "village@" + level.location() + "@" + start.toLong();
    }

    /** The key of the found landmark or village the player stands in, innermost first, or null. */
    public static String keyHere(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();
        CompoundTag all = player.getPersistentData().getCompound(KEY);
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            ResourceLocation id = registry.getKey(structure);
            StructureStart whole = level.structureManager().getStructureAt(pos, structure); // a court lies between its pieces
            if (id != null && whole.isValid() && all.contains(WalledPlaces.key(id, whole))) {
                return WalledPlaces.key(id, whole);
            }
            StructureStart start = level.structureManager().getStructureWithPieceAt(pos, structure);
            if (!start.isValid()) {
                continue;
            }
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof LandmarkPiece lp && all.contains(Long.toString(lp.origin().asLong()))) {
                    return Long.toString(lp.origin().asLong());
                }
            }
        }
        StructureStart village = level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
        String key = village.isValid() ? villageKey(level.dimension(), village.getChunkPos()) : null;
        return key != null && all.contains(key) ? key : null;
    }

    /**
     * The name of the mapped landmark a place lies in, whoever stands there, or empty: what the Chronicle calls the
     * place before its region (#157, through {@code LandSurveyor.landmarkAt}): a landmark of ours, or another mod's
     * structure or walled place once somebody has found it. Wayside finds are not named.
     */
    public static Optional<String> nameAt(ServerLevel level, BlockPos pos) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            if (!(structure instanceof LandmarkStructure)) {
                ResourceLocation id = registry.getKey(structure);
                StructureStart whole = level.structureManager().getStructureAt(pos, structure);
                Optional<String> name = id == null || !whole.isValid() ? Optional.empty() : held(id, whole);
                if (name.isPresent()) {
                    return name;
                }
                continue;
            }
            StructureStart start = level.structureManager().getStructureWithPieceAt(pos, structure);
            if (!start.isValid()) {
                continue;
            }
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof LandmarkPiece lp && lp.kind().announce && !lp.name().isBlank()) {
                    return Optional.of(lp.name());
                }
            }
        }
        return Optional.empty();
    }

    /** The name of {@link #keyHere}, or null. */
    public static String nameHere(ServerPlayer player, String key) {
        return key == null ? null : player.getPersistentData().getCompound(KEY).getCompound(key).getString("name");
    }
}
