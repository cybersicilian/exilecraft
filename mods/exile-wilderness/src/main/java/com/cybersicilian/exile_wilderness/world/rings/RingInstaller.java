package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_core.world.prep.WorldPrep;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Privileged;
import com.cybersicilian.exile_wilderness.world.WildBiomes;
import com.cybersicilian.exile_wilderness.world.places.PrivilegedPlaces;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import com.cybersicilian.exile_wilderness.world.sea.SeaWiring;
import com.cybersicilian.exile_wilderness.world.rock.CountryRock;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Puts the ring layout on the overworld before its levels are made. The layout itself is data:
 * data/exile_wilderness/rings/overworld.json, so the act mapping can change without code.
 */
public final class RingInstaller {
    static final ResourceLocation CONFIG = ExileWilderness.id("rings/overworld.json");
    /** Anything this big is vanilla's own border (59,999,968 blocks across), not one a player or this mod set. */
    private static final double VANILLA_BORDER = 5.0E7;
    /** world_border from the ring data, read at level load and applied once the server has started. */
    /** Laying the rings out, as a stage of making the world. */
    private static final WorldPrep.Stage STAGE = WorldPrep.declare("exile_wilderness:rings", 10, 1, "Laying out the rings");
    private static volatile int borderRadius;
    /** boundary_sea from the ring data (the Boundary Seas past the land's circle), or NONE. */
    private static volatile BoundarySea sea = BoundarySea.NONE;

    /** The overworld border's radius round the Foundry from the ring data (0 before it's read, or with none). */
    public static int borderRadius() {
        return borderRadius;
    }

    /** The overworld's Boundary Seas from the ring data (NONE before it's read, or with none). */
    public static BoundarySea sea() {
        return sea;
    }

    private RingInstaller() {
    }

