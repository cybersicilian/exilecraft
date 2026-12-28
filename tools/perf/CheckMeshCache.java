import com.cybersicilian.exile_core.client.optional.CompactAnimationKeys.PackedGeometry;
import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.Executors;
import java.util.zip.ZipFile;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.animation.AnimationProcessor;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.FileLoader;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;

/** Replay the .7 primary-namespace models with the GeckoLib built-in factory in a fresh JVM. */
public final class CheckMeshCache {
    private static final Map<ResourceLocation, BakedGeoModel> MODELS = new TreeMap<>();
    private static final Map<String, Integer> CUBES = new TreeMap<>();
    private static Method hook;
    private static int packed, vertices, compared;
    private static boolean controls;

    private static long used() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static ResourceManager manager(String name, ZipFile zip) {
        var source = InstalledAssets.pack(name);
        return (ResourceManager) Proxy.newProxyInstance(CheckMeshCache.class.getClassLoader(),
                new Class<?>[]{ResourceManager.class}, (proxy, method, args) -> {
                    var id = (ResourceLocation) args[0];
                    var entry = zip.getEntry("assets/" + id.getNamespace() + "/" + id.getPath());
                    var r = new Resource(source, () -> zip.getInputStream(entry));
                    return switch (method.getName()) {
                        case "getResource" -> Optional.of(r);
                        case "getResourceOrThrow" -> r;
                        default -> throw new UnsupportedOperationException(method.getName());
                    };
                });
    }

    private static int count(List<GeoBone> bones) {
        int n = 0;
        for (var b : bones) n += b.getCubes().size() + count(b.getChildBones());
        return n;
    }

    private static BakedGeoModel call(BakedModelFactory factory, GeometryTree tree, BakedGeoModel model,
            ResourceManager manager, ResourceLocation id) throws Exception {
        Operation<BakedGeoModel> original = args -> {
            assert args[0] == factory && args[1] == tree;
            return model;
        };
        return (BakedGeoModel) hook.invoke(null, factory, tree, original, manager, id);
    }

    // The public getter is exactly what triggers expansion. Inspect the pinned
    // field only in this offline fixture when checking that nothing expanded.
    private static int stored(List<GeoBone> bones) throws Exception {
        var field = GeoBone.class.getDeclaredField("cubes");
        field.setAccessible(true);
        int n = 0;
        for (var bone : bones)
            n += ((List<?>) field.get(bone)).size() + stored(bone.getChildBones());
        return n;
    }

    private static void skeletonControls(BakedGeoModel model) throws Exception {
        var empty = new GeoBone(null, "root", false, 0d, false, false);
        var left = fixture();
        var right = fixture();
        var leftList = left.getCubes();
        var rightList = right.getCubes();
        var bones = new ArrayList<>(List.of(empty, left, right));
        var result = PackedGeometry.pack(new BakedGeoModel(bones, model.properties()));
        assert result.getBone("corners").orElseThrow() == left;
        assert result.getBone("missing").isEmpty() && empty.getCubes().isEmpty();
        left.setHidden(true);
        assert result.topLevelBones().remove(1) == left;
        assert leftList.isEmpty() && rightList.isEmpty();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(left::getCubes);
            var b = pool.submit(right::getCubes);
            assert a.get() == leftList && b.get() == rightList;
        }
        assert leftList.size() == 16 && rightList.size() == 16 && left.isHidden();
        leftList.clear();
        assert left.getCubes().isEmpty() && right.getCubes().size() == 16;

