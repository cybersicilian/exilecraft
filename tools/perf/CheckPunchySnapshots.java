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
            var id = ResourceLocation.parse("bench:item_" + i);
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

    private static void exercise(int count) throws Exception {
        for (int i = 0; i < count; i++) {
            var id = ResourceLocation.parse("bench:item_" + i);
            assert ArmToolTuning.resolveSpecificKind(id) == ToolKind.BLOCK;
            assert ArmToolTuning.getSpecificProfile(id, ToolKind.BLOCK, false) != null;
        }
        Data modified = capture();
        var item = "bench:item_0";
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
        System.out.printf("PASS compact=%s snapshots=%s%n", Boolean.getBoolean("exilecraft.compact"),
                System.getProperty(SWITCH, "true"));
        if (args.length == 0) return;
        int count = Integer.parseInt(args[0]);
        populate(count);
        long base = used();
        long start = System.nanoTime();
        initial = PunchyExportSnapshot.packCapture(capture());
        baseline = PunchyExportSnapshot.packCapture(capture());
        exported = PunchyExportSnapshot.copy(initial);
        long elapsed = System.nanoTime() - start;
        long cold = used();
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
        assert initial.itemSpecific.get("bench:item_1") != null && baseline.itemSpecific.get("bench:item_1") != null;
        assert initial.itemSpecific.size() == count && baseline.itemSpecific.size() == count;
        long open = System.nanoTime() - start;
        long opened = used();
        assert entries() == count * 2;
        System.out.printf("entries/map=%d distinct=%d cold=%.2f MiB active=%.2f MiB opened=%.2f MiB capture=%.1f ms open=%.1f ms%n",
                count, distinct, (cold - base) / 1048576., (active - base) / 1048576.,
                (opened - base) / 1048576., elapsed / 1e6, open / 1e6);
    }
}
