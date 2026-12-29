import com.cybersicilian.exile_core.budget.TemplateInput;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import java.io.*;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.nbt.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

/** Offline comparison of the installed Lithium reader with and without structure-specific sizing. */
public final class CheckTemplateInput {
    private static void weave(String arm) throws Exception {
        if (arm.equals("lithium")) System.setProperty("exilecraft.optimize.templatePositions", "false");
        var lithium = arm.equals("mismatch") ? "0.15.5" : "0.15.4+mc1.21.1";
        LoadingModList.installed = Map.of(
                "neoforge", new ModFileInfo(List.of(CheckOptimizationOptions.mod("neoforge", "21.1.267"))),
                "lithium", new ModFileInfo(List.of(CheckOptimizationOptions.mod("lithium", lithium))));
        Files.writeString(Path.of("lithium-reader.json"), """
                {"required":true,"package":"net.caffeinemc.mods.lithium.mixin","minVersion":"0.8",
                "compatibilityLevel":"JAVA_21","mixins":["alloc.nbt.CompoundTagMixin","alloc.nbt.CompoundTagMixin$Type"]}
                """);
        var transform = OfflineMixin.start("lithium-reader.json", "template-input.json");
        for (String name : List.of("net.minecraft.nbt.CompoundTag", "net.minecraft.nbt.CompoundTag$1", "net.minecraft.nbt.ListTag$1",
                "net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager")) {
            String resource = name.replace('.', '/') + ".class";
            try (var in = ClassLoader.getSystemResourceAsStream(resource)) {
                byte[] woven = transform.transformClassBytes(name, name, in.readAllBytes());
                var node = new ClassNode();
                new ClassReader(woven).accept(node, 0);
                boolean reader = name.endsWith("$1");
                int hits = 0;
                for (var m : node.methods) for (var i : m.instructions)
                    if (i instanceof MethodInsnNode call && call.owner.endsWith("/TemplateInput")) hits++;
                boolean compound = name.endsWith(".CompoundTag");
                boolean active = reader ? arm.equals("shared") : !compound && !arm.equals("lithium");
                assert hits == (active ? 1 : 0) : name + " " + arm + " " + hits;
                if (reader || compound) {
                    if (!name.endsWith(".ListTag$1"))
                        assert node.methods.stream().anyMatch(m -> m.name.endsWith("$useFasterCollection"));
                    var output = Path.of(arm, resource);
                    Files.createDirectories(output.getParent());
                    Files.write(output, woven);
                }
            }
        }
        System.out.println("Verified template reader hooks: " + arm);
    }

    private static final com.sun.management.ThreadMXBean cpu =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

    private static long heap() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    private static void controls() throws Exception {
        var input = new TemplateInput();
        var plain = NbtAccounter.unlimitedHeap();
        for (int i = 0; i < 512; i++) {
            input.pushDepth();
            plain.pushDepth();
            for (var key : List.of("blocks", "pos", "state", "nbt", "名", "x\0y")) {
                assert key.equals(input.readUTF(new String(key)));
                plain.readUTF(key);
                assert input.getUsage() == plain.getUsage();
            }
        }
        for (var counter : List.of(input, plain)) {
            try { counter.pushDepth(); throw new AssertionError("depth limit"); }
            catch (NbtAccounterException expected) {}
        }
        var table = it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap.class.getDeclaredField("n");
        table.setAccessible(true);
        var reader = new TemplateInput();
        reader.pushDepth();
        for (var key : List.of("palette", "blocks", "entities")) {
            reader.readUTF(key);
            reader.pushDepth();
            reader.pushDepth();
            var map = TemplateInput.map(null, reader);
            if (key.equals("blocks")) {
                assert !table.getDeclaringClass().isInstance(map);
                rowChecks(reader);
                coordinateChecks(reader);
            } else assert table.getInt(map) == 32;
            for (int i = 0; i < 64; i++) map.put("key"+i, IntTag.valueOf(i));
            for (int i = 0; i < 64; i++) assert map.remove("key"+i).equals(IntTag.valueOf(i));
            reader.pushDepth();
            assert table.getInt(TemplateInput.map(null, reader)) == 32;
            reader.popDepth();
            reader.popDepth();
            reader.popDepth();
        }
        assert table.getInt(TemplateInput.map(null, NbtAccounter.unlimitedHeap())) == 32;
    }

