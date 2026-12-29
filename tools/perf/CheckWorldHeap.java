import com.cybersicilian.exile_core.budget.RecipeText;
import com.cybersicilian.exile_core.budget.TemplatePositions;
import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import com.google.gson.*;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

public final class CheckWorldHeap {
    static void weave() throws Exception {
        var transform = OfflineMixin.start("world.json");
        for (String name : List.of("net.minecraft.client.server.IntegratedServer",
                "net.mehvahdjukaar.moonlight.api.resources.recipe.BlockTypeSwapIngredient",
                "net.minecraft.world.item.crafting.Ingredient",
                "net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager",
                "net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate",
                "net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener")) {
            String resource = name.replace('.', '/') + ".class";
            try (var in = ClassLoader.getSystemResourceAsStream(resource)) {
                var node = new ClassNode();
                byte[] bytes = transform.transformClassBytes(name, name, in.readAllBytes());
                new ClassReader(bytes).accept(node, 0);
                var calls = new ArrayList<String>();
                for (var m : node.methods) {
                    if (!Set.of("tickServer", "readStructure", "loadPalette", "scanDirectory", "hasNoItems").contains(m.name)) continue;
                    for (var i : m.instructions) if (i instanceof MethodInsnNode call) {
                        if (call.name.contains("exile$")) calls.add(call.name.substring(call.name.indexOf("exile$")));
                        if (Set.of("simulationDistance", "renderDistance", "setViewDistance",
                                "setSimulationDistance").contains(call.name)) calls.add(call.name);
                    }
                }
                System.out.println(name + " " + calls);
                if (name.endsWith("Server")) assert calls.equals(List.of("renderDistance", "exile$view",
                        "setViewDistance", "simulationDistance", "exile$simulation", "setSimulationDistance"));
                else if (name.endsWith("TemplateManager")) assert calls.equals(List.of("exile$templateInput"));
                else if (name.endsWith("Template")) assert calls.equals(List.of("exile$templatePos", "exile$templateBlock"));
                else if (name.endsWith("SwapIngredient")) {
                    assert node.interfaces.contains("com/cybersicilian/exile_core/budget/SwapInput");
                    assert node.methods.stream().anyMatch(m -> m.name.equals("exile$uncachedInput"));
                    CheckIngredients.verifyConversion(node);
                } else if (name.endsWith(".Ingredient")) {
                    assert calls.equals(List.of("exile$populated"));
                    CheckIngredients.verifyShortcut(node);
                } else {
                    assert calls.size() == 1 && calls.getFirst().startsWith("exile$recipe");
                    Path output = Path.of("woven",resource);
                    Files.createDirectories(output.getParent());
                    Files.write(output, bytes);
                }
            }
        }
    }

    // Copycats wraps this same NEW. Its migration must enclose our lookup even on cache hits.
    static void migration(boolean first) throws Exception {
        String name = "net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate";
        var mixin = first ? OfflineMixin.start("cats.json", "world.json") : OfflineMixin.start("world.json", "cats.json");
        var node = new ClassNode();
        try (var in = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
            new ClassReader(mixin.transformClassBytes(name, name, in.readAllBytes())).accept(node, 0);
        }
        var chain = new ArrayList<String>();
        for (var method : node.methods) {
            for (var insn : method.instructions) if (insn instanceof MethodInsnNode call) {
                if (method.name.equals("loadPalette") && call.name.endsWith("$migrateStructure")) chain.add("wrap");
                if (method.name.endsWith("$migrateStructure")) {
                    if (call.owner.endsWith("/Operation") && call.name.equals("call")) chain.add("original");
                    if (call.owner.endsWith("/MigrationManager") && call.name.equals("migrateStructure")) chain.add("migration");
                }
                if (method.name.startsWith("mixinextras$bridge") && call.name.endsWith("$exile$templateBlock"))
                    chain.add("bridge");
                if (method.name.endsWith("$exile$templateBlock") && call.owner.endsWith("/TemplatePositions")
                        && call.name.equals("block")) chain.add("lookup");
            }
        }
        assert chain.contains("original") && chain.indexOf("original") < chain.indexOf("migration") : chain;
        Collections.sort(chain);
        assert chain.equals(List.of("bridge", "lookup", "migration", "original", "wrap")) : chain;
        System.out.println("Copycats first=" + first + " " + chain);
    }

    static long live() {
        System.gc();
        var rt = Runtime.getRuntime();
        return rt.totalMemory() - rt.freeMemory();
    }

