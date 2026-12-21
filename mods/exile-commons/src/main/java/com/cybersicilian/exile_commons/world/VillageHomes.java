package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.character.Folk;
import com.cybersicilian.exile_core.character.CharacterTable;
import com.cybersicilian.exile_core.character.Homes;
import com.cybersicilian.exile_core.world.gen.ListedPlacement;
import com.cybersicilian.exile_core.world.gen.QuickSite;
import com.cybersicilian.exile_core.world.prep.WorldPrep;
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
 * (a town-name pick, which the town founded there takes) and a Settler-led mix of folk. Only the nearest
 * {@link #MOST} within {@link #RADIUS} are kept. They are offered as homes
 * while no town stands on them; when villagers found a town on one, the town takes the charted name and folk
 * ({@link #adopt}), so a character whose home it is arrives among the people the sheet promised. Kept in the
 * overworld's data, charted once per world.
 */
public final class VillageHomes {
    private static final String KEY = "village:";
    /** How far from the hall villages and capitals are charted, in blocks. */
    private static final int RADIUS = 2000;
    /** The most villages charted: the nearest to the hall. */
    private static final int MOST = 32;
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

    private record Candidate(ChunkPos chunk, List<Holder<Structure>> options, double distance) {}

    private static List<Site> find(ServerLevel level) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<HolderSet<Structure>> sets = new ArrayList<>();
        for (TagKey<Structure> tag : List.of(StructureTags.VILLAGE, VillagerConversion.ONE_TOWN)) {
            registry.getTag(tag).ifPresent(sets::add);
        }
        if (sets.isEmpty()) return List.of();
        BlockPos hall = level.getSharedSpawnPos();
        List<Candidate> starts = new ArrayList<>();
        for (HolderSet<Structure> set : sets) {
            placed(level, set, hall, starts);
        }
        long seed = level.getSeed();
        List<String> taken = new ArrayList<>();
        SettlementData.get(level.getServer()).towns().forEach(t -> taken.add(t.settlement.name));
        List<Site> out = new ArrayList<>();
        // The nearest few only: a world offers three homes a species, and every site is a name and a save entry.
        // Stable sort before querying noise. Try duplicate cells until the first successful placement.
        starts.sort(java.util.Comparator.comparingDouble(Candidate::distance));
        var accepted = new java.util.HashSet<Long>();
        for (Candidate candidate : starts) {
            ChunkPos cell = candidate.chunk();
            if (accepted.contains(cell.toLong()) || standing(level, cell, candidate.options()).isEmpty()) continue;
            accepted.add(cell.toLong());
            BlockPos at = cell.getMiddleBlockPosition(level.getSeaLevel());
            // Not PlaceNamer: the place namer finds a village's middle by its structure pieces, which builds the chunks'
            // structure starts around it. For 337 sites that filled the heap on 11 Dec 2026 and froze the creation
            // screen. The name is only the world's town-name pick; the town founded here adopts it (adopt).
            String name = com.cybersicilian.exile_commons.town.TownNames.pick(
                    com.cybersicilian.exile_core.naming.PeopleNames.peoples(), seed ^ at.asLong(), taken);
            taken.add(name);
            List<Folk.Share> folk = Folk.mix(Folk.seed(seed, cell.toLong()), TownFolk.CULTURE, CharacterTable.species().values());
            out.add(new Site(at.getX(), at.getZ(), name, folk));
            if (out.size() == MOST) break;
        }
        return out;
    }

    /**
     * The starts of {@code set}'s placements within {@link #RADIUS} of the hall, from the placement alone: each random
     * spread cell's start chunk where the placement puts one (frequency and exclusion zones included), and a listed
     * placement's own spots ({@link ListedPlacement}, a landmark's guaranteed copies). A start is kept when one of the
     * set's structures may stand there by its biome at the ground, not on water, and by its own {@link QuickSite} word.
     * Nothing is planned: a locate plans every candidate start in full (a planned town or a capital's survey reads
     * hundreds of noise columns), which took 163 s of a new world's prep on 2026-12-11 and over 20 minutes on a busy
     * machine. So a charted village can still be one the generator gives up on; a town founded near it adopts it
     * ({@link #adopt}). Other placement kinds are left out.
     */
    private static void placed(ServerLevel level, HolderSet<Structure> set, BlockPos hall, List<Candidate> starts) {
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        int hx = SectionPos.blockToSectionCoord(hall.getX()), hz = SectionPos.blockToSectionCoord(hall.getZ());
        int reach = SectionPos.blockToSectionCoord(RADIUS);
        Map<StructurePlacement, List<Holder<Structure>>> byPlacement = new LinkedHashMap<>();
        for (Holder<Structure> s : set) {
            for (StructurePlacement p : state.getPlacementsForStructure(s)) {
                byPlacement.computeIfAbsent(p, k -> new ArrayList<>()).add(s);
            }
        }
        for (Map.Entry<StructurePlacement, List<Holder<Structure>>> e : byPlacement.entrySet()) {
            List<ChunkPos> cells = new ArrayList<>();
            if (e.getKey() instanceof RandomSpreadStructurePlacement p) {
                int spacing = Math.max(1, p.spacing());
                for (int rx = Math.floorDiv(hx - reach, spacing); rx <= Math.floorDiv(hx + reach, spacing); rx++) {
                    for (int rz = Math.floorDiv(hz - reach, spacing); rz <= Math.floorDiv(hz + reach, spacing); rz++) {
                        ChunkPos c = p.getPotentialStructureChunk(state.getLevelSeed(), rx * spacing, rz * spacing);
                        if (p.isStructureChunk(state, c.x, c.z)) cells.add(c);
                    }
                }
            } else if (e.getKey() instanceof ListedPlacement listed) {
                cells.addAll(listed.listed(state));
            }
            for (ChunkPos c : cells) {
                long dx = c.x - hx, dz = c.z - hz;
                if (dx * dx + dz * dz > (long) reach * reach) continue;
                starts.add(new Candidate(c, e.getValue(),
                        Math.hypot(c.getMiddleBlockX() - hall.getX(), c.getMiddleBlockZ() - hall.getZ())));
            }
        }
    }

    /** Where in chunk {@code c} one of these structures may stand, by the cheap tests alone. */
    private static Optional<BlockPos> standing(ServerLevel level, ChunkPos c, List<Holder<Structure>> structures) {
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        RandomState noise = level.getChunkSource().randomState();
        int x = c.getMiddleBlockX(), z = c.getMiddleBlockZ();
        int y = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, noise);
        Holder<Biome> biome = gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y),
                QuartPos.fromBlock(z), noise.sampler());
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)) return Optional.empty();
        for (Holder<Structure> s : structures) {
            Structure st = s.value();
            if (!st.biomes().contains(biome)) continue;
            if (st instanceof QuickSite q && !q.mayStand(x, z)) continue;
            return Optional.of(new BlockPos(x, y, z));
        }
        return Optional.empty();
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
