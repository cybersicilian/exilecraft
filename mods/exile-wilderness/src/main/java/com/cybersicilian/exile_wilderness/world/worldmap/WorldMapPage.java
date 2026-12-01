package com.cybersicilian.exile_wilderness.world.worldmap;

import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.world.places.LevelTerrain;
import com.cybersicilian.exile_wilderness.world.rings.RingLayout;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.zip.GZIPOutputStream;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSpecialEffects;

/**
 * Writes a sampled map as data (worldmap JSON, version 1) and as one self-contained web page: the viewer
 * (viewer.html beside this class) with the data inlined, so the page opens from disk with nothing else. The data
 * carries what the viewer colours by (each biome's ground kind, climate and colour overrides), so a biome no one
 * listed still gets a sensible colour. Grids are little-endian 16-bit (ring 8-bit), gzipped, base64.
 */
public final class WorldMapPage {
    private static final String SLOT = "\"__WORLDMAP_DATA__\"";

    private WorldMapPage() {
    }

    /** The map as JSON; layout is the ring data (null outside a ring-laid level), sea the Boundary Seas (or NONE). */
    public static JsonObject json(WorldMapSampler.Result r, String dimension, long seed, int seaLevel, int border,
                                  @Nullable RingLayout layout, BoundarySea sea) throws IOException {
        JsonObject o = new JsonObject();
        o.addProperty("version", 1);
        o.addProperty("dimension", dimension);
        o.addProperty("seed", Long.toString(seed));
        o.addProperty("made", Instant.now().toString());
        o.addProperty("millis", r.millis());
        o.addProperty("step", r.step());
        o.addProperty("origin", r.origin());
        o.addProperty("size", r.size());
        o.addProperty("seaLevel", seaLevel);
        o.addProperty("border", border);
        o.addProperty("void", WorldMapSampler.VOID);
        if (sea.on()) {
            JsonObject s = new JsonObject();
            s.addProperty("radius", sea.radius());
            s.addProperty("half", sea.half());
            o.add("sea", s);
        }
        JsonArray rings = new JsonArray();
        for (int k = 0; layout != null && k < layout.ringCount(); k++) {
            JsonObject ring = new JsonObject();
            ring.addProperty("name", layout.ringName(k));
            ring.addProperty("outer", layout.outer(k));
            rings.add(ring);
        }
        o.add("rings", rings);
        JsonArray biomes = new JsonArray();
        for (Holder<Biome> b : r.biomes()) {
            biomes.add(biome(b));
        }
        o.add("biomes", biomes);
        JsonArray regions = new JsonArray();
        for (Region g : r.regions()) {
            regions.add(region(g, layout));
        }
        o.add("regions", regions);
        JsonObject grids = new JsonObject();
        grids.addProperty("biome", pack(r.biome()));
        grids.addProperty("height", pack(r.height()));
        grids.addProperty("region", pack(r.region()));
        grids.addProperty("ring", gzip(r.ring()));
        o.add("grids", grids);
        return o;
    }

    /** Writes name.json and name.html into dir; returns the page. */
    public static Path write(JsonObject data, Path dir, String name) throws IOException {
        Files.createDirectories(dir);
        String json = new Gson().toJson(data); // Gson escapes <, > and &, so the data is safe inside a script tag
        Files.writeString(dir.resolve(name + ".json"), json, StandardCharsets.UTF_8);
        String page = template().replace(SLOT, json);
        Path html = dir.resolve(name + ".html");
        Files.writeString(html, page, StandardCharsets.UTF_8);
        return html;
    }

    private static String template() throws IOException {
        try (InputStream in = WorldMapPage.class.getResourceAsStream("viewer.html")) {
            if (in == null) {
                throw new IOException("viewer.html is missing from the jar");
            }
            String t = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            if (!t.contains(SLOT)) {
                throw new IOException("viewer.html has no data slot");
            }
            return t;
        }
    }

    private static JsonObject biome(Holder<Biome> b) {
        String id = b.unwrapKey().map(k -> k.location().toString()).orElse("unknown:biome");
        Biome v = b.value();
        BiomeSpecialEffects fx = v.getModifiedSpecialEffects();
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        String key = "biome." + id.replace(':', '.').replace('/', '.');
        o.addProperty("name", Language.getInstance().getOrDefault(key, pretty(id)));
        o.addProperty("ground", LevelTerrain.classify(b).name().toLowerCase(Locale.ROOT));
        o.addProperty("deep", b.is(BiomeTags.IS_DEEP_OCEAN));
        o.addProperty("temperature", v.getModifiedClimateSettings().temperature());
        o.addProperty("downfall", v.getModifiedClimateSettings().downfall());
        o.addProperty("water", fx.getWaterColor());
        fx.getGrassColorOverride().ifPresent(c -> o.addProperty("grass", c));
        fx.getFoliageColorOverride().ifPresent(c -> o.addProperty("foliage", c));
        o.addProperty("modifier", fx.getGrassColorModifier().getSerializedName());
        return o;
    }

    private static JsonObject region(Region g, @Nullable RingLayout layout) {
        JsonObject o = new JsonObject();
        o.addProperty("id", g.key().id());
        o.addProperty("title", g.title());
        o.addProperty("kind", g.kind().label);
        o.addProperty("voice", g.voice());
        o.addProperty("ring", g.key().ring());
        o.addProperty("x", g.x());
        o.addProperty("z", g.z());
        if (g.peak() != null) {
            JsonObject p = new JsonObject();
            p.addProperty("name", g.peak().name());
            p.addProperty("x", g.peak().x());
            p.addProperty("y", g.peak().y());
            p.addProperty("z", g.peak().z());
            o.add("peak", p);
        }
        return o;
    }

    /** "terralith:lavender_valley" -> "Lavender Valley", for a biome with no English name on the server. */
    static String pretty(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        path = path.substring(path.lastIndexOf('/') + 1);
        StringBuilder s = new StringBuilder();
        for (String w : path.split("_")) {
            if (!w.isEmpty()) {
                s.append(s.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
            }
        }
        return s.toString();
    }

    private static String pack(short[] grid) throws IOException {
        ByteBuffer buf = ByteBuffer.allocate(grid.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        buf.asShortBuffer().put(grid);
        return gzip(buf.array());
    }

    private static String gzip(byte[] bytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(bytes.length / 4);
        try (GZIPOutputStream z = new GZIPOutputStream(out)) {
            z.write(bytes);
        }
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }
}
