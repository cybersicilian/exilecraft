import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/** Isolate registry static initialization while retaining the real map implementations. */
public final class WeaveComponents {
    private static final String CORE = "net.minecraft.core.component.";
    private static final String DERIVED = "io.wispforest.owo.ext.DerivedComponentMap";

    private static void skipCodecs(ClassNode node) {
        var cl = node.methods.stream().filter(m -> m.name.equals("<clinit>")).findFirst().orElseThrow();
        if (node.name.endsWith("DataComponentType")) {
            node.methods.remove(cl);
            return;
        }
        // Keep the real EMPTY instance. Stop before any registry-backed codecs are initialized.
        var iter = cl.instructions.iterator();
        while (iter.hasNext()) {
            if (iter.next() instanceof FieldInsnNode f && f.getOpcode() == Opcodes.PUTSTATIC && f.name.equals("EMPTY")) {
                while (iter.hasNext()) { iter.next(); iter.remove(); }
                cl.instructions.add(new InsnNode(Opcodes.RETURN));
                cl.localVariables = null;
                return;
            }
        }
        throw new AssertionError(node.name);
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("sites")) {
            // This VM uses the real patched Minecraft jar ahead of the fixture classes.
            var mixer = OfflineMixin.start("owo.json");
            var name = "net.minecraft.world.item.ItemStack";
            try (var in = WeaveComponents.class.getClassLoader().getResourceAsStream(name.replace('.', '/') + ".class")) {
                var node = new ClassNode();
                new ClassReader(mixer.transformClassBytes(name, name, in.readAllBytes())).accept(node, 0);
                assert node.methods.size() > 60 : "Fixture stack on class path";
                int inject = 0, derive = 0;
                for (var method : node.methods) for (var insn : method.instructions) {
                    if (insn instanceof MethodInsnNode m && m.name.contains("injectDerivedComponentMap")) inject++;
                    if (insn instanceof MethodInsnNode m && m.name.contains("deriveComponents")) derive++;
                }
                assert inject == 1 && derive == 4 : inject + "/" + derive;
                System.out.println("PASS real ItemStack constructor and four owo derive hooks");
            }
            return;
        }
        boolean lazy = args[0].equals("lazy");
        var configs = new ArrayList<>(List.of("modern.json","accessories.json","lithium.json","ferrite.json","owo.json"));
        configs.add(lazy ? "lazy.json" : "baseline.json");
        var transformer = OfflineMixin.start(configs.toArray(String[]::new));
        for (var name : List.of(CORE + "DataComponentType", CORE + "DataComponentMap", CORE + "DataComponentPatch",
                CORE + "PatchedDataComponentMap", "net.minecraft.world.item.ItemStack", DERIVED)) {
            String file = name.replace('.', '/') + ".class";
            try (var stream = WeaveComponents.class.getClassLoader().getResourceAsStream(file)) {
                byte[] bytes = transformer.transformClassBytes(name, name, stream.readAllBytes());
                var node = new ClassNode();
                new ClassReader(bytes).accept(node, 0);
                if (name.startsWith(CORE) && !name.endsWith("PatchedDataComponentMap")) {
                    skipCodecs(node);
                    var out = new ClassWriter(0);
                    node.accept(out);
                    bytes = out.toByteArray();
                }
                if (name.equals(DERIVED)) {
                    int count = 0;
                    for (var method : node.methods) for (var inst : method.instructions)
                        if (inst instanceof MethodInsnNode m && m.name.contains("exile$")) ++count;
                    assert count == (lazy ? 5 : 0) : count;
                }
                Path dest = Path.of(args[0], file);
                Files.createDirectories(dest.getParent());
                Files.write(dest, bytes);
            }
        }
    }
}