        // Mixed owners must stay on the old traversal trigger as a whole.
        var custom = new GeoBone(null, "custom", false, 0d, false, false) {};
        var regular = fixture();
        var regularList = regular.getCubes();
        var customList = custom.getCubes();
        customList.addAll(fixture().getCubes());
        var mixed = PackedGeometry.pack(new BakedGeoModel(List.of(custom, regular), model.properties()), "custom"::equals);
        assert mixed.topLevelBones() instanceof PackedGeometry && customList.isEmpty() && regularList.isEmpty();
        assert mixed.topLevelBones().getFirst() == custom;
        assert customList.size() == 16 && regularList.size() == 16;
        // Independent bakes and reads can overlap during reload.
        try (var pool = Executors.newFixedThreadPool(3)) {
            var tasks = java.util.stream.IntStream.range(0, 12).mapToObj(i -> pool.submit(() -> {
                var bone = fixture();
                var expected = fixture();
                var point = bone.getCubes().getFirst().quads()[0].vertices()[0].position();
                point.x = i;
                expected.getCubes().getFirst().quads()[0].vertices()[0].position().x = i;
                var baked = PackedGeometry.pack(new BakedGeoModel(List.of(bone), model.properties()));
                return MeshParity.same(List.of(expected), baked.topLevelBones(), null);
            })).toList();
            for (var task : tasks) assert task.get() == 320;
        }
        System.out.println("PASS skeleton lookups, detached bones, concurrent cube reads, edits and custom owner fallback");
    }

    private static void indexSkeletons(boolean current, long start) throws Exception {
        var processor = new AnimationProcessor<>(null);
        int bones = 0;
        var groups = List.of("superbwarfare", "celestech", "exile_frontier");
        for (int group = 0; group <= groups.size(); group++) {
            for (var entry : MODELS.entrySet()) {
                int index = groups.indexOf(entry.getKey().getNamespace());
                if ((index == -1 ? groups.size() : index) != group) continue;
                var model = entry.getValue();
                processor.setActiveModel(model);
                for (var bone : processor.getRegisteredBones()) {
                    assert processor.getBone(bone.getName()) == bone;
                    assert bone.getInitialSnapshot() != null;
                    bones++;
                }
                assert model.getBone("__exile_absent__").isEmpty();
                if (model.topLevelBones() instanceof PackedGeometry)
                    assert (stored(model.topLevelBones()) == 0) == current;
            }
            if (group < groups.size()) System.out.printf("Indexed through %s %.2f MiB%n",
                    groups.get(group), (used() - start) / 1048576.);
        }
        assert bones == 19102;
        System.out.printf("Registered %d bones. After skeleton lookups %.2f MiB%n", bones, (used() - start) / 1048576.);
    }

    private static GeoBone fixture() {
        var bone = new GeoBone(null, "corners", false, 0d, false, false);
        for (int i = 0; i < 16; i++) {
            var points = new Vector3f[8];
            for (int j = 0; j < 8; j++)
                points[j] = new Vector3f((j & 1) == 0 ? -0f : 0f, j & 2, j & 4);
            // Two distinct vectors with identical bits must remain independently editable.
            points[7].set(points[6]);
            var faces = new GeoQuad[6];
            for (int f = 0; f < 5; f++) {
                var direction = Direction.values()[f];
                var normal = direction.step();
                if (f == 1) normal.x = -normal.x;
                if (f == 3) normal.y = 0.75f;
                float u = f == 2 ? Math.nextUp(0.5f) : -0f;
                float v = f == 4 ? Float.intBitsToFloat(0x7fc00123) : 0.25f;
                int offset = f % 2 * 4;
                var vertices = new GeoVertex[]{
                        new GeoVertex(points[offset], u, v),
                        new GeoVertex(points[offset + 1], u, f == 4 ? -7f : 1f),
                        new GeoVertex(points[offset + 2], 1f, 1f),
                        new GeoVertex(points[offset + 3], 1f, v)};
                if ((i & 1) != 0) {
                    var tmp = vertices[1];
                    vertices[1] = vertices[3];
                    vertices[3] = tmp;
                }
                faces[f] = new GeoQuad(vertices, normal, direction);
            }
            bone.getCubes().add(new GeoCube(faces, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, -0d, false));
        }
        return bone;
    }

    private static void sections(BakedGeoModel model) throws Exception {
        var base = fixture();
        var mount = new GeoBone(base, "Scope1", false, 0d, false, false);
        var lens = fixture();
        var rim = fixture();
        var nested = new GeoBone(mount, "Grip2", false, 0d, false, false);
        nested.getCubes().addAll(fixture().getCubes());
        base.getChildBones().add(mount);
        mount.getChildBones().addAll(List.of(lens, rim, nested));
        var glass = lens.getCubes();
        var metal = rim.getCubes();
        var grip = nested.getCubes();
        var input = new BakedGeoModel(List.of(base), model.properties());
        var result = PackedGeometry.pack(input, name -> name.endsWith("1") || name.endsWith("2"));
        assert result != input && result.topLevelBones().getFirst() == base;
        mount.setHidden(true);
        assert visible(result.topLevelBones()) == 16 && glass.isEmpty() && metal.isEmpty() && grip.isEmpty();
        mount.setHidden(false);
        nested.setHidden(true);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(lens::getCubes);
            var b = pool.submit(rim::getCubes);
            assert a.get() == glass && b.get() == metal;
        }
        assert visible(result.topLevelBones()) == 48 && grip.isEmpty();
        glass.removeLast();
        nested.setHidden(false);
        assert visible(result.topLevelBones()) == 63 && nested.getCubes() == grip && grip.size() == 16;
        assert lens.getCubes() == glass && glass.size() == 15;
        System.out.println("PASS nested attachment visibility, concurrent first use and persistent edits");
    }

    private static void layouts(BakedGeoModel model) {
        var expected = List.of(fixture());
        var restored = PackedGeometry.pack(new BakedGeoModel(List.of(fixture()), model.properties()));
        assert restored.topLevelBones() instanceof PackedGeometry;
        assert MeshParity.same(expected, restored.topLevelBones(), null) == 320;
        var cubes = restored.topLevelBones().getFirst().getCubes();
        cubes.getFirst().quads()[0].normal().x = 77f;
        assert cubes.get(1).quads()[0].normal().x != 77f;

        // Reject a ninth distinct corner at the last face before releasing any list.
        var tooMany = fixture();
        var last = tooMany.getCubes().getLast().quads()[4];
        last.vertices()[3] = new GeoVertex(new Vector3f(), 1f, 0f);
        var input = new BakedGeoModel(List.of(tooMany), model.properties());
        assert PackedGeometry.pack(input) == input && tooMany.getCubes().size() == 16;
        var good = fixture();
        var original = good.getCubes().getFirst();
        var split = new BakedGeoModel(List.of(good, tooMany), model.properties());
        assert PackedGeometry.pack(split, name -> true) == split;
        assert good.getCubes().size() == 16 && good.getCubes().getFirst() == original;
        assert tooMany.getCubes().size() == 16;
        System.out.println("PASS rectangle windings, raw UVs, normals, mutable aliases and fallback");
    }

    private static void controls(GeometryTree tree, ResourceManager manager, ResourceLocation id, ZipFile zip)
            throws Exception {
        var factory = BakedModelFactory.DEFAULT_FACTORY;
        var model = factory.constructGeoModel(tree);
        layouts(model);
        assert call(factory, tree, model, manager("file/control", zip), id) == model;
        assert call(new BakedModelFactory.Builtin(), tree, model, manager, id) == model;
        System.setProperty("exilecraft.eagerMeshes", "true");
        assert call(factory, tree, model, manager, id) == model;
        System.clearProperty("exilecraft.eagerMeshes");
        System.setProperty("exilecraft.optimize.geometry", "false");
        assert call(factory, tree, model, manager, id) == model;
        System.setProperty("exilecraft.optimize.geometry", "true");
        System.setProperty("exilecraft.optimize.animationKeys", "false");
        var a = call(factory, tree, model, manager, id);
        assert a != model;
        System.clearProperty("exilecraft.optimize.animationKeys");
        System.clearProperty("exilecraft.optimize.geometry");
        var b = call(factory, tree, factory.constructGeoModel(tree), manager, id);
        assert !a.topLevelBones().isEmpty() && a.topLevelBones().size() == model.topLevelBones().size();
        assert stored(model.topLevelBones()) == 0;
        try (var pool = Executors.newFixedThreadPool(2)) {
            var one = pool.submit(() -> a.topLevelBones().getFirst());
            var two = pool.submit(() -> a.topLevelBones().getFirst());
            assert one.get() == two.get() && one.get() != b.topLevelBones().getFirst();
            assert one.get() == model.topLevelBones().getFirst();
        }
        var first = a.topLevelBones().removeFirst();
        assert a.topLevelBones().size() == b.topLevelBones().size() - 1;
        a.topLevelBones().add(0, first);
        assert a.topLevelBones().getFirst() == first;
        System.out.println("PASS overrides, custom factory, opt-out, first use, mutation and independent reload");
    }

    // Follow GeoRenderer's two visibility guards independently.
    private static int visible(List<GeoBone> bones) {
        int n = 0;
        for (var bone : bones) {
            if (!bone.isHidden()) n += bone.getCubes().size();
            if (!bone.isHidingChildren()) n += visible(bone.getChildBones());
        }
        return n;
    }

    private static void attachments(String mode, long start) throws Exception {
        var hide = Class.forName("com.atsuishio.superbwarfare.client.ItemModelHelper")
                .getMethod("hideAllAttachments", GeoBone.class, String.class);
        var processor = new AnimationProcessor<>(null);
        for (var model : MODELS.values()) {
            processor.setActiveModel(model);
            for (var bone : processor.getRegisteredBones()) hide.invoke(null, bone, bone.getName());
        }
        var stats = ManagementFactory.getPlatformMXBean(com.sun.management.ThreadMXBean.class);
        long indexed = used();
        long before = stats.getCurrentThreadAllocatedBytes();
        long cpu = stats.getCurrentThreadCpuTime();
        int drawn = 0, opened = 0, full = 0;
        for (var model : MODELS.values()) drawn += visible(model.topLevelBones());
        cpu = stats.getCurrentThreadCpuTime() - cpu;
        long allocated = stats.getCurrentThreadAllocatedBytes() - before;
        long partial = used();
        boolean current = mode.equals("attachment-current");
        for (var model : MODELS.values()) {
            var roots = model.topLevelBones();
            int resident = stored(roots);
            int shown = visible(roots);
            processor.setActiveModel(model);
            for (var bone : processor.getRegisteredBones()) bone.setHidden(false);
            int revealed = visible(roots);
            assert revealed == count(roots) && resident == (current ? shown : revealed);
            opened += resident;
            full += revealed;
        }
        System.out.printf("%s files=%d packed=%d visible=%d opened=%d full=%d indexed=%.2f visible=%.2f all=%.2f MiB%n",
                mode, MODELS.size(), packed, drawn, opened, full, (indexed - start) / 1048576.,
                (partial - start) / 1048576., (used() - start) / 1048576.);
        System.out.printf("Visible pass allocated %.2f MiB CPU %.2f ms%n", allocated / 1048576., cpu / 1e6);
        assert MODELS.size() == 85 && packed == 79 && full == 33954 && drawn == 22266;
        assert opened == (current ? drawn : full);
    }

    private static void load(ZipFile zip, String mode) throws Exception {
        var ns = InstalledAssets.namespace(zip);
        if (ns.isEmpty()) return;
        String root = "assets/" + ns + "/";
        var manager = manager("mod/" + ns, zip);
        var entries = zip.entries();
        while (entries.hasMoreElements()) {
            var name = entries.nextElement().getName();
            if (!name.startsWith(root + "geo/") || !name.endsWith(".json")) continue;
            var id = ResourceLocation.tryBuild(ns, name.substring(root.length()));
            if (id == null) continue;
            var tree = GeometryTree.fromModel(FileLoader.loadModelFile(id, manager));
            var factory = BakedModelFactory.getForNamespace(ns);
            var model = factory.constructGeoModel(tree);
            int n = count(model.topLevelBones());
            CUBES.merge(ns, n, Integer::sum);
            var result = mode.equals("baseline") ? model : call(factory, tree, model, manager, id);
            if (result.topLevelBones() instanceof PackedGeometry) {
                packed++;
                if (mode.equals("verify")) {
                    assert result.properties() == model.properties();
                    assert stored(model.topLevelBones()) == 0;
                    var reference = factory.constructGeoModel(tree);
                    vertices += MeshParity.same(reference.topLevelBones(), result.topLevelBones(), null);
                    assert count(result.topLevelBones()) == n;
                    compared += n;
                    if (!controls) {
                        skeletonControls(model);
                        sections(model);
                        controls(tree, manager, id, zip);
                        controls = true;
                    }
                }
            }
            MODELS.put(id, result);
        }
    }

    public static void main(String[] args) throws Exception {
        if (!CheckMeshCache.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        hook = Class.forName("com.cybersicilian.exile_core.mixin.compat.geckolib.CompactAnimationMixin")
                .getDeclaredMethod("exile$packMesh", BakedModelFactory.class, GeometryTree.class,
                        Operation.class, ResourceManager.class, ResourceLocation.class);
        hook.setAccessible(true);
        String mode = args[1];
        var files = new ArrayList<Path>();
        try (var paths = Files.list(Path.of(args[0], "mods"))) {
            paths.filter(p -> p.toString().endsWith(".jar")).sorted().forEach(files::add);
        }
        boolean attachments = mode.startsWith("attachment-");
        if (attachments) files.removeIf(file -> !file.getFileName().toString().startsWith("superbwarfare-"));
        long start = used();
        for (var file : files) {
            try (var zip = new ZipFile(file.toFile())) {
                load(zip, mode);
            }
        }
        if (attachments) {
            attachments(mode, start);
            return;
        }
        assert MODELS.size() == 812 && CUBES.values().stream().mapToInt(Integer::intValue).sum() == 79072;
        assert packed == (mode.equals("baseline") ? 0 : 374);
        long cold = used();
        System.out.printf("%s files=%d packed=%d retained=%.2f MiB%n", mode, MODELS.size(), packed, (cold - start) / 1048576.);
        if (mode.equals("verify")) {
            System.out.printf("Compared %d cubes, %d vertices%n", compared, vertices);
            assert controls && compared == 73556 && vertices == 1414472;
            return;
        }
        if (mode.equals("counts")) {
            for (var model : MODELS.values()) assert model.topLevelBones().size() >= 0;
            System.out.printf("after counting %.2f MiB%n", (used() - start) / 1048576.);
            return;
        }
        if (mode.equals("owners")) {
            // Hold all models. Expand only one namespace between successive collections.
            for (String ns : List.of("superbwarfare", "celestech", "exile_frontier", "ntgl", "cgs", "oritech")) {
                long startOwner = used();
                MODELS.forEach((id, model) -> {
                    if (id.getNamespace().equals(ns)) count(model.topLevelBones());
                });
                long growth = used() - startOwner;
                System.out.printf("%s %d cubes, expanded by %.2f MiB%n", ns, CUBES.get(ns), growth / 1048576.);
            }
            return;
        }
        boolean lookup = mode.startsWith("lookup-");
        if (lookup) indexSkeletons(mode.equals("lookup-current"), start);
        var ids = new ArrayList<>(MODELS.keySet());
        Collections.shuffle(ids, new Random(3709));
        var times = new ArrayList<Long>();
        var stats = ManagementFactory.getPlatformMXBean(com.sun.management.ThreadMXBean.class);
        long partial = 0, allocated = 0;
        int opened = 0;
        var cpu = new ArrayList<Long>();
        for (int i = 0; i < ids.size(); i++) {
            var model = MODELS.get(ids.get(i));
            long startCpu = stats.getCurrentThreadCpuTime();
            long before = stats.getCurrentThreadAllocatedBytes();
            long t = System.nanoTime();
            opened += count(model.topLevelBones());
            long elapsed = System.nanoTime() - t;
            if (model.topLevelBones() instanceof PackedGeometry) {
                allocated += stats.getCurrentThreadAllocatedBytes() - before;
                cpu.add(stats.getCurrentThreadCpuTime() - startCpu);
                times.add(elapsed);
            }
            if (i + 1 == ids.size() / 4) partial = used();
        }
        assert opened == 79072;
        long full = used();
        System.out.printf("25%%=%.2f MiB all=%.2f MiB%n", (partial - start) / 1048576., (full - start) / 1048576.);
        int tracked = 0;
        for (int pass = 0; pass < 2; pass++) {
            tracked = 0;
            for (var model : MODELS.values()) tracked += CheckBoneMatrices.track(model.topLevelBones());
            assert tracked == 19102;
        }
        System.out.printf("tracked twice=%d retained=%.2f MiB%n", tracked, (used() - start) / 1048576.);
        if (!times.isEmpty()) {
            if (!mode.equals("lookup-previous")) assert cold < partial && partial < full;
            Collections.sort(cpu);
            System.out.printf("first use CPU p95=%.3f ms allocated=%.2f MiB%n",
                    cpu.get(cpu.size() * 95 / 100) / 1e6, allocated / 1048576.);
            Collections.sort(times);
            System.out.printf("first use p95=%.3f max=%.3f ms%n", times.get(times.size() * 95 / 100) / 1e6, times.getLast() / 1e6);
        }
    }
}
