package com.cybersicilian.exile_wilderness.world.worldmap;

import com.cybersicilian.exile_wilderness.geo.Landmass;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import com.cybersicilian.exile_wilderness.world.gazetteer.RegionTowns;
import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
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
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSpecialEffects;

/**
 * Writes a sampled map as data (worldmap JSON, version 2, docs/worldmap.md) and as one self-contained web page: the
 * viewer (viewer.html beside this class, its modules inlined) with the data inlined, so the page opens from disk with
 * nothing else; and the bare viewer (viewer.html, which fetches worldmap.json beside it), for hosting. The data carries
 * what the viewer colours by (each biome's ground kind, climate and colour overrides), so a biome no one listed still
 * gets a sensible colour. Grids are little-endian (heights signed), gzipped, base64.
 */
public final class WorldMapPage {
    private static final String SLOT = "\"__WORLDMAP_DATA__\"";
    /** A module of the viewer's, inlined on write: a script tag naming a file beside viewer.html. */
    private static final Pattern MODULE = Pattern.compile("<script src=\"([a-z0-9_-]+\\.js)\"></script>");

    private WorldMapPage() {
    }

    /** The level mapped: its grids, heights, land radius (border), rings (null outside a ring-laid level) and sea. */
    public record Top(WorldMapSampler.Result grids, String dimension, long seed, int seaLevel, int minY, int maxY,
                      int border, @Nullable RingLayout layout, BoundarySea sea) {
    }

    /** A layer of the globe below the crust: its name, dimension, scale to the crust, disc, heights and grids. */
    public record Layer(String name, String dimension, double scale, int disc, int seaLevel, int minY, int maxY,
                        boolean ceiling, WorldMapSampler.Result grids) {
    }