    /**
     * Runs when the overworld level is made: after TerraBlender has put its regions (redwood grove, Verdigris Wilds)
     * into the climate map, which it only does for a plain multi-noise source, and before any chunk generates.
     */
    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        STAGE.begin();
        try {
            install(level);
            ShrineSite.link(level);
        } finally {
            STAGE.end();
        }
    }

    private static void install(ServerLevel level) {
        MinecraftServer server = level.getServer();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        long seed = server.getWorldData().worldGenOptions().seed();
        RingBiomeSource rings;
        if (generator.getBiomeSource() instanceof RingBiomeSource existing) {
            rings = existing;
        } else {
            // Sampled once while it is still the level's own source: Alex's Caves learns the seed and dimension of a
            // climate map by finding the level that holds it, and never places its cave biomes in one it can't find.
            generator.getBiomeSource().getNoiseBiome(0, 0, 0, level.getChunkSource().randomState().sampler());
            rings = new RingBiomeSource(generator.getBiomeSource(), seed, server.registryAccess()
                    .registryOrThrow(Registries.BIOME).getHolder(WildBiomes.BOUNDARY_SEA).orElse(null));
            generator.biomeSource = rings;
        }
        RingStructures.load(server.getResourceManager());
        StructureSpacing.load(level);
        Optional<Resource> res = server.getResourceManager().getResource(CONFIG);
        if (res.isEmpty()) {
            ExileWilderness.LOGGER.warn("No {}: the overworld has no rings.", CONFIG);
            return;
        }
        try (InputStream in = res.get().open()) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            Registry<Biome> biomes = server.registryAccess().registryOrThrow(Registries.BIOME);
            List<RingLayout.Ring> list = new ArrayList<>();
            for (JsonElement e : json.getAsJsonArray("rings")) {
                JsonObject r = e.getAsJsonObject();
                list.add(new RingLayout.Ring(r.get("name").getAsString(), r.get("outer").getAsInt(),
                        resolve(biomes, r.getAsJsonArray("land"), rings), resolve(biomes, r.getAsJsonArray("mountain"), rings),
                        resolve(biomes, r.getAsJsonArray("guaranteed"), rings)));
            }
            borderRadius = intOr(json, "world_border", 0);
            sea = json.has("boundary_sea") ? BoundarySea.parse(json.getAsJsonObject("boundary_sea"), borderRadius)
                    : BoundarySea.NONE;
            rings.setSea(sea);
            // Latitude climate (#3372): a tint, by the ring data's latitude_climate; set before the niches are sampled.
            rings.setLatitude(json.has("latitude_climate") ? latitude(json.getAsJsonObject("latitude_climate")) : null,
                    sea.on() ? sea.sphere() : 0);
            double sphere = RingCells.sphereFor(sea, list.isEmpty() ? 0 : list.get(list.size() - 1).outer());
            Map<String, Holder<Biome>> laid = privileged(server, biomes, rings, sphere);
            AltitudeBands bands = AltitudeBands.parse(json.has("altitude_bands") ? json.getAsJsonObject("altitude_bands")
                    : null, id -> one(biomes, id, rings));
            rings.setBands(bands);
            SubBiomes subs = SubBiomes.parse(rings.seed, json.has("sub_biomes") ? json.getAsJsonArray("sub_biomes") : null,
                    ids -> resolve(biomes, ids, rings));
            rings.setSubs(subs);
            List<Holder<Biome>> placed = new ArrayList<>(laid.values()); // laid by a place, a band or a blob: never shared
            bands.bands().forEach(b -> placed.add(b.biome()));
            subs.subs().forEach(sb -> placed.add(sb.biome()));
            rings.setLike(likes(biomes, json, rings, placed));
            SeaWiring.install(level, sea); // before the niches are sampled: they see the coast too
            // The wonders' sites are chosen from this terrain, and Thanok's cavern carved in it (#2267, #2265).
            com.cybersicilian.exile_wilderness.world.wonder.WonderSites.install(level);
            RingLayout layout = new RingLayout(rings.seed, intOr(json, "cell_size", 320), intOr(json, "warp", 96),
                    sphere,
                    intOr(json, "unlisted_from", 2), intOr(json, "anchors_per_biome", 2), list, sharing(json));
            if (json.has("country_rock")) {
                layout.setRock(CountryRock.parse(json.getAsJsonObject("country_rock")));
            }
            if (json.has("retired")) {
                layout.retired.addAll(resolve(biomes, json.getAsJsonArray("retired"), rings));
            }
            if (json.has("merged")) {
                // Loser -> survivor. A pair either of whose ids this run lacks is skipped (resolve has warned).
                for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("merged").entrySet()) {
                    if (e.getKey().startsWith("_")) {
                        continue; // a comment
                    }
                    Holder<Biome> loser = one(biomes, e.getKey(), rings);
                    Holder<Biome> survivor = one(biomes, e.getValue().getAsString(), rings);
                    if (loser != null && survivor != null && !loser.equals(survivor)
                            && rings.kindOf(loser) == rings.kindOf(survivor)) {
                        layout.merged.put(loser, survivor);
                        layout.retired.add(loser);
                    } else if (loser != null && survivor != null) {
                        ExileWilderness.LOGGER.warn("Ring data: {} is not merged into {} (not the same kind of biome).",
                                e.getKey(), e.getValue().getAsString());
                    }
                }
            }
            long t0 = System.nanoTime();
            RingCache cache = level.getDataStorage().computeIfAbsent(RingCache.FACTORY, RingCache.NAME);
            long key = cacheKey(rings.seed, text, rings);
            if (cache.holds(key)) {
                rings.setNiches(cache.niches(biomes));
                int forced = cache.anchorsInto(layout, biomes);
                layout.setSea(sea);
                rings.setLayout(layout);
                ExileWilderness.LOGGER.info("Overworld rings: {} niches and {} anchor cells ({} forced) loaded from the level in {} ms.",
                        rings.niches().size(), layout.anchors.size(), forced, (System.nanoTime() - t0) / 1_000_000);
                return;
            }
            int sampleRadius = Math.max(borderRadius, list.isEmpty() ? 0 : list.get(list.size() - 1).outer());
            rings.setNiches(RingNiches.sample(rings.delegate(), rings.climate(level.getChunkSource().randomState().sampler()),
                    sampleRadius, 384, sea.on() ? sea.sphere() : 0, b -> rings.kindOf(b) != RingBiomeSource.Kind.PASS));
            ExileWilderness.LOGGER.info("Overworld rings: {} biome niches sampled in {} ms.", rings.niches().size(),
                    (System.nanoTime() - t0) / 1_000_000);
            t0 = System.nanoTime();
            List<Long> anchorCells = new ArrayList<>();
            for (int k = 0; k < list.size(); k++) {
                if (!list.get(k).guaranteed().isEmpty()) {
                    anchorCells.addAll(layout.cellsInRing(k));
                }
            }
            Map<Long, List<Holder<Biome>>> samples = RingNiches.cells(layout, anchorCells, rings.delegate(),
                    rings.climate(level.getChunkSource().randomState().sampler()));
            layout.placeAnchors(rings.suitability(samples));
            for (RingLayout.Anchor a : layout.forced) {
                // The closest natural ground anywhere sampled, so the fit limit can be judged from the log.
                ClimateMatch.Niche want = rings.nicheOf(a.biome());
                Holder<Biome> best = null;
                double bestD = Double.MAX_VALUE;
                for (List<Holder<Biome>> at : samples.values()) {
                    for (Holder<Biome> h : at) {
                        double d = ClimateMatch.distance(rings.nicheOf(h), want);
                        if (rings.kindOf(h) == rings.kindOf(a.biome()) && d < bestD) {
                            bestD = d;
                            best = h;
                        }
                    }
                }
                ExileWilderness.LOGGER.warn("Overworld rings: no cell's climate suits {} (nearest ground {} at {}, fits under {}; {}); forced onto one cell.",
                        RingBiomeSource.keyName(a.biome()), best == null ? "none" : RingBiomeSource.keyName(best),
                        String.format("%.2f", bestD), ClimateMatch.FITS, rings.niches().containsKey(a.biome()) ? "seen on the map" : "never seen on the map");
            }
            layout.setSea(sea);
            rings.setLayout(layout);
            cache.store(key, rings.niches(), layout);
            ExileWilderness.LOGGER.info("Overworld rings: {} rings to {} blocks, {} anchor cells ({} forced) sited from {} cells in {} ms, cell size {}.",
                    list.size(), list.isEmpty() ? 0 : list.get(list.size() - 1).outer(), layout.anchors.size(),
                    layout.forced.size(), anchorCells.size(), (System.nanoTime() - t0) / 1_000_000, layout.cellSize);
        } catch (Exception ex) {
            ExileWilderness.LOGGER.error("Can't read {}: the overworld has no rings.", CONFIG, ex);
        }
    }

    /**
     * What the sampled niches and anchors depend on: the seed, the ring data's text, the biomes the climate map can
     * produce (a mod added or removed changes it) and the cell geometry (RingCells.GEOMETRY, which keys the anchor
     * cells). A change of any of them makes the next start sample again.
     */
    /** The ring data's {@code latitude_climate}: weight, equator, pole, and the home ground it leaves alone. */
    private static com.cybersicilian.exile.rules.world.LatitudeClimate latitude(JsonObject o) {
        return new com.cybersicilian.exile.rules.world.LatitudeClimate(
                o.has("weight") ? o.get("weight").getAsDouble() : com.cybersicilian.exile.rules.world.LatitudeClimate.TINT,
                o.has("equator") ? o.get("equator").getAsDouble() : 0.75,
                o.has("pole") ? o.get("pole").getAsDouble() : -0.75,
                o.has("home_radius") ? o.get("home_radius").getAsDouble() : 0,
                o.has("home_fade") ? o.get("home_fade").getAsDouble() : 0);
    }

    private static long cacheKey(long seed, String config, RingBiomeSource rings) {
        List<String> ids = new ArrayList<>();
        rings.delegate().possibleBiomes().forEach(h -> h.unwrapKey().ifPresent(k -> ids.add(k.location().toString())));
        ids.sort(null);
        return ((seed * 31 + config.hashCode()) * 31 + ids.hashCode()) * 31 + RingCells.GEOMETRY;
    }

    /** One biome id's holder when the climate map has it, else null (warned, as {@link #resolve} does). */
    private static Holder<Biome> one(Registry<Biome> biomes, String id, RingBiomeSource source) {
        JsonArray ids = new JsonArray();
        ids.add(id);
        List<Holder<Biome>> h = resolve(biomes, ids, source);
        return h.isEmpty() ? null : h.get(0);
    }

    /** Ids and #tags; a biome the climate map can't produce (a mod not installed, say) is skipped with a warning. */
    private static List<Holder<Biome>> resolve(Registry<Biome> biomes, JsonArray ids, RingBiomeSource source) {
        List<Holder<Biome>> out = new ArrayList<>();
        if (ids == null) {
            return out;
        }
        var possible = source.delegate().possibleBiomes();
        for (JsonElement e : ids) {
            String s = e.getAsString();
            if (s.startsWith("#")) {
                biomes.getTag(TagKey.create(Registries.BIOME, ResourceLocation.parse(s.substring(1))))
                        .ifPresent(set -> set.forEach(h -> {
                            if (possible.contains(h) && !out.contains(h)) {
                                out.add(h);
                            }
                        }));
                continue;
            }
            Optional<Holder.Reference<Biome>> h = biomes.getHolder(ResourceKey.create(Registries.BIOME, ResourceLocation.parse(s)));
            if (h.isPresent() && possible.contains(h.get())) {
                if (!out.contains(h.get())) {
                    out.add(h.get());
                }
            } else {
                ExileWilderness.LOGGER.warn("Overworld rings: {} isn't in the overworld's climate map; skipped.", s);
            }
        }
        return out;
    }

    /**
     * Runs once the server has started, after vanilla has applied the saved border: a world whose border is still
     * vanilla's (about 30 million blocks out) gets a square border round the Foundry. With the Boundary Seas it stands
     * the sea's margin past the south pole, so its wall is never seen (SeaWrap carries players over the pole first);
     * without them it is
     * world_border each way. A border someone has already set is left alone, so /worldborder changes stick, except the
     * land-sized one an earlier build set, which the sea outgrows.
     */
    public static void onServerStarted(ServerStartedEvent event) {
        if (borderRadius <= 0) {
            return;
        }
        WorldBorder border = event.getServer().overworld().getWorldBorder();
        boolean outgrown = sea.on() && Math.abs(border.getSize() - borderRadius * 2.0) < 1;
        if (border.getSize() < VANILLA_BORDER && !outgrown) {
            return;
        }
        border.setCenter(0, 0);
        border.setSize(sea.on() ? sea.borderSize() : borderRadius * 2.0);
        ExileWilderness.LOGGER.info("Overworld rings: world border set to {} blocks each way round the Foundry.",
                (int) (border.getSize() / 2));
    }

    /** The ring data's {@code slot_sharing} (docs/biome-expansion.md), or none when it is absent. */
    private static RingLayout.Sharing sharing(JsonObject json) {
        if (!json.has("slot_sharing")) {
            return RingLayout.Sharing.OFF;
        }
        JsonObject s = json.getAsJsonObject("slot_sharing");
        return new RingLayout.Sharing(intOr(s, "ecoregion_size", 640),
                s.has("reach") ? s.get("reach").getAsDouble() : ClimateMatch.FITS, intOr(s, "most", 6));
    }

    /**
     * Reads the privileged places (docs/grove-of-einhar.md), lays them on the map's ball and hands the biome source
     * each one's biome, when the climate map has it (it must be palette-only). Returns those biomes by place id.
     */
    private static Map<String, Holder<Biome>> privileged(MinecraftServer server, Registry<Biome> biomes,
            RingBiomeSource rings, double sphere) {
        List<Privileged> places = PrivilegedPlaces.load(server.getResourceManager());
        Privileged.Lookup lookup = PrivilegedPlaces.install(sphere);
        Map<String, Holder<Biome>> laid = new HashMap<>();
        for (Privileged p : places) {
            if (p.biome() == null) {
                continue;
            }
            Optional<Holder.Reference<Biome>> h = biomes.getHolder(ResourceKey.create(Registries.BIOME, ResourceLocation.parse(p.biome())));
            if (h.isPresent() && rings.possibleBiomes().contains(h.get())) {
                laid.put(p.id(), h.get());
            } else {
                ExileWilderness.LOGGER.warn("Privileged place {}: biome {} isn't in the climate map (is it in "
                        + "#exile_wilderness:palette_only?), so its land keeps its own biomes.", p.name(), p.biome());
            }
        }
        rings.setPrivileged(lookup, laid);
        return laid;
    }

    /** The ring data's {@code slot_sharing.like}: biome id -> the biome id whose sampled ground it takes. */
    private static Map<Holder<Biome>, Holder<Biome>> likes(Registry<Biome> biomes, JsonObject json, RingBiomeSource source,
            Collection<Holder<Biome>> laid) {
        Map<Holder<Biome>, Holder<Biome>> out = new HashMap<>();
        if (!json.has("slot_sharing") || !json.getAsJsonObject("slot_sharing").has("like")) {
            return out;
        }
        for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("slot_sharing").getAsJsonObject("like").entrySet()) {
            JsonArray pair = new JsonArray();
            pair.add(e.getKey());
            pair.add(e.getValue().getAsString());
            List<Holder<Biome>> h = resolve(biomes, pair, source);
            if (h.size() == 2) {
                out.put(h.get(0), h.get(1));
            }
        }
        // A palette-only biome has no ground of its own on the climate map: without a like row it would share slots
        // by its climate alone, wherever that falls.
        biomes.getTag(WildBiomes.PALETTE_ONLY).ifPresent(tag -> tag.forEach(b -> {
            if (!out.containsKey(b) && !laid.contains(b)) { // a privileged place's biome is laid, never shared
                ExileWilderness.LOGGER.warn("Overworld rings: palette-only biome {} has no slot_sharing.like row, so it "
                        + "shares slots by its climate alone.", RingBiomeSource.keyName(b));
            }
        }));
        return out;
    }

    private static int intOr(JsonObject o, String key, int def) {
        return o.has(key) ? o.get(key).getAsInt() : def;
    }
}