    private static void coordinateChecks(TemplateInput input) throws IOException {
        byte[] bytes = java.nio.ByteBuffer.allocate(12).putInt(Integer.MIN_VALUE).putInt(0).putInt(Integer.MAX_VALUE).array();
        for (var key : List.of("pos", "nbt", "state", "custom")) {
            var data = new DataInputStream(new ByteArrayInputStream(bytes));
            input.readUTF(key);
            input.pushDepth();
            assert TemplateInput.list(3, IntTag.TYPE, data, NbtAccounter.unlimitedHeap()) instanceof ArrayList;
            assert TemplateInput.list(2, IntTag.TYPE, data, input) instanceof ArrayList;
            assert TemplateInput.list(4, IntTag.TYPE, data, input) instanceof ArrayList;
            assert TemplateInput.list(3, LongTag.TYPE, data, input) instanceof ArrayList;
            input.pushDepth();
            assert TemplateInput.list(3, IntTag.TYPE, data, input) instanceof ArrayList;
            input.popDepth();
            assert data.available() == bytes.length;
            var coords = TemplateInput.list(3, IntTag.TYPE, data, input);
            if (!key.equals("pos")) {
                assert coords instanceof ArrayList && coords.isEmpty() && data.available() == bytes.length;
                input.popDepth();
                continue;
            }
            assert data.available() == 0;
            for (int n = 0; n < bytes.length; n++) {
                var shortInput = new DataInputStream(new ByteArrayInputStream(bytes, 0, n));
                long before = input.getUsage();
                try {
                    TemplateInput.list(3, IntTag.TYPE, shortInput, input);
                    throw new AssertionError("short triple");
                } catch (EOFException expected) {
                    var plain = NbtAccounter.unlimitedHeap();
                    var stock = new DataInputStream(new ByteArrayInputStream(bytes, 0, n));
                    try {
                        for (int i = 0; i < 3; i++) IntTag.TYPE.load(stock, plain);
                        throw new AssertionError("short vanilla triple");
                    } catch (EOFException same) {
                        assert input.getUsage() - before == plain.getUsage();
                    }
                }
            }
            input.popDepth();
            var ref = List.of(IntTag.valueOf(Integer.MIN_VALUE), IntTag.valueOf(0), IntTag.valueOf(Integer.MAX_VALUE));
            assert coords.equals(ref) && ref.equals(coords);
            var view = coords.subList(1, 3);
            var iterator = coords.listIterator();
            assert iterator.next().equals(ref.getFirst());
            var replacement = IntTag.valueOf(19);
            coords.set(1, replacement);
            assert view.getFirst() == replacement && iterator.next() == replacement;
            iterator.remove();
            iterator.add(IntTag.valueOf(37));
            coords.addFirst(replacement);
            assert coords.size() == 4 && coords.remove(2).equals(IntTag.valueOf(37));
            coords.clear();
            assert coords.isEmpty();
        }
    }

    private static void rowChecks(TemplateInput reader) {
        var keys = List.of("state", "pos", "nbt");
        for (int mask = 0; mask < 8; mask++) for (int i = 0; i < 6; i++) {
            var row = TemplateInput.map(null, reader);
            Map<String, Tag> expected = new it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap<>(4);
            var rowKeys = row.keySet();
            var entries = row.entrySet();
            var values = row.values();
            for (int j = 0; j < 3; j++) {
                int k = (i + (i < 3 ? j : 2*j)) % 3;
                if ((mask & 1 << k) == 0) continue;
                var v = IntTag.valueOf(k);
                assert row.put(new String(keys.get(k)), v) == null;
                expected.put(keys.get(k), v);
            }
            assert row.equals(expected) && expected.equals(row) && row.hashCode() == expected.hashCode();
            assert new ArrayList<>(rowKeys).equals(new ArrayList<>(expected.keySet()));
            assert new ArrayList<>(entries).equals(new ArrayList<>(expected.entrySet()));
            assert new ArrayList<>(values).equals(new ArrayList<>(expected.values()));
            var it = entries.iterator();
            if (it.hasNext()) {
                var entry = it.next();
                String first = entry.getKey();
                Tag old = entry.getValue(), replacement = IntTag.valueOf(17);
                assert entry.setValue(replacement) == old && row.get(first) == replacement;
                it.remove();
                assert !row.containsKey(first);
                try { it.remove(); throw new AssertionError(); } catch (IllegalStateException ok) {}
                assert row.put(first, old) == null;
            }
            assert row.equals(expected);
            row.put("custom", StringTag.valueOf("extra"));
            expected.put("custom", StringTag.valueOf("extra"));
            assert new ArrayList<>(rowKeys).equals(new ArrayList<>(expected.keySet()));
            assert entries.equals(expected.entrySet());
            expected.remove("custom");
            assert rowKeys.remove("custom") && row.equals(expected);
            values.clear();
            assert row.isEmpty() && entries.isEmpty();
        }
        var row = TemplateInput.map(null, reader);
        var view = row.keySet();
        row.put("state", IntTag.valueOf(1));
        assert row.put("state", IntTag.valueOf(2)).equals(IntTag.valueOf(1));
        row.put("pos", new ListTag());
        assert view.remove("pos") && !row.containsKey("pos");
        assert row.remove("absent") == null;
        row.replaceAll((k,v) -> IntTag.valueOf(9));
        assert row.get("state").equals(IntTag.valueOf(9));
        row.clear();
        assert view.isEmpty();
        row.put("nbt", null);
        row.put(null, IntTag.valueOf(3));
        assert row.containsKey("nbt") && row.containsKey(null) && view.size() == 2;
    }

