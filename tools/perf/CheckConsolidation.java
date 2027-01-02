import com.cybersicilian.exile.compat.unload.CutIds;
import com.cybersicilian.exile_core.client.perf.FurnitureLeaves;
import com.cybersicilian.exile_core.client.perf.SessionTextures;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;

public final class CheckConsolidation {
    static void weave() throws Exception {
        var transformer = OfflineMixin.start("consolidation.json");
        for (var name : List.of("net.minecraft.client.renderer.block.model.BlockModelDefinition$Deserializer",
                "net.minecraft.client.renderer.texture.TextureManager")) {
            String path = name.replace('.', '/') + ".class";
            try (var input = ClassLoader.getSystemResourceAsStream(path)) {
                var original = input.readAllBytes();
                byte[] result = transformer.transformClassBytes(name, name, original);
                if (Arrays.equals(original, result)) throw new AssertionError(name);
                var dest = Path.of("woven", path);
                Files.createDirectories(dest.getParent());
                Files.write(dest, result);
            }
        }
    }

    static void audit(Path table) throws Exception {
        FMLPaths.loadAbsolutePaths(Path.of("").toAbsolutePath());
        Files.createDirectories(CutIds.FILE.getParent());
        Files.copy(table, CutIds.FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        var key = ResourceLocation.parse("bakery:small_cooking_pot");
        boolean auditing = Boolean.getBoolean("exile.unload.audit");
        assert CutIds.isCut(Registries.BLOCK, key) == auditing;
        assert !CutIds.isCut(Registries.ITEM, ResourceLocation.parse("create_connected:brass_gearbox"));
        assert !CutIds.isCut(Registries.FLUID, key);
        assert !CutIds.refuse(Registries.BLOCK, key);
        assert !CutIds.enabled("mysticalagriculture");
        System.out.println("Registry audit=" + auditing + ", refused nothing");
    }

    static void recipes() {
        var pool = new com.cybersicilian.exile_core.budget.RecipeText();
        String src = "[true,false,0,-0,1,1.0,1e0,1.00,1.00001,9007199254740993,{\"x\":true}]";
        var a = pool.compact(JsonParser.parseString(src)).getAsJsonArray();
        var b = pool.compact(JsonParser.parseString(src)).getAsJsonArray();
        assert a.toString().equals(src) && b.toString().equals(src);
        if (Boolean.getBoolean("exilecraft.experiment.recipeScalars")) {
            assert a.get(0) == b.get(0);
            var previous = pool.compact(JsonParser.parseString("123.00"));
            assert previous == pool.compact(JsonParser.parseString("123.00"));
            assert previous != pool.compact(JsonParser.parseString("123"));
        }
        a.get(10).getAsJsonObject().remove("x");
        assert b.toString().equals(src);
        var n = new java.util.concurrent.atomic.AtomicInteger(3);
        var custom = new com.google.gson.JsonPrimitive(n);
        assert pool.compact(custom) == custom;
        n.incrementAndGet();
        assert custom.getAsInt() == 4;
    }

    static void textures() {
        assert SessionTextures.Owner.class.isAssignableFrom(TextureManager.class);
        var session = new SessionTextures();
        Map<ResourceLocation, AbstractTexture> live = new HashMap<>();
        for (String name : List.of("plain", "aliased", "override", "changed", "alias", "old", "custom", "normal_n")) {
            var id = ResourceLocation.parse("superbwarfare:textures/overlay/" + name + ".png");
            var texture = name.equals("custom") ? new SimpleTexture(id) {} : new SimpleTexture(id);
            session.observe(id, texture);
            if (!name.equals("old")) live.put(id, name.equals("changed") ? new SimpleTexture(id) : texture);
            if (name.equals("aliased")) live.put(ResourceLocation.parse("mod:copy"), texture);
        }
        var boss = ResourceLocation.parse("exile_frontier:textures/entity/boss.png");
        var texture = new SimpleTexture(boss);
        session.observe(boss, texture);
        live.put(boss, texture);
        int released = session.retire(live, id -> !id.getPath().contains("override"), live::remove);
        assert released == 3 && !live.containsKey(boss);
        for (String name : List.of("aliased", "override", "changed", "custom", "normal_n"))
            assert live.containsKey(ResourceLocation.parse("superbwarfare:textures/overlay/" + name + ".png"));
        assert session.retire(live, id -> true, live::remove) == 0;
    }

    static BlockModelDefinition parse(String source) {
        return BlockModelDefinition.fromJsonElement(new BlockModelDefinition.Context(), JsonParser.parseString(source));
    }

    static void models(Path directory) throws Exception {
        String model = "{\"model\":\"everycomp:block/hc/test/bench\"}";
        String both = "{\"variants\":{\"waterlogged=true\":" + model + ",\"waterlogged=false\":" + model + "}}";
        for (String json : List.of(both.replaceFirst("bench", "other"), both.replaceFirst("bench\"", "bench\",\"uvlock\":true"),
                both.replaceFirst("bench\"", "bench\",\"weight\":2"), both.replaceFirst("bench\"", "bench\",\"y\":90"))) {
            var def = parse(json);
            assert def.getVariant("waterlogged=true").getVariants().getFirst()
                    != def.getVariant("waterlogged=false").getVariants().getFirst();
        }
        var a = parse(both);
        var b = parse(both);
        var wet = a.getVariant("waterlogged=true").getVariants();
        var dry = a.getVariant("waterlogged=false").getVariants();
        boolean enabled = FurnitureLeaves.ENABLED;
        for (String json : List.of(both.replace("everycomp", "test"), both.replace(model, "[" + model + "," + model + "]"))) {
            var def = parse(json);
            var left = def.getVariant("waterlogged=true").getVariants();
            var right = def.getVariant("waterlogged=false").getVariants();
            assert left != right && (left.getFirst() == right.getFirst()) == enabled;
        }
        assert (wet.getFirst() == dry.getFirst()) == enabled;
        assert wet.getFirst() != b.getVariant("waterlogged=true").getVariants().getFirst();
        wet.clear();
        assert dry.size() == 1;
        int sources = 0, equal = 0, shared = 0;
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".json")).toList()) {
                var def = parse(Files.readString(path));
                sources++;
                for (var entry : def.getVariants().entrySet()) {
                    var key = entry.getKey();
                    if (!key.contains("waterlogged=true")) continue;
                    var counterpart = def.getVariants().get(key.replace("waterlogged=true", "waterlogged=false"));
                    if (!entry.getValue().equals(counterpart)) continue;
                    var left = entry.getValue().getVariants();
                    var right = counterpart.getVariants();
                    assert left != right;
                    equal++;
                    if (left.getFirst() == right.getFirst()) shared++;
                }
            }
        }
        System.out.printf("%d definitions, %d wet/dry matches, %d shared leaves%n", sources, equal, shared);
        assert equal > 0 && (enabled ? shared > 0 : shared == 0);
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) { weave(); return; }
        audit(Path.of(args[0]));
        recipes();
        textures();
        models(Path.of(args[1]));
    }
}
