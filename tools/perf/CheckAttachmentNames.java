import com.atsuishio.superbwarfare.client.ItemModelHelper;
import com.atsuishio.superbwarfare.data.gun.GunData;
import com.google.gson.JsonParser;
import java.io.BufferedOutputStream;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import software.bernie.geckolib.cache.object.GeoBone;

/** Exercise the installed 0.8.9.2 helper before and after weaving. No world, renderer or item registry. */
public final class CheckAttachmentNames {
    private static int sites(byte[] bytes, String target) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int count = 0;
        for (var method : node.methods) {
            if (!method.name.startsWith("split")) continue;
            for (var insn : method.instructions)
                if (insn instanceof MethodInsnNode call && call.name.contains(target)) count++;
        }
        return count;
    }

    private static void weave() throws Exception {
        var name = "com.atsuishio.superbwarfare.client.ItemModelHelper";
        var file = name.replace('.', '/') + ".class";
        var transformer = OfflineMixin.start("names.json");
        try (var stream = CheckAttachmentNames.class.getClassLoader().getResourceAsStream(file)) {
            byte[] input = stream.readAllBytes();
            assert sites(input, "split") == 4;
            byte[] bytes = transformer.transformClassBytes(name, name, input);
            assert sites(bytes, "exile$splitAttachment") == 4;
            var output = Path.of("woven", file);
            Files.createDirectories(output.getParent());
            Files.write(output, bytes);
        }
    }

    private static GeoBone bone(String name) {
        return new GeoBone(null, name, false, 0d, false, false);
    }

    private static GeoBone[] load(String file) throws Exception {
        var bones = new ArrayList<GeoBone>();
        int models = 0;
        try (var zip = new ZipFile(file)) {
            for (var entry : zip.stream().toList()) {
                String path = entry.getName();
                if (!path.startsWith("assets/superbwarfare/geo/") || !path.endsWith(".json")) continue;
                try (var reader = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
                    var model = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("minecraft:geometry");
                    for (var part : model)
                        for (var b : part.getAsJsonObject().getAsJsonArray("bones"))
                            bones.add(bone(b.getAsJsonObject().get("name").getAsString()));
                    models++;
                }
            }
        }
        System.out.printf("Models %d bones %d%n", models, bones.size());
        assert models == 85 && bones.size() == 5015;
        return bones.toArray(GeoBone[]::new);
    }

    private static void draw(GeoBone bone, boolean held) {
        if (held) ItemModelHelper.handleGunAttachments(bone, null, bone.getName());
        else ItemModelHelper.hideAllAttachments(bone, bone.getName());
    }

    private static void verify(GeoBone[] bones, Path output) throws Exception {
        var cases = new ArrayList<>(List.of(bones));
        for (String prefix : List.of("Scope", "Barrel", "Magazine", "Grip", "Stock", "AmmoType", "Other"))
            for (String suffix : List.of("", "0", "1", "01", "12", "12A", "A1B2", "1_2", "-1", "+3",
                    "2147483647", "2147483648", "Ø3", "３", "𝟘5", "a\n234", "X00001", "7.0"))
                cases.add(bone(prefix + suffix));
        int changed = 0;
        try (var out = new BufferedOutputStream(Files.newOutputStream(output))) {
            for (int selected : new int[]{-1, 0, 1, 2, 3, 12, Integer.MAX_VALUE}) {
                GunData.selected = selected;
                for (int state = 0; state < 4; state++) {
                    for (var bone : cases) {
                        bone.setHidden((state & 1) != 0);
                        bone.setChildrenHidden((state & 2) != 0);
                        draw(bone, selected != -1);
                        int flags = (bone.isHidden() ? 1 : 0) | (bone.isHidingChildren() ? 2 : 0);
                        if (flags != state) changed++;
                        out.write(flags);
                    }
                }
            }
        }
        assert changed != 0;
        System.out.printf("Visibility checks %d changed %d%n", Files.size(output), changed);
    }

    private static long pass(GeoBone[] bones, boolean held, int loops) {
        long hidden = 0;
        for (int i = 0; i < loops; i++) {
            GunData.selected = i % 4;
            for (var bone : bones) {
                draw(bone, held);
                if (bone.isHidden()) hidden++;
            }
        }
        return hidden;
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("weave")) {
            weave();
            return;
        }
        var bones = load(args[1]);
        verify(bones, Path.of(args[0] + ".flags"));
        for (var bone : bones) bone.setHidden(false);
        var stats = ManagementFactory.getPlatformMXBean(com.sun.management.ThreadMXBean.class);
        assert stats.isThreadAllocatedMemoryEnabled() && stats.isThreadCpuTimeEnabled();
        for (boolean held : new boolean[]{false, true}) {
            pass(bones, held, 32);
            int loops = 96;
            long cpu = stats.getCurrentThreadCpuTime();
            long bytes = stats.getCurrentThreadAllocatedBytes();
            long hidden = pass(bones, held, loops);
            bytes = stats.getCurrentThreadAllocatedBytes() - bytes;
            cpu = stats.getCurrentThreadCpuTime() - cpu;
            Files.writeString(Path.of(args[0] + "-" + held + ".bytes"), Long.toString(bytes));
            System.out.printf("%s held=%s hidden=%d per sweep %.0f bytes %.3f ms CPU%n",
                    args[0], held, hidden, (double) bytes / loops, cpu / (1e6 * loops));
        }
    }
}
