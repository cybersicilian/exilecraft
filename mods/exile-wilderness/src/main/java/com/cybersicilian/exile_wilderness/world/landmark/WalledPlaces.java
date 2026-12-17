package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Enclosure;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Any place within walls that world generation built is a location (Ian, 2026-12-17), listed or not: standing in a
 * structure's walled ground or a room of some size ({@link Enclosure}, read from the blocks that stand there) finds it
 * as an adopted landmark is found, with a name in the same register. What sort of name comes from the words of the
 * structure's id (data/exile_wilderness/landmarks/walled.json, first match wins). Our own landmarks, the adopted ones
 * and villages name themselves.
 */
public final class WalledPlaces {
    static final ResourceLocation CONFIG = ExileWilderness.id("landmarks/walled.json");
    /** How far round the player a plan reaches, and how far they walk before another is drawn. */
    private static final int REACH = 64, STRIDE = 6;

    /** One line of the list: an id holding any of the words takes this name; no words take every id left. */
    private record Rule(List<String> words, AdoptedLandmarks.Entry entry) {
        boolean fits(String path) {
            return words.isEmpty() || words.stream().anyMatch(path::contains);
        }
    }

    private static final Map<MinecraftServer, List<Rule>> CACHE = new WeakHashMap<>();
    /** Where each player last had a plan drawn. */
    private static final Map<ServerPlayer, BlockPos> LOOKED = new WeakHashMap<>();

    private WalledPlaces() {
    }

    /** The key a structure's start has in the records and the register of names. */
    static String key(ResourceLocation id, StructureStart start) {
        return id + "@" + start.getChunkPos().toLong();
    }

    /** Finds the walled place this player stands in, if it is one and they have not found it yet. */
    static void tick(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();
        BlockPos last = LOOKED.get(player);
        if (player.isSpectator() || last != null && last.distSqr(pos) < STRIDE * STRIDE) {
            return;
        }
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            ResourceLocation id = registry.getKey(structure);
            Optional<AdoptedLandmarks.Entry> entry = id == null ? Optional.empty() : entry(level, registry.wrapAsHolder(structure), id);
            if (entry.isEmpty()) {
                continue;
            }
            StructureStart start = level.structureManager().getStructureAt(pos, structure);
            if (!start.isValid() || LandmarkDiscovery.found(player.getPersistentData().getCompound(LandmarkDiscovery.KEY), key(id, start))) {
                continue;
            }
            LOOKED.put(player, pos);
            // One player's finding settles it for the world: the place holds its name, and nobody measures it again.
            if (LandmarkDiscovery.held(id, start).isPresent() || within(level, pos, start.getBoundingBox())) {
                LandmarkDiscovery.discoverAdopted(player, id, entry.get(), start);
                return;
            }
        }
    }

    /** How a structure would be named, or empty for one that names itself (ours, adopted, a village). */
    private static Optional<AdoptedLandmarks.Entry> entry(ServerLevel level, Holder<Structure> structure, ResourceLocation id) {
        if (structure.value() instanceof LandmarkStructure || structure.value() instanceof com.cybersicilian.exile_wilderness.world.capital.CapitalStructure
                || structure.is(StructureTags.VILLAGE) || AdoptedLandmarks.get(level.getServer()).containsKey(id)) {
            return Optional.empty();
        }
        return rules(level.getServer()).stream().filter(r -> r.fits(id.getPath())).findFirst().map(Rule::entry);
    }

    /** Whether the ground at {@code pos} lies within the walls of a structure filling {@code box}; only loaded chunks are read. */
    static boolean within(ServerLevel level, BlockPos pos, BoundingBox box) {
        int x0 = Math.max(box.minX() - 2, pos.getX() - REACH), x1 = Math.min(box.maxX() + 2, pos.getX() + REACH);
        int z0 = Math.max(box.minZ() - 2, pos.getZ() - REACH), z1 = Math.min(box.maxZ() + 2, pos.getZ() + REACH);
        byte[][] plan = new byte[x1 - x0 + 1][z1 - z0 + 1];
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                ChunkPos c = chunk.getPos();
                for (int x = Math.max(x0, c.getMinBlockX()); x <= Math.min(x1, c.getMaxBlockX()); x++) {
                    for (int z = Math.max(z0, c.getMinBlockZ()); z <= Math.min(z1, c.getMaxBlockZ()); z++) {
                        plan[x - x0][z - z0] = kind(chunk.getBlockState(at.set(x, pos.getY() + 1, z)));
                    }
                }
            }
        }
        return Enclosure.within(plan, pos.getX() - x0, pos.getZ() - z0);
    }

    private static byte kind(BlockState s) {
        if (!s.blocksMotion() || s.is(BlockTags.LEAVES)) {
            return Enclosure.OPEN;
        }
        return s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND)
                || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.ICE) ? Enclosure.NATURAL : Enclosure.WALL;
    }

    private static synchronized List<Rule> rules(MinecraftServer server) {
        return CACHE.computeIfAbsent(server, WalledPlaces::load);
    }

    private static List<Rule> load(MinecraftServer server) {
        List<Rule> out = new ArrayList<>();
        var res = server.getResourceManager().getResource(CONFIG);
        if (res.isEmpty()) {
            return out;
        }
        try (Reader r = res.get().openAsReader()) {
            for (var e : JsonParser.parseReader(r).getAsJsonObject().getAsJsonArray("names")) {
                JsonObject o = e.getAsJsonObject();
                out.add(new Rule(strings(o.getAsJsonArray("words")), new AdoptedLandmarks.Entry(
                        LandmarkNames.culture(o.get("culture").getAsString()), strings(o.getAsJsonArray("titles")), o.get("label").getAsString())));
            }
        } catch (Exception ex) {
            ExileWilderness.LOGGER.error("Couldn't read {}", CONFIG, ex);
        }
        return out;
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        if (a != null) a.forEach(s -> out.add(s.getAsString()));
        return out;
    }
}