    private static boolean largeTemplate(String path) {
        return path.equals("data/incendium/structure/sanctum/top.nbt")
                || path.equals("data/betteroceanmonuments/structure/start.nbt")
                || path.matches("data/legendary_monsters/structure/space_station_(main|part[1-9])\\.nbt");
    }

    private static void replay(Path jar, boolean share, boolean large) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        int count = 0;
        long rows = 0;
        try (var zip = new ZipFile(jar.toFile());
                var out = new DataOutputStream(new BufferedOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest)))) {
            var files = zip.stream().filter(e -> e.getName().contains("/structure/") && e.getName().endsWith(".nbt"))
                    .filter(e -> !large || largeTemplate(e.getName()))
                    .sorted(Comparator.comparingLong(java.util.zip.ZipEntry::getSize).reversed()).toList();
            if (large) assert files.size() == (jar.getFileName().toString().startsWith("legendary") ? 10 : 1);
            else assert files.size() >= 16;
            // Warm classes with small inputs and measure the largest after dropping previous trees.
            for (int i = large ? files.size() - 1 : 15; i >= 0; i--) {
                var e = files.get(large || i < 4 ? i : (files.size()-1) * i / 15);
                byte[] data;
                try (var in = zip.getInputStream(e)) { data = in.readAllBytes(); }
                NbtAccounter reader = share ? new TemplateInput() : NbtAccounter.unlimitedHeap();
                long before = (large || i == 0) ? heap() : 0;
                long alloc = cpu.getCurrentThreadAllocatedBytes();
                long start = cpu.getCurrentThreadCpuTime();
                var tag = NbtIo.readCompressed(new ByteArrayInputStream(data), reader);
                long elapsed = cpu.getCurrentThreadCpuTime() - start;
                alloc = cpu.getCurrentThreadAllocatedBytes() - alloc;
                long retained = (large || i == 0) ? heap() - before : 0;
                assert reader.getDepth() == 0;
                var blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
                rows += blocks.size();
                count++;
                out.writeLong(reader.getUsage());
                NbtIo.write(tag, out);
                if (large || i == 0) {
                    assert blocks.size() > 1000;
                    System.out.printf("compact=%s share=%s file=%s blocks=%d retained=%d allocated=%d cpuNs=%d%n",
                            Boolean.getBoolean("exilecraft.compact"), share, e.getName(), blocks.size(), retained, alloc, elapsed);
                    var a = blocks.getCompound(0);
                    var copy = a.copy();
                    assert a.equals(copy) && copy.equals(a) && a.hashCode() == copy.hashCode();
                    assert copy.sizeInBytes() == a.sizeInBytes();
                    var coords = a.getList("pos", Tag.TAG_INT);
                    var cloned = copy.getList("pos", Tag.TAG_INT);
                    assert coords.size() == 3 && cloned.size() == 3 && coords != cloned;
                    cloned.remove(0);
                    assert coords.size() == 3 && !copy.equals(a);
                    var b = blocks.getCompound(1);
                    if (share) for (var key : a.getAllKeys()) if (key.equals("pos") || key.equals("state"))
                        assert b.getAllKeys().stream().anyMatch(k -> k == key);
                    a.putString("extra", "scope");
                    assert !b.contains("extra");
                    var backing = ListTag.class.getDeclaredField("list");
                    backing.setAccessible(true);
                    assert (backing.get(coords) instanceof ArrayList) != share;
                    var old = coords.get(1);
                    assert !coords.setTag(1, LongTag.valueOf(1));
                    assert coords.remove(1) == old;
                    coords.add(1, old);
                    coords.add(IntTag.valueOf(-1));
                    assert coords.size() == 4 && coords.get(1) == old;
                    coords.clear();
                    coords.add(StringTag.valueOf("reset"));
                    assert coords.getString(0).equals("reset") && cloned.size() == 2;
                }
                tag = null;
                blocks = null;
            }
        }
        System.out.printf("parity %s templates=%d blocks=%d %s%n", jar.getFileName(), count, rows,
                HexFormat.of().formatHex(digest.digest()));
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("weave")) { weave(args[1]); return; }
        controls();
        boolean large = args[2].equals("--large-input");
        try (var list = Files.list(Path.of(args[1]))) {
            var mods = list.filter(p -> p.getFileName().toString().matches(
                    large ? "(Incendium_|YungsBetterOceanMonuments|legendary_monsters).*\\.jar" :
                    "(AdditionalStructures|Explorify|MoogsVoyager|dungeons-and-taverns-v).*\\.jar")).sorted().toList();
            assert mods.size() == (large ? 3 : 4);
            for (var jar : mods) replay(jar, args[0].equals("shared"), large);
        }
    }
}