    /** The whole export as JSON; layers, volume, places, names and water are empty or null where they weren't made. */
    public static JsonObject json(Top top, List<Layer> layers, List<Holder<Biome>> biomes,
                                  @Nullable WorldMapVolume.Result volume, @Nullable WorldMapPlaces.Result places,
                                  @Nullable WorldMapNames.Result names, @Nullable WorldMapWater.Result water,
                                  long millis) throws IOException {
        WorldMapSampler.Result r = top.grids();
        BoundarySea sea = top.sea();
        RingLayout layout = top.layout();
        JsonObject o = new JsonObject();
        o.addProperty("version", 2);
        o.addProperty("dimension", top.dimension());
        o.addProperty("seed", Long.toString(top.seed()));
        o.addProperty("made", Instant.now().toString());
        o.addProperty("millis", millis);
        o.addProperty("step", r.step());
        o.addProperty("origin", r.origin());
        o.addProperty("size", r.size());
        o.addProperty("seaLevel", top.seaLevel());
        o.addProperty("minY", top.minY());
        o.addProperty("maxY", top.maxY());
        o.addProperty("border", top.border());
        o.addProperty("void", WorldMapSampler.VOID);
        if (sea.on()) {
            JsonObject s = new JsonObject();
            s.addProperty("radius", sea.radius());
            s.addProperty("half", sea.half());
            s.addProperty("pole", sea.pole());
            s.addProperty("sphere", sea.sphere());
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
        JsonArray b = new JsonArray();
        for (Holder<Biome> h : biomes) {
            b.add(biome(h));
        }
        o.add("biomes", b);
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
        if (water != null) {
            grids.addProperty("water", gzip(water.water()));
            o.add("drainage", WorldMapWater.plan(water.planned()));
        }
        o.add("grids", grids);
        if (!layers.isEmpty()) {
            o.add("globe", globe(top, layers));
            JsonArray maps = new JsonArray();
            for (Layer l : layers) {
                maps.add(map(l));
            }
            o.add("maps", maps);
        }
        if (volume != null) {
            o.add("volume", volume(volume));
        }
        if (places != null) {
            o.add("places", places(places));
        }
        if (names != null) {
            o.add("names", names(names, sea.on() ? sea.sphere() : 0));
        }
        return o;
    }

    /** The named lands and waters; with the Boundary Seas, their areas are counted on the ball ({@code sphere} its radius). */
    private static JsonObject names(WorldMapNames.Result n, double sphere) {
        JsonArray lands = new JsonArray();
        for (Landmass l : n.lands()) {
            JsonObject o = new JsonObject();
            o.addProperty("name", l.name());
            o.addProperty("size", l.size().label());
            o.addProperty("km2", km2(l.samples(), l.step(), sphere));
            o.addProperty("x", l.x());
            o.addProperty("z", l.z());
            lands.add(o);
        }
        JsonArray waters = new JsonArray();
        for (WaterBody w : n.waters()) {
            JsonObject o = new JsonObject();
            o.addProperty("name", w.name());
            o.addProperty("kind", w.kind().id);
            o.addProperty("km2", km2(w.samples(), w.step(), sphere));
            o.addProperty("x", w.x());
            o.addProperty("z", w.z());
            waters.add(o);
        }
        JsonObject o = new JsonObject();
        o.add("lands", lands);
        o.add("waters", waters);
        return o;
    }

    /**
     * A traced shape's area in km2, to two places. On a sphere (radius {@code sphere}, 0 for a flat map) each grid
     * sample's square counts the ball it stands for, shrunk by {@link GlobeMap#areaScale} toward the south pole.
     */
    private static double km2(long[] samples, int step, double sphere) {
        double cells = 0;
        for (long k : samples) {
            double r = Math.hypot((double) Seeded.unpackX(k) * step, (double) Seeded.unpackZ(k) * step);
            cells += sphere > 0 ? GlobeMap.areaScale(r, sphere) : 1;
        }
        return Math.round(cells * step * step / 1e4) / 100.0;
    }

    private static JsonObject globe(Top top, List<Layer> layers) {
        JsonArray shells = new JsonArray();
        // The crust's disc runs to the south pole, the rim, not the shore: the Boundary Seas are on the ball too.
        int crust = top.sea().on() ? (int) Math.round(top.sea().pole()) : top.border();
        shells.add(shell("Crust", top.dimension(), 1, crust, -1));
        for (int i = 0; i < layers.size(); i++) {
            Layer l = layers.get(i);
            shells.add(shell(l.name(), l.dimension(), l.scale(), l.disc(), i));
        }
        JsonObject g = new JsonObject();
        g.add("layers", shells);
        return g;
    }

    private static JsonObject shell(String name, String dimension, double scale, int disc, int map) {
        JsonObject s = new JsonObject();
        s.addProperty("name", name);
        s.addProperty("dimension", dimension);
        s.addProperty("scale", scale);
        s.addProperty("disc", disc);
        s.addProperty("sphere", Math.round(disc / Math.PI));
        s.addProperty("map", map);
        return s;
    }

    private static JsonObject map(Layer l) throws IOException {
        WorldMapSampler.Result r = l.grids();
        JsonObject m = new JsonObject();
        m.addProperty("dimension", l.dimension());
        m.addProperty("step", r.step());
        m.addProperty("origin", r.origin());
        m.addProperty("size", r.size());
        m.addProperty("seaLevel", l.seaLevel());
        m.addProperty("minY", l.minY());
        m.addProperty("maxY", l.maxY());
        m.addProperty("ceiling", l.ceiling());
        JsonObject grids = new JsonObject();
        grids.addProperty("biome", pack(r.biome()));
        grids.addProperty("height", pack(r.height()));
        m.add("grids", grids);
        return m;
    }

    private static JsonObject volume(WorldMapVolume.Result v) throws IOException {
        JsonObject o = new JsonObject();
        o.addProperty("step", v.step());
        o.addProperty("origin", v.origin());
        o.addProperty("size", v.size());
        o.addProperty("minY", v.minY());
        o.addProperty("cellHeight", v.cellHeight());
        o.addProperty("cells", v.cells());
        JsonArray kinds = new JsonArray();
        WorldMapVolume.KINDS.forEach(kinds::add);
        o.add("kinds", kinds);
        o.addProperty("cell", gzip(v.cell()));
        o.addProperty("bandHeight", v.bandHeight());
        o.addProperty("bands", v.bands());
        o.addProperty("biome", pack(v.biome()));
        return o;
    }

    private static JsonObject places(WorldMapPlaces.Result p) throws IOException {
        JsonObject o = new JsonObject();
        JsonArray kinds = new JsonArray();
        for (WorldMapPlaces.Kind k : p.kinds()) {
            JsonObject kind = new JsonObject();
            kind.addProperty("id", k.id());
            kind.addProperty("name", k.name());
            kind.addProperty("layer", k.layer());
            kind.addProperty("mod", k.mod());
            kinds.add(kind);
        }
        o.add("kinds", kinds);
        ByteBuffer buf = ByteBuffer.allocate(p.at().length * 4).order(ByteOrder.LITTLE_ENDIAN);
        buf.asIntBuffer().put(p.at());
        o.addProperty("at", gzip(buf.array()));
        JsonArray towns = new JsonArray();
        for (RegionTowns.Founded t : p.towns()) {
            JsonObject town = new JsonObject();
            town.addProperty("name", t.name());
            town.addProperty("tier", t.tier());
            town.addProperty("population", t.population());
            town.addProperty("x", t.x());
            town.addProperty("z", t.z());
            towns.add(town);
        }
        o.add("towns", towns);
        JsonObject skipped = new JsonObject();
        p.skipped().forEach(skipped::addProperty);
        o.add("skipped", skipped);
        return o;
    }

    /** Writes name.json, name.html (data inlined) and viewer.html (fetches worldmap.json) into dir; returns name.html. */
    public static Path write(JsonObject data, Path dir, String name) throws IOException {
        Files.createDirectories(dir);
        String json = new Gson().toJson(data); // Gson escapes <, > and &, so the data is safe inside a script tag
        Files.writeString(dir.resolve(name + ".json"), json, StandardCharsets.UTF_8);
        String t = resource("viewer.html");
        int slot = t.indexOf(SLOT);
        if (slot < 0) {
            throw new IOException("viewer.html has no data slot");
        }
        String before = inline(t.substring(0, slot));
        String after = inline(t.substring(slot + SLOT.length()));
        Path html = dir.resolve(name + ".html");
        Files.writeString(html, before + json + after, StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("viewer.html"), before + SLOT + after, StandardCharsets.UTF_8);
        return html;
    }

    /** Each module's script tag replaced by the module itself. */
    private static String inline(String html) throws IOException {
        Matcher m = MODULE.matcher(html);
        StringBuilder out = new StringBuilder(html.length() * 2);
        while (m.find()) {
            String js = resource(m.group(1));
            if (js.contains("</script")) {
                throw new IOException(m.group(1) + " holds a closing script tag and can't be inlined");
            }
            m.appendReplacement(out, Matcher.quoteReplacement("<script>\n" + js + "\n</script>"));
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String resource(String file) throws IOException {
        try (InputStream in = WorldMapPage.class.getResourceAsStream(file)) {
            if (in == null) {
                throw new IOException(file + " is missing from the jar");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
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
        var band = layout == null ? null : com.cybersicilian.exile_wilderness.world.places.Places.levels(layout.ringName(g.key().ring()));
        if (band != null) o.addProperty("levels", band.from() + "-" + band.to());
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

    static String gzip(byte[] bytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(bytes.length / 4);
        try (GZIPOutputStream z = new GZIPOutputStream(out)) {
            z.write(bytes);
        }
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }
}
