package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.character.Folk;
import com.cybersicilian.exile_commons.town.PlaceNamer;
import com.cybersicilian.exile_core.character.CharacterTable;
import com.cybersicilian.exile_core.character.Homes;
import com.cybersicilian.exile_core.world.gen.QuickSite;
import com.cybersicilian.exile_core.world.prep.WorldPrep;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The villages around the Wake Hall as homes before anyone has walked to them (docs/characters.md § Home settlements).
 * A Commons town is only on the books once its villagers load and found it ({@link VillagerConversion}), so a new
 * world's first character had no town to call home: the sheet said "No town known yet". Before a world's spawn is
 * prepared, the villages and faction capitals within a few thousand blocks of the hall are charted from the world's
 * structure placement ({@link #placed}: each placement cell's start, kept by the structure's biome and its
 * {@link QuickSite} word, without planning it or building its chunks). Each gets the name its place gives
 * ({@link PlaceNamer}, the name the town takes when founded) and a Settler-led mix of folk. They are offered as homes
 * while no town stands on them; when villagers found a town on one, the town takes the charted name and folk
 * ({@link #adopt}), so a character whose home it is arrives among the people the sheet promised. Kept in the
 * overworld's data, charted once per world.
 */
public final class VillageHomes {
    private static final String KEY = "village:";
    /** Where the charting looks from: the hall, then rings around it, in blocks. */
    private static final int[] RINGS = {0, 1000, 2000};
    /** How far from the hall villages are charted from their placement, in blocks (the rings reach about as far). */
    private static final int RADIUS = 3000;
    /** Probes on each ring past the hall. */
    private static final int PROBES = 8;
    /** How far each probe looks, in placement cells (a village cell is about 540 blocks). */
    private static final int REACH = 3;
    private static final WorldPrep.Stage STAGE = WorldPrep.declare("exile_commons:villages", 40, 5, "Charting the villages near the hall");

    /** A charted village: where its start stands, the name its place gives, and its folk. */
    record Site(int x, int z, String name, List<Folk.Share> folk) {
        String key() {
            return KEY + x + "," + z;
        }
    }

    private VillageHomes() {}

    static void init() {
        WorldPrep.beforeSpawn(VillageHomes::chart);
        Homes.register(VillageHomes::places);
    }

    /** The charted villages no town stands on yet, as homes. */
    private static List<Folk.Place> places(MinecraftServer server) {
        ServerLevel level = server.overworld();
        SettlementData towns = SettlementData.get(server);
        String overworld = Level.OVERWORLD.location().toString();
        List<Folk.Place> out = new ArrayList<>();
        for (Site s : Data.get(server).sites) {
            if (s.folk().isEmpty() || near(towns, level, s).isPresent()) continue;
            out.add(new Folk.Place(s.key(), s.name(), overworld, s.x(), s.z(), s.folk()));
        }
        return out;
    }

    private static Optional<SettlementData.Town> near(SettlementData towns, ServerLevel level, Site s) {
        return towns.nearest(level, new BlockPos(s.x(), 0, s.z()), SettlementData.TOWN_RADIUS * 2.0);
    }

    /** A town just founded on a charted village takes its name and folk, so it is the home the sheet offered. */
    static void adopt(ServerLevel level, SettlementData.Town town) {
        if (level.dimension() != Level.OVERWORLD) return;
        MinecraftServer server = level.getServer();
        double reach = SettlementData.TOWN_RADIUS * 2.0;
        Site best = null;
        double bestD = reach * reach;
        for (Site s : Data.get(server).sites) {
            double dx = s.x() - town.center.getX(), dz = s.z() - town.center.getZ(), d = dx * dx + dz * dz;
            if (d <= bestD) {
                bestD = d;
                best = s;
            }
        }
        if (best == null) return;
        SettlementData data = SettlementData.get(server);
        String name = best.name();
        boolean taken = false;
        for (SettlementData.Town t : data.towns()) {
            if (t != town && t.settlement.name.equalsIgnoreCase(name)) taken = true;
        }
        if (!taken && !name.isEmpty()) town.settlement.name = name;
        if (town.settlement.folk.isEmpty()) town.settlement.folk.addAll(best.folk());
        data.setDirty();
    }

    /** Charts the villages around the hall, once per world. */
    private static void chart(MinecraftServer server) {
        Data data = Data.get(server);
        if (data.charted) return;
        STAGE.begin();
        try {
            data.sites.clear();
            data.sites.addAll(find(server.overworld()));
            data.charted = true;
            data.setDirty();
            com.cybersicilian.exile_commons.ExileCommons.LOG.info("Charted {} villages near the Wake Hall as homes", data.sites.size());
        } catch (RuntimeException ex) {
            com.cybersicilian.exile_commons.ExileCommons.LOG.error("The villages near the hall could not be charted; tried again at the next start", ex);
        } finally {
            STAGE.end();
        }
    }

    private static List<Site> find(ServerLevel level) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<HolderSet<Structure>> sets = new ArrayList<>();
        for (TagKey<Structure> tag : List.of(StructureTags.VILLAGE, VillagerConversion.ONE_TOWN)) {
            registry.getTag(tag).ifPresent(sets::add);
        }
        if (sets.isEmpty()) return List.of();
        BlockPos hall = level.getSharedSpawnPos();
        Map<Long, BlockPos> starts = new LinkedHashMap<>();
        List<HolderSet<Structure>> located = new ArrayList<>();
        for (HolderSet<Structure> set : sets) {
            if (!placed(level, set, hall, starts)) located.add(set);
        }
        // Placements that can't be walked cell by cell (a landmark's own) are found the way a locate finds them.
        for (int ring : located.isEmpty() ? new int[0] : RINGS) {
            int probes = ring == 0 ? 1 : PROBES;
            for (int i = 0; i < probes; i++) {
                double a = 2 * Math.PI * i / probes;
                BlockPos probe = hall.offset((int) Math.round(Math.sin(a) * ring), 0, (int) Math.round(-Math.cos(a) * ring));
                for (HolderSet<Structure> set : located) {
                    Pair<BlockPos, Holder<Structure>> hit = level.getChunkSource().getGenerator()
                            .findNearestMapStructure(level, set, probe, REACH, false);
                    if (hit != null) starts.putIfAbsent(new ChunkPos(hit.getFirst()).toLong(), hit.getFirst());
                }
            }
        }
        long seed = level.getSeed();
        List<String> taken = new ArrayList<>();
        SettlementData.get(level.getServer()).towns().forEach(t -> taken.add(t.settlement.name));
        List<Site> out = new ArrayList<>();
        for (Map.Entry<Long, BlockPos> e : starts.entrySet()) {
            BlockPos at = new ChunkPos(e.getKey()).getMiddleBlockPosition(level.getSeaLevel());
            String name = PlaceNamer.name(level, at, taken);
            taken.add(name);
            List<Folk.Share> folk = Folk.mix(Folk.seed(seed, e.getKey()), TownFolk.CULTURE, CharacterTable.species().values());
            out.add(new Site(at.getX(), at.getZ(), name, folk));
        }
        return out;
    }

    /**
     * The starts of {@code set}'s random-spread placements within {@link #RADIUS} of the hall, from the placement alone:
     * each cell's start chunk where the placement puts one (frequency and exclusion zones included), kept when one of the
     * set's structures may stand there by its biome at the ground, not on water, and by its own {@link QuickSite} word.
     * It does not plan the structure (a planned town reads hundreds of noise columns per start: 163 s for one world's
     * chart, 2026-12-11), so a charted village can still be one the generator gives up on; a town founded near it adopts
     * it ({@link #adopt}). False when a placement isn't a random spread, for the locate to find.
     */
    private static boolean placed(ServerLevel level, HolderSet<Structure> set, BlockPos hall, Map<Long, BlockPos> starts) {
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        Map<RandomSpreadStructurePlacement, List<Holder<Structure>>> byPlacement = new LinkedHashMap<>();
        for (Holder<Structure> s : set) {
            for (StructurePlacement p : state.getPlacementsForStructure(s)) {
                if (!(p instanceof RandomSpreadStructurePlacement spread)) return false;
                byPlacement.computeIfAbsent(spread, k -> new ArrayList<>()).add(s);
            }
        }
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        RandomState noise = level.getChunkSource().randomState();
        int hx = SectionPos.blockToSectionCoord(hall.getX()), hz = SectionPos.blockToSectionCoord(hall.getZ());
        int reach = SectionPos.blockToSectionCoord(RADIUS);
        for (Map.Entry<RandomSpreadStructurePlacement, List<Holder<Structure>>> e : byPlacement.entrySet()) {
            RandomSpreadStructurePlacement p = e.getKey();
            int spacing = Math.max(1, p.spacing());
            for (int rx = Math.floorDiv(hx - reach, spacing); rx <= Math.floorDiv(hx + reach, spacing); rx++) {
                for (int rz = Math.floorDiv(hz - reach, spacing); rz <= Math.floorDiv(hz + reach, spacing); rz++) {
                    ChunkPos c = p.getPotentialStructureChunk(state.getLevelSeed(), rx * spacing, rz * spacing);
                    long dx = c.x - hx, dz = c.z - hz;
                    if (dx * dx + dz * dz > (long) reach * reach || starts.containsKey(c.toLong())) continue;
                    if (!p.isStructureChunk(state, c.x, c.z)) continue;
                    int x = c.getMiddleBlockX(), z = c.getMiddleBlockZ();
                    int y = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, noise);
                    Holder<Biome> biome = gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y),
                            QuartPos.fromBlock(z), noise.sampler());
                    if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) continue;
                    for (Holder<Structure> s : e.getValue()) {
                        Structure st = s.value();
                        if (!st.biomes().contains(biome)) continue;
                        if (st instanceof QuickSite q && !q.mayStand(x, z)) continue;
                        starts.put(c.toLong(), new BlockPos(x, y, z));
                        break;
                    }
                }
            }
        }
        return true;
    }

    static final class Data extends SavedData {
        private static final String NAME = "exile_commons_village_homes";
        final List<Site> sites = new ArrayList<>();
        boolean charted;

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null), NAME);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putBoolean("charted", charted);
            ListTag all = new ListTag();
            for (Site s : sites) {
                CompoundTag t = new CompoundTag();
                t.putInt("x", s.x());
                t.putInt("z", s.z());
                t.putString("name", s.name());
                ListTag folk = new ListTag();
                for (Folk.Share f : s.folk()) {
                    CompoundTag ft = new CompoundTag();
                    ft.putString("species", f.species());
                    ft.putInt("percent", f.percent());
                    folk.add(ft);
                }
                t.put("folk", folk);
                all.add(t);
            }
            tag.put("sites", all);
            return tag;
        }

        private static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            d.charted = tag.getBoolean("charted");
            for (Tag e : tag.getList("sites", Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) e;
                List<Folk.Share> folk = new ArrayList<>();
                for (Tag f : t.getList("folk", Tag.TAG_COMPOUND)) {
                    CompoundTag ft = (CompoundTag) f;
                    folk.add(new Folk.Share(ft.getString("species"), ft.getInt("percent")));
                }
                d.sites.add(new Site(t.getInt("x"), t.getInt("z"), t.getString("name"), List.copyOf(folk)));
            }
            return d;
        }
    }
}
