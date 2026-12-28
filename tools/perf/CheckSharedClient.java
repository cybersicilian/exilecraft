import com.cybersicilian.exile_core.client.perf.FrameStrips;
import com.cybersicilian.exile_core.ui.client.SketchFrame;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import com.cybersicilian.exile_core.recipes.*;
import com.cybersicilian.exile_core.recipes.page.Page;
import com.cybersicilian.exile_core.recipes.page.PageSheet;
import com.mojang.blaze3d.platform.NativeImage;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

public class CheckSharedClient {
    static ResourceLocation id(String path) { return ResourceLocation.withDefaultNamespace(path); }
    record Tile(int width, int height, ResourceLocation name) implements net.minecraft.client.renderer.texture.Stitcher.Entry {}
    static void shelves() {
        var random = new Random(3709);
        int wins = 0;
        for (int run = 0; run < 512; run++) {
            var baseline = new net.minecraft.client.renderer.texture.Stitcher<Tile>(1024, 1024, 0);
            var packed = new com.cybersicilian.exile_core.client.perf.ShelfStitcher<Tile>(1024, 0, 0);
            int count = 2 + random.nextInt(80);
            for (int i = 0; i < count; i++) {
                var tile = new Tile(1 + random.nextInt(45), 1 + random.nextInt(45), id("t" + i));
                baseline.registerSprite(tile);
                packed.registerSprite(tile);
            }
            baseline.stitch();
            packed.stitch();
            int w = packed.getWidth(), h = packed.getHeight();
            boolean win = w * h < baseline.getWidth() * baseline.getHeight();
            if (win) wins++;
            assert w <= baseline.getWidth() && h <= baseline.getHeight();
            var expected = new LinkedHashMap<Tile, Integer>();
            baseline.gatherSprites((tile, x, y) -> expected.put(tile, y * w + x));
            var iter = expected.keySet().iterator();
            var occupied = new BitSet(w * h);
            packed.gatherSprites((tile, x, y) -> {
                assert iter.next() == tile;
                assert x >= 0 && y >= 0 && x + tile.width <= w && y + tile.height <= h;
                if (!win) assert expected.get(tile) == y * w + x;
                for (int i = 0; i < tile.height; i++) {
                    int start = (y + i) * w + x;
                    int next = occupied.nextSetBit(start);
                    assert next < 0 || next >= start + tile.width;
                    occupied.set(start, start + tile.width);
                }
            });
            assert !iter.hasNext() && expected.size() == count;
        }
        assert wins > 0 && wins < 512;
        System.out.println("512 seeded layouts, " + wins + " smaller, no overlaps or reordered sprites");
    }

    static void atlas() throws Exception {
        shelves();
        System.setProperty("exilecraft.optimize.smallAtlases", "true");
        String name = "net.minecraft.client.renderer.texture.SpriteLoader";
        var mixin = OfflineMixin.start("shared.json");
        var bytes = mixin.transformClassBytes(name, name, bytes(name));
        var lookup = java.lang.invoke.MethodHandles.privateLookupIn(
                net.minecraft.client.renderer.texture.TextureAtlasSprite.class, java.lang.invoke.MethodHandles.lookup());
        Class<?> type = lookup.defineClass(bytes);
        var ctor = type.getConstructor(ResourceLocation.class, int.class, int.class, int.class);
        var method = type.getDeclaredMethod("stitch", List.class, int.class, java.util.concurrent.Executor.class);
        var direct = (java.util.concurrent.Executor) Runnable::run;
        for (String path : List.of("textures/atlas/gui.png", "textures/atlas/blocks.png", "other")) {
            for (boolean enabled : List.of(false, true)) {
                System.setProperty("exilecraft.optimize.shrinkAtlas", String.valueOf(enabled));
                int previous = 16;
                for (int size : new int[]{128, 16, 128}) {
                    var loader = ctor.newInstance(id(path), 4096, previous, previous);
                    try (var sprite = new SpriteContents(id("missingno"), new FrameSize(size, size),
                            new NativeImage(size, size, true), ResourceMetadata.EMPTY)) {
                        var result = (SpriteLoader.Preparations) method.invoke(loader, List.of(sprite), 0, direct);
                        int expect = enabled && !path.equals("other") ? size : Math.max(size, previous);
                        assert result.width() == expect && result.height() == expect : path;
                        previous = result.width();
                    }
                }
            }
        }
        System.out.println("Woven SpriteLoader, 18 allocation checks passed");
    }

