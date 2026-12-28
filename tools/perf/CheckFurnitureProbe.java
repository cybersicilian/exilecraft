package lab.exile;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.objects.ReferenceObjectImmutablePair;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.client.renderer.block.model.BlockModelDefinition;
import net.minecraft.client.resources.model.BlockStateModelLoader.LoadedJson;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;

/** Compare parsed identities, not estimated bytes. Uses the real untransformed NeoForge parser. */
public final class CheckFurnitureProbe {
    private static final String DRY = "waterlogged=false", WET = "waterlogged=true";
    private static final String MODEL = "{\"model\":\"example:seat\"}";

    private static BlockModelDefinition parse(String json) {
        return BlockModelDefinition.fromJsonElement(new BlockModelDefinition.Context(), JsonParser.parseString(json));
    }

    private static BlockModelDefinition pair(String wet) {
        return parse("{\"variants\":{\"" + DRY + "\":" + MODEL + ",\"" + WET + "\":" + wet + "}}");
    }

    static final class Bakery {
        final ReentrantLock modelBakeryLock = new ReentrantLock();
        final Bakery dynamicLoader = this;
        final Cache<Object, Object> cachedBlockModelDefs = CacheBuilder.newBuilder().maximumSize(100).build();
        final Map<ModelResourceLocation, Object> bakedTopLevelModels = new LinkedHashMap<>();
        final Map<ModelResourceLocation, Object> mfix$rawTopLevelModels = new LinkedHashMap<>(4, .75f, true);
    }

    private static void controls() {
        for (String prop : new String[]{"\"weight\":2", "\"uvlock\":true", "\"y\":90", "\"x\":90"}) {
            var counts = new FurnitureProbe.Counts();
            counts.inspect(pair(MODEL.replace("}", "," + prop + "}")).getVariants());
            assert counts.different == 1 && counts.equal == 0;
        }
        var counts = new FurnitureProbe.Counts();
        counts.inspect(pair(MODEL.replace("seat", "bench")).getVariants());
        counts.inspect(pair("[" + MODEL + "," + MODEL + "]").getVariants());
        counts.inspect(Map.of("notwaterlogged=false", MODEL, "notwaterlogged=true", MODEL));
        assert counts.different == 1 && counts.unsupported == 1 && counts.pairs == 2;

        var bakery = new Bakery();
        var id = ResourceLocation.parse("everycomp:hc/example/seat");
        var other = ResourceLocation.parse("everycomp:hc/example/other");
        var base = pair(MODEL);
        var custom = pair(MODEL.replace("seat", "bench"));
        var original = base.getVariants().get(DRY);
        assert original != pair(MODEL).getVariants().get(DRY);
        base.getVariants().put(WET, original);
        bakery.cachedBlockModelDefs.put(ReferenceObjectImmutablePair.of(new LoadedJson("base", null), id), base);
        bakery.cachedBlockModelDefs.put(ReferenceObjectImmutablePair.of(new LoadedJson("override", null), id), custom);
        var raw = bakery.mfix$rawTopLevelModels;
        raw.put(new ModelResourceLocation(id, WET), original);
        raw.put(new ModelResourceLocation(other, DRY), original);
        String first = FurnitureProbe.snapshot(bakery);
        assert first.contains("base=keys=2 pairs=1 unsupported=0 different=0 equal=1 sameModel=1") : first;
        assert first.contains("override=keys=2 pairs=1 unsupported=0 different=1") : first;
        assert first.contains("hcRaw=[keys=2 pairs=0") : first;
        raw.put(new ModelResourceLocation(id, DRY), original);
        var order = java.util.List.copyOf(raw.keySet());
        bakery.bakedTopLevelModels.putAll(raw);
        String second = FurnitureProbe.snapshot(bakery);
        assert second.contains("hcRaw=[keys=3 pairs=1 unsupported=0 different=0 equal=1 sameModel=1") : second;
        assert second.contains("hcBakedPairs=1 sameBaked=1") : second;
        bakery.bakedTopLevelModels.put(new ModelResourceLocation(id, WET), new Object());
        assert FurnitureProbe.snapshot(bakery).contains("hcBakedPairs=1 sameBaked=0");
        assert order.equals(java.util.List.copyOf(raw.keySet())) && !bakery.modelBakeryLock.isLocked();
        assert FurnitureProbe.snapshot(new Object()).startsWith("unavailable=");
        assert FurnitureProbe.snapshot(new Bakery()).contains("hcFiles=0");
    }

    public static void main(String[] args) throws Exception {
        if (!CheckFurnitureProbe.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        controls();
        var digest = MessageDigest.getInstance("SHA-256");
        var totals = new FurnitureProbe.Counts();
        int files = 0, skipped = 0;
        var root = Path.of(args[0]);
        try (var paths = Files.walk(root)) {
            for (var file : paths.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                var bytes = Files.readAllBytes(file);
                digest.update(root.relativize(file).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                digest.update((byte) 0);
                digest.update(MessageDigest.getInstance("SHA-256").digest(bytes));
                var json = JsonParser.parseString(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
                if (json.getAsJsonObject().has("multipart") || !json.getAsJsonObject().has("variants")) {
                    skipped++;
                    continue;
                }
                var def = BlockModelDefinition.fromJsonElement(new BlockModelDefinition.Context(), json);
                totals.inspect(def.getVariants());
                files++;
            }
        }
        if (files == 0) throw new IllegalStateException("No variant files");
        System.out.println("controls=passed files=" + files + " skipped=" + skipped + " " + totals);
        System.out.println("hcSha256=" + HexFormat.of().formatHex(digest.digest()));
    }
}
