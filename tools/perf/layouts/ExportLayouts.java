import com.cybersicilian.exile_core.compat.StateTraitLayout;
import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import static org.objectweb.asm.Opcodes.*;

/** Use Java 21 for all transformation. No game methods or static fields cross the runtime boundary. */
final class ExportLayouts {
    private static ClassNode read(String name, IMixinTransformer transformer) throws Exception {
        var node = new ClassNode();
        try (var in = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
            byte[] src = in.readAllBytes();
            new ClassReader(transformer == null ? src : transformer.transformClassBytes(name, name, src)).accept(node, 0);
        }
        return node;
    }

    private static void export(String name, String parent, ClassNode node) throws Exception {
        var out = new ClassWriter(0);
        out.visit(V21, ACC_PUBLIC, name, null, parent, null);
        for (var field : node.fields) {
            if ((field.access & ACC_STATIC) != 0) continue;
            String desc = field.desc.length() == 1 ? field.desc : "Ljava/lang/Object;";
            out.visitField(field.access, field.name, desc, null, null).visitEnd();
        }
        var ctor = out.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(ALOAD, 0);
        ctor.visitMethodInsn(INVOKESPECIAL, parent, "<init>", "()V", false);
        ctor.visitInsn(RETURN);
        ctor.visitMaxs(1, 1);
        ctor.visitEnd();
        out.visitEnd();
        Files.write(Path.of("measure", name + ".class"), out.toByteArray());
    }

    public static void main(String[] args) throws Exception {
        assert Runtime.version().feature() == 21;
        var weave = OfflineMixin.start(args);
        String pkg = "net.minecraft.world.level.block.state.";
        var holder = read(pkg + "StateHolder", weave);
        var original = read(pkg + "BlockBehaviour$BlockStateBase", weave);
        var leaf = read(pkg + "BlockState", weave);
        assert leaf.superName.equals(original.name) && original.superName.equals(holder.name);
        for (var node : List.of(holder, original, leaf)) {
            System.out.println(node.name + " " + node.fields.stream().filter(f -> (f.access & ACC_STATIC) == 0)
                    .map(f -> f.name + ":" + f.desc.charAt(0)).toList());
        }
        export("Holder", "java/lang/Object", holder);
        holder.fields.add(new FieldNode(ACC_PRIVATE | ACC_SYNTHETIC, "exile$stateView$direct", "Z", null, null));
        export("Views", "java/lang/Object", holder);
        for (boolean slots : List.of(false, true)) {
            for (String mode : List.of("Stock", "Reactions", "Full", "Lighting")) {
                var state = new ClassNode();
                original.accept(state);
                if (slots && !StateTraitLayout.Slots.apply(state)) throw new AssertionError("slots");
                boolean ok = switch (mode) {
                    case "Reactions" -> StateTraitLayout.reactions(state);
                    case "Full" -> StateTraitLayout.apply(state);
                    case "Lighting" -> StateTraitLayout.lighting(state);
                    default -> true;
                };
                if (!ok) throw new AssertionError(mode);
                for (String base : List.of("Holder", "Views")) {
                    String name = mode + (slots ? "Slots" : "") + base;
                    export(name + "Base", base, state);
                    export(name, name + "Base", leaf);
                }
            }
        }
        var entry = read("malte0811.ferritecore.impl.FastMapEntryMap", null);
        assert entry.superName.equals("java/lang/Object");
        export("PropertyView", "java/lang/Object", entry);
        var quad = read("net.minecraft.client.renderer.block.model.BakedQuad", weave);
        assert quad.fields.size() == 10;
        export("Face", "java/lang/Object", quad);
        new CompatMixinPlugin().postApply(quad.name.replace('/', '.'), quad,
                "com.cybersicilian.exile_core.mixin.compat.neoforge.FaceBytesMixin", null);
        assert quad.fields.stream().anyMatch(f -> f.name.equals("flags") && f.desc.equals("B"));
        export("PackedFace", "java/lang/Object", quad);
        for (String row : List.of("StateTraits", "StateTraits$Lit", "StateSlots")) {
            var node = read("com.cybersicilian.exile_core.client.perf." + row, null);
            assert node.superName.equals("java/lang/Record");
            export(row, "java/lang/Object", node);
        }
    }
}