    static void recipes(Path mods, boolean shared) throws Exception {
        // In the client this helper is generated during weaving, here each measurement gets a fresh JVM.
        String name = "net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener";
        var sources = ClassLoader.getSystemResources(name.replace('.', '/') + ".class");
        if (shared) sources.nextElement(); // skip the woven class at the front of the classpath
        try (var raw = sources.nextElement().openStream()) {
            OfflineMixin.start("world.json").transformClassBytes(name, name, raw.readAllBytes());
        }
        var g = new Gson();
        var pack = InstalledAssets.pack("test");
        var files = new LinkedHashMap<ResourceLocation, Resource>();
        var jars = new ArrayList<ZipFile>();
        try (var listing = Files.list(mods)) {
            for (var path : listing.sorted().toList()) {
                if (!path.getFileName().toString().matches("(create-1\\..*|exile_core|goety-.*|electrodynamics-.*|botania-.*|oritech-.*|alexscaves-.*)\\.jar")) continue;
                var jar = new ZipFile(path.toFile());
                jars.add(jar);
                for (var e : Collections.list(jar.entries())) {
                    String[] parts = e.getName().split("/",3);
                    if (parts.length == 3 && parts[0].equals("data") && parts[2].startsWith("recipe/")
                            && parts[2].endsWith(".json"))
                        files.put(ResourceLocation.fromNamespaceAndPath(parts[1],parts[2]), new Resource(pack, () -> jar.getInputStream(e)));
                }
            }
        }
        assert !files.isEmpty();
        var manager = (ResourceManager) Proxy.newProxyInstance(CheckWorldHeap.class.getClassLoader(),
                new Class<?>[]{ResourceManager.class}, (p, m, a) -> {
                    if (!m.getName().equals("listResources")) throw new AssertionError(m);
                    return files;
                });
        var result = new HashMap<ResourceLocation, JsonElement>();
        long before = live();
        SimpleJsonResourceReloadListener.scanDirectory(manager, "recipe", g, result);
        long bytes = live() - before;
        assert result.size() == files.size() : result.size() + " / " + files.size();
        int repeated = 0;
        var seen = new HashMap<String, JsonElement>();
        for (var e : files.entrySet()) {
            String path = e.getKey().getPath();
            var id = e.getKey().withPath(path.substring(7, path.length()-5));
            var actual = result.get(id);
            try (var reader = e.getValue().openAsReader()) {
                assert JsonParser.parseReader(reader).toString().equals(actual.toString()) : id;
            }
            if (actual.isJsonObject() && actual.getAsJsonObject().get("type") instanceof JsonPrimitive type) {
                if (seen.put(type.getAsString(), type) == type) repeated++;
            }
        }
        assert shared ? repeated > 0 : repeated == 0;
        System.out.printf("shared=%s files=%d bytes=%d repeated types=%d%n", shared, files.size(), bytes, repeated);
        for (var jar : jars) jar.close();
    }

    static void positions(Path mods) throws Exception {
        var seen = new HashMap<BlockPos,BlockPos>();
        int count = 0, reused = 0, samples = 0;
        try (var listing = Files.list(mods)) {
            for (var path : listing.sorted().toList()) {
                if (!path.getFileName().toString().matches("(AdditionalStructures|Explorify|MoogsVoyager|dungeons-and-taverns-v).*\\.jar")) continue;
                try (var jar = new ZipFile(path.toFile())) {
                    int n = 0;
                    for (var e : Collections.list(jar.entries())) {
                        if (!e.getName().contains("/structure/") || !e.getName().endsWith(".nbt") || e.getSize()>100000) continue;
                        if (++n > 64) break;
                        try (var in = jar.getInputStream(e)) {
                            var tag = NbtIo.readCompressed(in, NbtAccounter.create(32L<<20));
                            samples++;
                            for (var raw : tag.getList("blocks",Tag.TAG_COMPOUND)) {
                                var pos = ((CompoundTag)raw).getList("pos",Tag.TAG_INT);
                                int x = pos.getInt(0), y = pos.getInt(1), z = pos.getInt(2);
                                var actual = TemplatePositions.get(x,y,z);
                                assert actual.equals(new BlockPos(x,y,z)) && actual.getClass() == BlockPos.class;
                                if (seen.put(actual,actual) == actual) reused++;
                                count++;
                            }
                        }
                    }
                }
            }
        }
        assert reused > 0;
        assert TemplatePositions.get(-1,0,0).getX() == -1;
        assert TemplatePositions.get(48,32,48).equals(new BlockPos(48,32,48));
        assert TemplatePositions.get(47,31,47) == TemplatePositions.get(47,31,47);
        System.out.printf("templates=%d positions=%d reused=%d%n", samples, count, reused);
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("migration")) { migration(Boolean.parseBoolean(args[1])); return; }
        if (args[0].equals("weave")) { weave(); return; }
        if (args[0].equals("positions")) {
            var pool = new RecipeText();
            var input = JsonParser.parseString("{\"Aa\":[1.00,1e3,null,true,{\"BB\":\"Aa\"}],\"BB\":\"BB\"}");
            var one = pool.compact(input).getAsJsonObject();
            var two = pool.compact(input.deepCopy()).getAsJsonObject();
            assert one.toString().equals(input.toString()) && two.toString().equals(input.toString());
            one.getAsJsonArray("Aa").get(4).getAsJsonObject().remove("BB");
            assert two.toString().equals(input.toString());
            positions(Path.of(args[1]));
        } else recipes(Path.of(args[1]), args[0].equals("shared"));
    }
}
