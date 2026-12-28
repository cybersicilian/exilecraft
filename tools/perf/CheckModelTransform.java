import java.nio.file.*;
import java.util.*;
import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import org.spongepowered.asm.mixin.extensibility.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

/** Run the pinned ModernFix mixin and verify the one call in its generated model-loading lambda. */
public final class CheckModelTransform implements IMixinConfigPlugin {
    // Use the real post-merge hook, without starting mod discovery in the offline JVM.
    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public void onLoad(String name) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> targets, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {
        new CompatMixinPlugin().postApply(name, node, mixin, info);
    }

    public static void main(String[] args) throws Exception {
        boolean dynamic = Boolean.parseBoolean(args[0]);
        var transformer = dynamic ? OfflineMixin.start("modern.json", "index.json", "paths.json")
                : OfflineMixin.start("index.json", "paths.json");
        String manager = "net.minecraft.client.resources.model.ModelManager";
        for (String name : new String[]{manager, "net.minecraft.server.packs.PathPackResources",
                "net.minecraft.server.packs.resources.Resource"}) {
            String path = name.replace('.', '/') + ".class";
            try (var in = CheckModelTransform.class.getClassLoader().getResourceAsStream(path)) {
                var bytes = transformer.transformClassBytes(name, name, in.readAllBytes());
                if (manager.equals(name)) checkHook(bytes, dynamic);
                if (dynamic) {
                    var output = Path.of("transformed", path);
                    Files.createDirectories(output.getParent());
                    Files.write(output, bytes);
                }
            }
        }
    }

    private static void checkHook(byte[] bytes, boolean dynamic) {
        var node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int calls = 0, states = 0;
        for (var method : node.methods) {
            for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode hook && hook.name.equals("compactStates")) {
                    if (!method.name.endsWith("$deferBlockStateLoad")
                            || !(hook.getPrevious() instanceof MethodInsnNode copy)
                            || !copy.owner.equals("java/util/Set") || !copy.name.equals("copyOf"))
                        throw new AssertionError(method.name);
                    states++;
                }
                if (!(instruction instanceof MethodInsnNode call) || !call.name.endsWith("exile$indexModels")) continue;
                if (!method.name.contains("lambda$deferBlockModelLoad$")
                        || !(call.getPrevious() instanceof MethodInsnNode freeze)
                        || !freeze.owner.equals("java/util/Map") || !freeze.name.equals("copyOf"))
                    throw new AssertionError(method.name);
                calls++;
            }
        }
        if (states != calls || calls != (dynamic ? 1 : 0)) throw new AssertionError("unexpected hooks " + calls);
        System.out.println("PASS dynamic model loading=" + dynamic + " model hooks=" + calls + " state hooks=" + states);
    }
}
