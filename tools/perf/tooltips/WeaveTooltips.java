import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

public final class WeaveTooltips {
    private static final String STACK = "net.minecraft.world.item.ItemStack";
    private static final String FIELD = "capturedAttributes";
    private static final String MIXIN = "com.cybersicilian.exile_core.mixin.compat.quark.CompactTooltipMixin";

    public static void main(String[] args) throws Exception {
        var mode = args[0];
        boolean previous = mode.equals("previous");
        boolean enabled = mode.equals("compact") || mode.equals("standard");
        System.setProperty("exilecraft.compact", String.valueOf(previous || mode.equals("compact")));
        if (mode.equals("stock")) System.setProperty("exilecraft.optimize.tooltips", "false");
        LoadingModList.expected = "quark";
        LoadingModList.file = new ModFileInfo(List.of(CheckOptimizationOptions.mod("quark", "4.1-489")));
        var transformer = OfflineMixin.start("quark.json", previous ? "previous.json" : "current.json");
        var resource = STACK.replace('.', '/') + ".class";
        var node = new ClassNode();
        try (var stream = WeaveTooltips.class.getResourceAsStream("/" + resource)) {
            new ClassReader(transformer.transformClassBytes(STACK, STACK, stream.readAllBytes())).accept(node, 0);
        }
        if (mode.equals("stock")) checkFallback(node);
        assert node.fields.stream().anyMatch(f -> f.name.equals(FIELD));
        var getter = node.methods.stream().filter(m -> m.name.equals("quark$getCapturedAttributes")).findFirst().orElseThrow();
        assert ((getter.access & ACC_SYNCHRONIZED) != 0) == enabled : mode;
        isolate(node);
        var output = Path.of(mode, resource);
        Files.createDirectories(output.getParent());
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        Files.write(output, writer.toByteArray());
    }

    private static byte[] bytes(ClassNode node) {
        var writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    // Replay postApply against the stock merged class. An unexpected site must leave
    // the whole class alone, even if both constructors have already been scanned.
    private static void checkFallback(ClassNode original) {
        for (int trial = 0; trial <= 5; trial++) {
            var copy = new ClassNode();
            new ClassReader(bytes(original)).accept(copy, 0);
            var getter = copy.methods.stream().filter(m -> m.name.equals("quark$getCapturedAttributes")).findFirst().orElseThrow();
            switch (trial) {
                case 1 -> getter.name = "unexpectedReader";
                case 2 -> copy.methods.removeIf(m -> m.name.endsWith("$clearCapturedTooltip"));
                case 3 -> {
                    var other = new MethodNode(ACC_PUBLIC, "anotherReader", getter.desc, null, null);
                    getter.accept(other);
                    copy.methods.add(other);
                }
                case 4 -> copy.methods.stream().filter(m -> m.name.equals("<init>") && m.desc.equals("(Ljava/lang/Void;)V"))
                        .findFirst().orElseThrow().desc = "(Ljava/lang/Object;)V";
                case 5 -> {
                    var reset = copy.methods.stream().filter(m -> m.name.endsWith("$clearCapturedTooltip")).findFirst().orElseThrow();
                    for (var op : reset.instructions) {
                        if (op instanceof TypeInsnNode alloc) alloc.desc = "java/util/LinkedHashMap";
                        if (op instanceof MethodInsnNode call) call.owner = "java/util/LinkedHashMap";
                    }
                }
            }
            var before = bytes(copy);
            new CompatMixinPlugin().postApply(STACK, copy, MIXIN, null);
            assert java.util.Arrays.equals(before, bytes(copy)) == (trial != 0) : trial;
        }
        System.out.println("PASS positive control and five byte-identical fallback cases");
    }

    // Stop both constructors after the actual Quark write. Keep the merged potion
    // method and all bridges from the prior Compact implementation, without codecs.
    private static void isolate(ClassNode node) {
        node.interfaces.clear();
        node.innerClasses.clear();
        node.nestMembers = null;
        node.signature = null;
        node.fields.removeIf(f -> !f.name.equals(FIELD));
        node.methods.removeIf(m -> {
            if (m.name.equals("<init>")) return !m.desc.equals("(Ljava/lang/Void;)V")
                    && !m.desc.endsWith("ILnet/minecraft/core/component/PatchedDataComponentMap;)V");
            return !m.name.startsWith("quark$") && !m.name.contains("lazyTooltip")
                    && !m.name.contains("bridge$capturedAttributes") && !m.name.endsWith("$clearCapturedTooltip");
        });
        int constructors = 0;
        for (var method : node.methods) {
            if (method.name.equals("<init>")) {
                method.access = ACC_PUBLIC;
                var code = method.instructions;
                AbstractInsnNode last = null;
                for (var op : code) {
                    if ((op instanceof MethodInsnNode call && call.name.contains("lazyTooltip"))
                            || (op instanceof FieldInsnNode f && f.getOpcode() == PUTFIELD && f.name.equals(FIELD))) {
                        last = op;
                        break;
                    }
                }
                assert last != null;
                while (last.getNext() != null) code.remove(last.getNext());
                code.add(new InsnNode(RETURN));
                method.localVariables = null;
                method.tryCatchBlocks.clear();
                constructors++;
            }
            if (method.name.endsWith("$clearCapturedTooltip")) {
                method.name = "reset";
                method.access = ACC_PUBLIC | (method.access & ACC_SYNCHRONIZED);
                method.desc = "()V";
                method.localVariables = null;
                method.signature = null;
                method.parameters = null;
                method.visibleParameterAnnotations = null;
                method.invisibleParameterAnnotations = null;
            }
        }
        assert constructors == 2;
    }
}
