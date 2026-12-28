import com.cybersicilian.exile_core.client.optional.PunchyExportSnapshot;
import com.cybersicilian.exile_core.client.perf.PackedMap;
import com.google.gson.Gson;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import net.minecraft.resources.ResourceLocation;
import punchy.client.render.ToolTuning;
import punchy.client.renderer.layer.ArmToolTuning;
import punchy.client.renderer.layer.PlayerArmModelLayer.ToolKind;
import punchy.config.PunchyTuningConfig;
import punchy.config.PunchyTuningConfig.Data;
import punchy.config.PunchyTuningConfig.SpecificEntry;

/** Real 3.2c capture and delta code, synthetic registry. Run in a separate JVM with assertions. */
public final class CheckPunchySnapshots {
    private static final Gson JSON = new Gson();
    private static final String SWITCH = "exilecraft.optimize.punchySnapshots";
    private static final Method CAPTURE = method(PunchyTuningConfig.class, "captureSpecificCurrent");
    private static final Method DELTA = method(PunchyTuningConfig.class, "computeDelta", Data.class, Data.class);
    private static Data initial, baseline, exported;
    private static java.util.List<String> names;

    private static String id(int i) {
        return names == null ? "bench:item_" + i : names.get(i);
    }

    private static Method method(Class<?> owner, String name, Class<?>... types) {
        try {
            var method = owner.getDeclaredMethod(name, types);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Data capture() throws Exception {
        var data = new Data();
        data.itemSpecific = (Map<String, SpecificEntry>) CAPTURE.invoke(null);
        return data;
    }

    private static void populate(int count) {
        ArmToolTuning.clearSpecifics();
        ToolTuning.clearSpecifics();
        for (int i = 0; i < count; ++i) {
            var id = ResourceLocation.parse(id(i));
            var pose = new ArmToolTuning.Profile(1, i % 29, .06f, -0f, 90, -45, .01f);
            ArmToolTuning.applySpecific(id, ToolKind.BLOCK, pose, null);
            if (i % 256 == 0) {
                var tool = new ToolTuning.Profile(.98f, 2, -3, 4, 50, 6, -7);
                tool.keepTriggerArmTuning = true;
                ToolTuning.applySpecific(id, punchy.client.renderer.layer.VanillaFirstPersonItemLayer.ToolKind.BLOCK,
                        null, tool, tool.mirror());
            }
        }
    }

    private static void weave() throws Exception {
        var transformer = OfflineMixin.start("punchy.json");
        String name = PunchyTuningConfig.class.getName();
        var file = name.replace('.', '/') + ".class";
        try (var in = CheckPunchySnapshots.class.getClassLoader().getResourceAsStream(file)) {
            byte[] bytes = transformer.transformClassBytes(name, name, in.readAllBytes());
            var node = new ClassNode();
            new ClassReader(bytes).accept(node, 0);
            var sites = new HashSet<String>();
            int reads = 0, ids = 0;
            for (var m : node.methods) for (var insn : m.instructions) {
                if (!(insn instanceof MethodInsnNode call)) continue;
                if (call.name.endsWith("exile$registeredId")) {
                    assert m.name.equals("applyData");
                    assert call.getPrevious() instanceof MethodInsnNode parse
                            && Set.of("tryParse", "resolveSpecificItemId").contains(parse.name);
                    ids++;
                }
                if (call.name.contains("exile$packCapture")) assert sites.add(m.name);
                if (call.name.contains("exile$compareCapture")) {
                    assert m.name.equals("computeDelta");
                    reads++;
                }
            }
            assert sites.equals(Set.of("loadAndApplyBase", "reloadActiveProfileFast", "applyLoadedDefaultsOnly",
                    "applyProfileFromFileLight", "rememberBaseline")) : sites;
            assert ids == 2 : ids;
            assert reads == 5 : reads;
            // The next isolated JVM runs the transformed computeDelta, including the private map reads.
            var path = java.nio.file.Path.of("woven", file);
            java.nio.file.Files.createDirectories(path.getParent());
            java.nio.file.Files.write(path, bytes);
            System.out.println("PASS transformed 2 ID reads, 5 captures and 5 delta reads");
        }
    }

    private static void check() throws Exception {
        var mixin = Class.forName("com.cybersicilian.exile_core.mixin.compat.punchy.CompactTuningMixin");
        var pack = method(mixin, "exile$packCapture", Data.class);
        var export = method(mixin, "exile$smallExport", Data.class, Operation.class);
        Operation<Data> unexpected = a -> { throw new AssertionError("unexpected fallback"); };
        populate(1023);
        var small = capture();
        var original = small.itemSpecific;
        assert pack.invoke(null, small) == small && small.itemSpecific == original;
        populate(1024);
        var first = capture();
        var ref = capture();
        var changed = capture();
        assert first.itemSpecific.size() == 1024;
        var key = "bench:item_0";
        changed.itemSpecific.get(key).transforms.right.rotY = 21;
        changed.itemSpecific.remove("bench:item_2");
        var expected = JSON.toJson(DELTA.invoke(null, ref, changed));
        String before = JSON.toJson(first);
        var raw = first.itemSpecific;
        assert pack.invoke(null, first) == first;
        assert (first.itemSpecific != raw) == Boolean.parseBoolean(System.getProperty(SWITCH, "true"));
        var copy = (Data) export.invoke(null, first, unexpected);
        assert copy.itemSpecific instanceof PackedMap<?> && copy.itemSpecific != first.itemSpecific;
        var delta = (Data) DELTA.invoke(null, first, changed);
        assert expected.equals(JSON.toJson(delta));
        assert delta.itemSpecific.get(key).transforms.right.rotY == 21;
        delta.itemSpecific.get(key).transforms.right.rotY = -88;
        assert changed.itemSpecific.get(key).transforms.right.rotY == 21;
        if (first.itemSpecific != raw) {
            assert raw.get("bench:item_1") == raw.get("bench:item_30");
            assert raw.get("bench:item_1") != raw.get("bench:item_2");
        }
        assert before.equals(JSON.toJson(first));
        assert expected.equals(JSON.toJson(DELTA.invoke(null, first, changed)));
        assert first.itemSpecific.get("bench:item_1") != first.itemSpecific.get("bench:item_30");
        first.itemSpecific.get("bench:item_1").armTransforms.right.scale = -42;
        assert first.itemSpecific.get("bench:item_30").armTransforms.right.scale != -42;
        first.itemSpecific.get(key).armTransforms.left.scale = -1;
        first.itemSpecific.remove("bench:item_2");
        assert before.equals(JSON.toJson(copy));
        assert before.equals(JSON.toJson(capture()));
        assert JSON.toJson(first).equals(JSON.toJson(PunchyExportSnapshot.copy(first)));
        var custom = capture();
        var special = custom.itemSpecific.get("bench:item_1");
        special.model = "test:custom";
        var nan = custom.itemSpecific.get("bench:item_2");
        nan.armTransforms.left.rotX = Float.NaN;
        var zero = custom.itemSpecific.get("bench:item_3");
        zero.armTransforms.right.offZ = 0f;
        custom.itemSpecific.get("bench:item_32").armTransforms.right.offZ = -0f;
        for (int i : new int[] {4, 33}) {
            var flags = custom.itemSpecific.get("bench:item_" + i);
            flags.keepArmTuningL = true;
            flags.keepArmTuningR = false;
            flags.armTransforms.right.keepTriggerArmTuning = true;
        }
        var specialFlags = custom.itemSpecific.get("bench:item_4");
        var rawCustom = custom.itemSpecific;
        pack.invoke(null, custom);
        if (custom.itemSpecific != rawCustom) {
            assert rawCustom.get("bench:item_4") == rawCustom.get("bench:item_33");
            assert rawCustom.get("bench:item_3") != rawCustom.get("bench:item_32");
        }
        assert custom.itemSpecific.get("bench:item_1") == special;
        assert custom.itemSpecific.get("bench:item_2") == nan;
        assert JSON.toJson(specialFlags).equals(JSON.toJson(custom.itemSpecific.get("bench:item_33")));
        var distinct = capture();
        var distinctItems = distinct.itemSpecific;
        distinctItems.forEach((k, e) -> e.armTransforms.right.scale = Integer.parseInt(k.substring(11)));
        pack.invoke(null, distinct);
        assert distinct.itemSpecific == distinctItems;
    }

    private static final String INDEX = "exilecraft.optimize.poseKeys";

    private static byte[] payload(Map<String, SpecificEntry> packed) throws Exception {
        var field = PackedMap.class.getDeclaredField("saved");
        field.setAccessible(true);
        return (byte[]) field.get(packed);
    }

    private static final class Extended extends SpecificEntry {
        final String extra = "preserve this field";
    }

    private static void checkExport() throws Exception {
        populate(2048);
        var sample = capture();
        for (int i : new int[]{1, 30}) {
            var pose = sample.itemSpecific.get("bench:item_" + i);
            pose.armTransforms.right.physics = "arm <>&'\n\u2028\u2603";
            pose.armTransforms.left.rotZ = -0f;
        }
        sample.itemSpecific.get("bench:item_12").model = "test:variant";
        sample.itemSpecific.put("test:null", null);
        sample.itemSpecific.put("test:custom", new Extended());
        var huge = "x".repeat(525000);
        for (int i : new int[]{2, 31}) sample.itemSpecific.get("bench:item_" + i).armTransforms.right.physics = huge;
        var original = PunchyExportSnapshot.copy(sample);
        PunchyExportSnapshot.packCapture(sample);
        var copy = PunchyExportSnapshot.copy(sample);
        assert java.util.Arrays.equals(payload(original.itemSpecific), payload(copy.itemSpecific));
        if (Boolean.getBoolean(INDEX) && Boolean.parseBoolean(System.getProperty(SWITCH, "true"))) {
            var codec = PackedMap.class.getDeclaredField("codec");
            codec.setAccessible(true);
            var adapter = ((Gson)codec.get(copy.itemSpecific)).getAdapter(SpecificEntry.class);
            assert adapter.getClass().getSimpleName().equals("ExportRows");
            var encoded = adapter.getClass().getDeclaredField("encoded");
            encoded.setAccessible(true);
            assert encoded.get(adapter) == null;
        }
        sample.itemSpecific.clear();
        assert JSON.toJson(original).equals(JSON.toJson(copy));
        var left = copy.itemSpecific.get("bench:item_1");
        var other = copy.itemSpecific.get("bench:item_30");
        assert left != other && left.armTransforms.right != other.armTransforms.right;
        left.armTransforms.right.rotZ = 100;
        assert other.armTransforms.right.rotZ != 100;
        System.out.println("PASS identical compressed export, detached rows and released scratch");
    }

    private static void checkNames() throws Exception {
        populate(2048);
        var first = capture();
        var other = capture();
        var changed = capture();
        other.itemSpecific.get("bench:item_0").transforms.right.rotY = 27;
        var removed = changed.itemSpecific.remove("bench:item_6");
        changed.itemSpecific.put("bench:item_changed", removed);
        var ordered = new java.util.ArrayList<>(first.itemSpecific.keySet());
        var raw = first.itemSpecific;
        PunchyExportSnapshot.packCapture(first);
        PunchyExportSnapshot.packCapture(other);
        PunchyExportSnapshot.packCapture(changed);
        var packed = PunchyExportSnapshot.forComparison(first.itemSpecific);
        var second = PunchyExportSnapshot.forComparison(other.itemSpecific);
        var third = PunchyExportSnapshot.forComparison(changed.itemSpecific);
        assert new java.util.ArrayList<>(packed.keySet()).equals(ordered);
        assert packed.get(null) == null && packed.get(0) == null && packed.get("absent") == null;
        for (String key : ordered) assert packed.get(new String(key)) == raw.get(key);
        assert second.get("bench:item_0").transforms.right.rotY == 27;
        assert packed.get("bench:item_0").transforms.right.rotY != 27;
        assert third.containsKey("bench:item_changed") && !third.containsKey("bench:item_6");
        if (Boolean.getBoolean(INDEX) && Boolean.parseBoolean(System.getProperty(SWITCH, "true"))) {
            assert packed != raw;
            var index = packed.getClass().getDeclaredField("keys");
            index.setAccessible(true);
            assert index.get(packed) == index.get(second);
            assert index.get(packed) != index.get(third);
            try {
                packed.entrySet().iterator().next().setValue(null);
                throw new AssertionError("mutable comparison view");
            } catch (UnsupportedOperationException expected) {}
        } else assert packed == raw;
        assert new java.util.ArrayList<>(first.itemSpecific.keySet()).equals(ordered);
        first.itemSpecific.remove("bench:item_0");
        assert second.containsKey("bench:item_0");
        assert other.itemSpecific.size() == ordered.size();
        // Straddle several text pages with unequal lengths. Verify every position,
        // including both sides of each boundary, before and after editor access.
        var longNames = capture();
        var inputs = new java.util.HashMap<String, SpecificEntry>();
        int row = 0;
        for (var entry : longNames.itemSpecific.entrySet())
            inputs.put("long:" + "w".repeat(400 + row++ % 31) + "/" + entry.getKey(), entry.getValue());
        longNames.itemSpecific = inputs;
        PunchyExportSnapshot.packCapture(longNames);
        var indexView = PunchyExportSnapshot.forComparison(longNames.itemSpecific);
        if (Boolean.getBoolean(INDEX) && Boolean.parseBoolean(System.getProperty(SWITCH, "true")))
            assert indexView != inputs;
        var longOrder = new java.util.ArrayList<>(inputs.keySet());
        assert new java.util.ArrayList<>(indexView.keySet()).equals(longOrder);
        for (var key : longOrder) assert indexView.get(key) == inputs.get(key);
        assert new java.util.ArrayList<>(longNames.itemSpecific.keySet()).equals(longOrder);
        for (String exceptional : new String[] {null, "test:é", "x".repeat(1025), "collision"}) {
            var custom = capture();
            var original = custom.itemSpecific;
            if ("collision".equals(exceptional)) {
                for (int i = 0; i < 16; i++) {
                    String key = "";
                    for (int j = 0; j < 4; j++) key += (i & (1 << j)) == 0 ? "Aa" : "BB";
                    original.put(key, new SpecificEntry());
                }
            } else original.put(exceptional, new SpecificEntry());
            PunchyExportSnapshot.packCapture(custom);
            assert PunchyExportSnapshot.forComparison(custom.itemSpecific) == original;
        }
        System.out.println("PASS key order, lookups, independent editing, mismatches and fallbacks");
    }

    private static void exercise(int count) throws Exception {
        for (int i = 0; i < count; i++) {
            var id = ResourceLocation.parse(id(i));
            assert ArmToolTuning.resolveSpecificKind(id) == ToolKind.BLOCK;
            assert ArmToolTuning.getSpecificProfile(id, ToolKind.BLOCK, false) != null;
        }
        Data modified = capture();
        var item = id(0);
        modified.itemSpecific.get(item).transforms.right.rotY = 21;
        for (var from : new Data[] {initial, baseline}) {
            var delta = (Data) DELTA.invoke(null, from, modified);
            assert delta.itemSpecific.get(item).transforms.right.rotY == 21;
        }
    }

    private static int entries() {
        var set = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<SpecificEntry, Boolean>());
        set.addAll(PunchyExportSnapshot.forComparison(initial.itemSpecific).values());
        set.addAll(PunchyExportSnapshot.forComparison(baseline.itemSpecific).values());
        return set.size();
    }

    private static long used() {
        System.gc();
        var runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }

    public static void main(String[] args) throws Exception {
        if (!CheckPunchySnapshots.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        if (args.length == 1 && args[0].equals("weave")) {
            weave();
            return;
        }
        check();
        checkNames();
        checkExport();
        System.out.printf("PASS compact=%s snapshots=%s poseKeys=%s%n", Boolean.getBoolean("exilecraft.compact"),
                System.getProperty(SWITCH, "true"), Boolean.getBoolean(INDEX));
        if (args.length == 0) return;
        if (args.length > 1) names = java.nio.file.Files.readAllLines(java.nio.file.Path.of(args[1]));
        int count = names == null ? Integer.parseInt(args[0]) : names.size();
        populate(count);
        var digest = java.security.MessageDigest.getInstance("SHA-256");
        digest.digest(new byte[1]);
        long base = used();
        long start = System.nanoTime();
        initial = PunchyExportSnapshot.packCapture(capture());
        baseline = PunchyExportSnapshot.packCapture(capture());
        exported = PunchyExportSnapshot.copy(initial);
        long elapsed = System.nanoTime() - start;
        long cold = used();
        System.out.println("export digest=" + java.util.HexFormat.of().formatHex(digest.digest(payload(exported.itemSpecific))));
        var view = PunchyExportSnapshot.forComparison(initial.itemSpecific);
        System.out.println("comparison table=" + view.getClass().getSimpleName());
        view = null;
        int distinct = entries();
        exercise(count);
        long active = used();
        assert entries() == distinct;
        if (count >= 1024 && Boolean.parseBoolean(System.getProperty(SWITCH, "true"))) {
            assert distinct < count : distinct;
        } else {
            assert distinct == count * 2 : distinct;
        }
        start = System.nanoTime();
        assert initial.itemSpecific.get(id(1)) != null && baseline.itemSpecific.get(id(1)) != null;
        assert initial.itemSpecific.size() == count && baseline.itemSpecific.size() == count;
        long open = System.nanoTime() - start;
        long opened = used();
        assert entries() == count * 2;
        System.out.printf("entries/map=%d distinct=%d cold=%.2f MiB active=%.2f MiB opened=%.2f MiB capture=%.1f ms open=%.1f ms%n",
                count, distinct, (cold - base) / 1048576., (active - base) / 1048576.,
                (opened - base) / 1048576., elapsed / 1e6, open / 1e6);
    }
}
