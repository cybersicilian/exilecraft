import com.maxenonyme.createsubmarine.submarine.config.HullStrengthConfig;
import com.maxenonyme.createsubmarine.submarine.config.HullStrengthConfig.HullProperty;
import com.maxenonyme.createsubmarine.submarine.network.HullConfigSyncPayload;
import com.sun.management.ThreadMXBean;
import io.netty.buffer.Unpooled;
import java.io.DataOutputStream;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;

public final class CheckHull {
    private static final ThreadMXBean BEAN = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final Path FILE = Path.of("hull-test-config/submarine_hull.json");

    @SuppressWarnings("unchecked")
    private static Map<String, HullProperty> read() throws Exception {
        var method = HullStrengthConfig.class.getDeclaredMethod("readConfigFile");
        method.setAccessible(true);
        return (Map<String, HullProperty>) method.invoke(null);
    }

    private static int distinct(Map<String, HullProperty> entries) {
        var identities = Collections.newSetFromMap(new IdentityHashMap<HullProperty, Boolean>());
        identities.addAll(entries.values());
        return identities.size();
    }

    private static long retained() {
        var vm = Runtime.getRuntime();
        vm.gc();
        return vm.totalMemory() - vm.freeMemory();
    }

    private static void write(DataOutputStream out, Map<String, HullProperty> entries) throws Exception {
        out.writeInt(entries.size());
        for (var e : entries.entrySet()) {
            out.writeUTF(e.getKey());
            out.writeInt(e.getValue().maxWaterDepth());
            out.writeInt(Float.floatToRawIntBits(e.getValue().implosionChance()));
        }
    }

    private static void sync(DataOutputStream out, Map<String, HullProperty> entries, int expected) throws Exception {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            HullConfigSyncPayload.CODEC.encode(buffer, new HullConfigSyncPayload(entries));
            buffer.getBytes(0, (java.io.OutputStream) out, buffer.readableBytes());
            var packet = HullConfigSyncPayload.CODEC.decode(buffer);
            assert !buffer.isReadable() && packet.values().equals(entries);
            write(out, packet.values());
            assert distinct(packet.values()) == expected;
            HullStrengthConfig.applySynced(packet.values());
            var synced = HullStrengthConfig.getValues();
            assert synced.equals(entries);
            assert distinct(synced) == distinct(packet.values());
            System.out.println("synced records=" + distinct(synced));
            buffer.clear();
            HullConfigSyncPayload.CODEC.encode(buffer, packet);
            buffer.getBytes(0, (java.io.OutputStream) out, buffer.readableBytes());
            var copy = HullConfigSyncPayload.CODEC.decode(buffer);
            assert copy.values().equals(packet.values());
            String key = entries.keySet().iterator().next();
            assert copy.values().get(key) != packet.values().get(key);
            packet.values().clear();
            assert HullStrengthConfig.getValues().equals(entries);
        } finally {
            buffer.release();
        }
    }

    private static void cases(DataOutputStream out) throws Exception {
        String prefix = "{\"_README\":\"hulls\",\"_version\":3,";
        String row = "\"á:b\":{\"maxWaterDepth\":-3,\"implosionChance\":1.01}";
        var migrated = HullStrengthConfig.class.getDeclaredField("migrated");
        var failed = HullStrengthConfig.class.getDeclaredField("configParseFailed");
        migrated.setAccessible(true);
        failed.setAccessible(true);
        int cases = 0;
        for (String text : List.of("", "{}", "{bad", "{\"_version\":2,\"old\":{\"maxDepthY\":1}}",
                "{\"_version\":3,\"ignored\":null,\"empty\":{},\"_extra\":[]}",
                prefix + row + "}", prefix + row + ",", prefix + row + "," + row.replace("-3", "71") + "}",
                prefix + row.replace("1.01", "-0.0") + "}", prefix + row.replace("1.01", "1e-18") + "}",
                prefix + row.replace("-3", "3.1") + "}", prefix + row + "} trailing",
                prefix + row.replace("1.01", "\"0.33\"") + "}", prefix + row.replace("1.01", "NaN") + "}")) {
            try (var paths = Files.list(FILE.getParent())) {
                for (var file : paths.toList()) Files.delete(file);
            }
            if (!text.isEmpty()) Files.writeString(FILE, text);
            migrated.setBoolean(null, false);
            failed.setBoolean(null, false);
            write(out, read());
            out.writeBoolean(migrated.getBoolean(null));
            out.writeBoolean(failed.getBoolean(null));
            try (var paths = Files.list(FILE.getParent())) {
                var backups = paths.filter(p -> !p.equals(FILE)).toList();
                out.writeInt(backups.size());
                for (var backup : backups) assert Files.readString(backup).equals(text);
            }
            cases++;
        }
        System.out.println("config cases=" + cases);
    }

    public static void main(String[] args) throws Exception {
        // The MixinExtras shared-local class is generated in memory in each VM.
        OfflineMixin.start();
        com.llamalad7.mixinextras.service.MixinExtrasService.getFrom(
                com.llamalad7.mixinextras.utils.Blackboard.get("MixinExtrasServiceInstance")).initialize();
        com.llamalad7.mixinextras.sugar.impl.ref.LocalRefClassGenerator.getForType(
                org.objectweb.asm.Type.getType(Object.class));
        boolean enabled = !args[0].equals("stock");
        Files.createDirectory(FILE.getParent());
        Files.copy(Path.of("input.json"), FILE);
        read();
        long base = retained();
        long cpu = BEAN.getCurrentThreadCpuTime();
        long start = BEAN.getCurrentThreadAllocatedBytes();
        var entries = read();
        long alloc = BEAN.getCurrentThreadAllocatedBytes() - start;
        cpu = BEAN.getCurrentThreadCpuTime() - cpu;
        long live = retained() - base;
        System.out.printf("%s size=%d distinct=%d allocated=%d retained=%d cpuMs=%.2f%n",
                args[0], entries.size(), distinct(entries), alloc, live, cpu / 1e6);
        assert entries.size() > 10000;
        int unique = new HashSet<>(entries.values()).size();
        assert unique <= 1024 : "expected the generated v3 .7 fixture";
        assert distinct(entries) == (enabled ? unique : entries.size());
        long[] passes = new long[5];
        for (int i = 0; i < passes.length; i++) {
            retained();
            long before = BEAN.getCurrentThreadCpuTime();
            var next = read();
            passes[i] = BEAN.getCurrentThreadCpuTime() - before;
            assert next.equals(entries);
        }
        Arrays.sort(passes);
        System.out.printf("median CPU over five reads %.2f ms%n", passes[2] / 1e6);
        try (var out = new DataOutputStream(Files.newOutputStream(Path.of("output")))) {
            write(out, entries);
            sync(out, entries, distinct(entries));
            var edge = new LinkedHashMap<String, HullProperty>();
            int i = 0;
            for (int bits : new int[]{0, 0x80000000, 0x7fc00001, 0x7fc00002, 0x7f800000, 0}) {
                edge.put("block" + i++, new HullProperty(-1, Float.intBitsToFloat(bits)));
            }
            sync(out, edge, enabled ? 5 : 6);
            var varied = new LinkedHashMap<String, HullProperty>();
            for (int j = 0; j < 2048; j++) {
                varied.put("a" + j, new HullProperty(j, 0.5f));
                varied.put("b" + j, new HullProperty(j, 0.5f));
            }
            sync(out, varied, enabled ? 3072 : 4096);
            cases(out);
        }
    }
}