    static byte[] bytes(String name) throws Exception {
        try (var in = CheckSharedClient.class.getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
            return in.readAllBytes();
        }
    }

    static int lambdas(byte[] bytes) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int n = 0;
        for (var method : node.methods) for (var ins : method.instructions)
            if (ins instanceof InvokeDynamicInsnNode call && call.bsm.getOwner().endsWith("LambdaMetafactory")) n++;
        return n;
    }

    static void sites(String jar) throws Exception {
        int before = 0, after = 0;
        try (var zip = new ZipFile(jar)) {
            for (String suffix : List.of("recipes/RecipeBook$Written", "ledger/client/LedgerScreen", "ledger/client/AdvancementRecipes")) {
                String path = "com/cybersicilian/exile_core/" + suffix;
                before += lambdas(zip.getInputStream(zip.getEntry(path + ".class")).readAllBytes());
                after += lambdas(bytes(path));
            }
        }
        System.out.printf("Lambda sites for Written, LedgerScreen and AdvancementRecipes, installed %d, candidate %d%n", before, after);
    }

    static Thing thing(String key) {
        return (Thing) Proxy.newProxyInstance(Thing.class.getClassLoader(), new Class[]{Thing.class},
                (p, m, a) -> key);
    }

    static void recipes() throws Exception {
        var writer = new RecipeBook.Writer();
        var a = new PageKind(id("a"), null, null);
        var b = new PageKind(id("b"), null, null);
        var shared = new Things(List.of(thing("s"), thing("s")), 1);
        var other = new Things(List.of(thing("t")), 1);
        class TestPage extends Page {
            TestPage(PageKind kind, Things in) {
                super(kind, kind.id(), 1, 1);
                outputs.add(shared);
                inputs.add(in);
                catalysts.add(in);
            }
            protected void draw(PageSheet sheet) {}
        }
        var p = new TestPage(a, other);
        var q = new TestPage(a, shared);
        var r = new TestPage(b, shared);
        writer.page(p);
        writer.page(q);
        writer.page(r);
        writer.maker(a, shared);
        var ctor = Class.forName(RecipeBook.class.getName() + "$Written").getDeclaredConstructor(RecipeBook.Writer.class);
        ctor.setAccessible(true);
        var index = (RecipeBook.Source) ctor.newInstance(writer);
        assert List.copyOf(index.kinds(thing("s"), RecipeBook.Look.MAKING)).equals(List.of(a, b));
        assert index.leaves(a, thing("s"), RecipeBook.Look.MAKING).equals(List.of(p, q));
        assert index.leaves(a, thing("s"), RecipeBook.Look.USING).equals(List.of(q, p));
        assert index.leaves(b, thing("s"), RecipeBook.Look.USING).equals(List.of(r));
        var one = index.leaves(a, thing("t"), RecipeBook.Look.USING);
        assert one.equals(List.of(p)) && one == index.leaves(a, thing("t"), RecipeBook.Look.USING);
        try { one.clear(); throw new AssertionError(); } catch (UnsupportedOperationException ok) {}
        assert index.leaves(a, thing("missing"), RecipeBook.Look.USING).isEmpty();
        System.out.println("Ordered recipes, stations, duplicates, misses and frozen list reuse passed");
    }

    static ResourceManager manager(Map<ResourceLocation, Resource> files) {
        return (ResourceManager) Proxy.newProxyInstance(ResourceManager.class.getClassLoader(), new Class[]{ResourceManager.class},
                (p, m, args) -> Optional.ofNullable(files.get(args[0])));
    }

    static void strips(Path mods) throws Exception {
        int checked = 0, changed = 0, frames = 0, saved = 0;
        var liquids = new java.util.TreeSet<String>();
        var loader = SpriteResourceLoader.create(List.of(AnimationMetadataSection.SERIALIZER));
        try (var jars = Files.list(mods)) {
            for (var jar : jars.filter(p -> p.getFileName().toString().matches(
                    "(?i)(simplehats|legendary_monsters|electrodynamics|nuclearscience|createdieselgenerators|delightfulcreators|createcafe|garnished).*\\.jar")).toList()) {
                try (var zip = new ZipFile(jar.toFile())) {
                    for (var file : Collections.list(zip.entries())) {
                        String path = file.getName();
                        if (!path.matches("assets/[^/]+/textures/(item|block|fluid)/.*\\.png\\.mcmeta")) continue;
                        String[] parts = path.split("/", 4);
                        var id = ResourceLocation.fromNamespaceAndPath(parts[1], parts[3].replace(".png.mcmeta", ""));
                        var pack = InstalledAssets.pack("mod/" + parts[1]);
                        var png = zip.getEntry(path.replace(".mcmeta", ""));
                        if (png == null) continue;
                        var meta = ResourceMetadata.fromJsonStream(zip.getInputStream(file));
                        var resource = new Resource(pack, () -> zip.getInputStream(png), () -> meta);
                        var files = new HashMap<ResourceLocation, Resource>();
                        for (String suffix : List.of(".png.mcmeta", "_n.png", "_s.png", "_e.png")) {
                            if (zip.getEntry(path.replace(".png.mcmeta", suffix)) != null)
                                files.put(id.withPrefix("textures/").withSuffix(suffix), resource);
                        }
                        var wrapper = new FrameStrips(loader, manager(files));
                        try (var old = loader.loadSprite(id, resource); var now = wrapper.loadSprite(id, resource)) {
                            checked++;
                            int size = old.width();
                            if (old.getOriginalImage().getHeight() == now.getOriginalImage().getHeight()) continue;
                            changed++;
                            if (id.getPath().endsWith("_flow") || id.getPath().endsWith("_still"))
                                liquids.add(id.getNamespace());
                            var section = old.metadata().getSection(AnimationMetadataSection.SERIALIZER).orElseThrow();
                            assert !section.isInterpolatedFrames();
                            section.forEachFrame((i, t) -> { throw new AssertionError("explicit"); });
                            var order = new ArrayList<Integer>();
                            now.metadata().getSection(AnimationMetadataSection.SERIALIZER).orElseThrow().forEachFrame((i, t) -> {
                                assert t == section.getDefaultFrameTime();
                                order.add(i);
                            });
                            assert order.size() * size == old.getOriginalImage().getHeight();
                            frames += order.size();
                            old.increaseMipLevel(4);
                            now.increaseMipLevel(4);
                            for (int k = 0; k <= 4; k++) {
                                int edge = size >> k;
                                var a = old.byMipLevel[k];
                                var b = now.byMipLevel[k];
                                saved += edge * (a.getHeight() - b.getHeight()) * 4;
                                for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < edge; x++)
                                    assert a.getPixelRGBA(x, y) == b.getPixelRGBA(x, order.get(y / edge) * edge + y % edge) : id;
                            }
                            var custom = new Resource(InstalledAssets.pack("file/custom"), resource::open, () -> meta);
                            for (int test = 0; test < 3; test++) {
                                if (test == 1) files.put(id.withPrefix("textures/").withSuffix("_n.png"), custom);
                                if (test == 2) {
                                    files.clear();
                                    files.put(id.withPrefix("textures/").withSuffix(".png.mcmeta"), custom);
                                }
                                try (var skipped = wrapper.loadSprite(id, test == 0 ? custom : resource)) {
                                    assert skipped.getOriginalImage().getHeight() == old.getOriginalImage().getHeight();
                                }
                            }
                        }
                    }
                }
            }
        }
        assert changed > 0;
        assert liquids.containsAll(List.of("createcafe", "createdieselgenerators", "delightfulcreators", "garnished"));
        System.out.println("Fluid sources repacked: " + liquids);
        System.out.printf("%d strips checked, %d repacked, %d timed frames, five levels matched, %d image bytes removed%n",
                checked, changed, frames, saved);
    }

    static java.lang.reflect.Field field(Class<?> type, String name) throws Exception {
        var f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    static void room() throws Exception {
        String client = "com.cybersicilian.exile_core.ledger.client.";
        Class<?> levels = Class.forName(client + "HomeLevels");
        Class<?> view = Class.forName(client + "RoomSketch$View");
        var home = new com.cybersicilian.exile_core.ledger.LedgerView.Home(false, false, 0, 0, 0,
                new int[0], List.of(), 0, 1, true, null);
        var load = levels.getDeclaredMethod("of", home.getClass());
        load.setAccessible(true);
        Object storeys = load.invoke(null, home);
        var clear = levels.getDeclaredMethod("clear");
        clear.setAccessible(true);
        clear.invoke(null);
        assert field(levels, "of").get(null) == null && field(levels, "read").get(null) == null;
        var random = new Random(8);
        var turn = field(Class.forName(client + "RoomSketch"), "turn");
        int[] cells = random.ints(3000, 0, 1 << 24).toArray();
        var cut = new com.cybersicilian.exile_core.house.RoomCutaway(0, 0, 0, List.of(), cells, new byte[cells.length]);
        var of = view.getDeclaredMethod("of", cut.getClass(), levels, int.class, int.class, int.class, int.class, int.class);
        of.setAccessible(true);
        for (int r = 0; r < 4; r++) {
            turn.setInt(null, r);
            Object v = of.invoke(null, cut, storeys, 0, 1, 2, 200, 120);
            double a = Math.toRadians(-45 + r * 90), t = Math.toRadians(30);
            float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
            for (int cell : cells) for (int k = 0; k < 8; k++) {
                float x = (cell >> 16 & 255) + (k & 1);
                float y = (cell >> 8 & 255) + (k >> 1 & 1);
                float z = (cell & 255) + (k >> 2);
                double near = z * Math.cos(a) - x * Math.sin(a);
                float px = (float) (x * Math.cos(a) + z * Math.sin(a));
                float py = (float) -(y * Math.cos(t) - near * Math.sin(t));
                x0 = Math.min(x0, px);
                x1 = Math.max(x1, px);
                y0 = Math.min(y0, py);
                y1 = Math.max(y1, py);
            }
            float scale = Math.min(30, Math.min(196 / (x1 - x0), 116 / (y1 - y0)));
            assert scale == field(view, "perBlock").getFloat(v);
            assert 101 - scale * (x0 + x1) / 2 == field(view, "ox").getFloat(v);
            assert 62 - scale * (y0 + y1) / 2 == field(view, "oy").getFloat(v);
        }
        System.out.println("Home cache release and 3,000-cell projection bounds at four angles passed");
    }

    static void targets() throws Exception {
        // No GL calls. Use the real transfer code with a dimension-only TextureTarget.
        com.mojang.blaze3d.systems.RenderSystem.initRenderThread();
        class Target extends com.mojang.blaze3d.pipeline.TextureTarget {
            Target(boolean depth) { super(800, 600, depth, false); }
            @Override public void resize(int w, int h, boolean clear) { width = w; height = h; }
        }
        var t = new Target(true);
        var busy = field(SketchFrame.class, "active");
        assert !SketchFrame.restoreIdle(new Target(false));
        assert SketchFrame.restoreIdle(t);
        assert SketchFrame.takeIdle(800, 601) == null;
        busy.setInt(null, 1);
        assert SketchFrame.takeIdle(800, 600) == null;
        busy.setInt(null, 0);
        assert SketchFrame.takeIdle(800, 600) == t;
        assert SketchFrame.takeIdle(800, 600) == null;
        var second = new Target(true);
        assert SketchFrame.restoreIdle(second);
        assert !SketchFrame.restoreIdle(t);
        assert SketchFrame.takeIdle(800, 600) == second;
        System.out.println("Depth, dimensions, active use, exclusive checkout and overlap passed");
    }

    static void models() throws Exception {
        var flowers = Class.forName("com.cybersicilian.exile_core.client.bloom.SeasonalFlowers");
        var stages = (ModelData[]) field(flowers, "STAGE_ONLY").get(null);
        var key = (ModelProperty<?>) field(flowers, "STAGE").get(null);
        var extra = new ModelProperty<String>();
        for (var stage : com.cybersicilian.exile.rules.growth.BloomStage.values()) {
            ModelData shared = stages[stage.ordinal()];
            assert shared.get(key) == stage;
            assert shared.derive().with(extra, "x").build().get(extra).equals("x");
            assert !shared.has(extra);
        }
        var swings = Class.forName("com.cybersicilian.exile_core.client.motion.HiddenWhileSwinging");
        ModelData hidden = (ModelData) field(swings, "HIDDEN_ONLY").get(null);
        assert Boolean.TRUE.equals(hidden.get((ModelProperty<?>) field(swings, "HIDDEN").get(null)));
        System.out.println("Bloom and swing model data, derived values isolated");
    }

    public static void main(String[] args) throws Exception {
        room();
        targets();
        models();
        sites(args[0] + "/exile_core.jar");
        recipes();
        strips(Path.of(args[0]));
        atlas();
    }
}
