import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Transform the installed targets, then test those classes first on a fresh JVM's classpath. */
final class WeaveAtlasRows {
    private static void gates() {
        var plugin = new CompatMixinPlugin();
        String nameKey = "com.cybersicilian.exile_core.mixin.compat.sodium.AtlasBiasMixin";
        LoadingModList.expected = "sodium";
        for (boolean compact : List.of(false, true)) {
            System.setProperty("exilecraft.compact", Boolean.toString(compact));
            System.clearProperty("exilecraft.optimize.atlasRows");
            assert !plugin.shouldApplyMixin("", nameKey);
            System.setProperty("exilecraft.optimize.atlasRows", "true");
            LoadingModList.file = null;
            assert !plugin.shouldApplyMixin("", nameKey);
            for (String version : List.of("0.8.12+mc1.21.1", "0.8.13+mc1.21.1")) {
                LoadingModList.file = new ModFileInfo(List.of(CheckOptimizationOptions.mod("sodium", version)));
                assert plugin.shouldApplyMixin("", nameKey) == version.equals("0.8.13+mc1.21.1");
            }
            System.setProperty("exilecraft.fullAtlas", "true");
            assert !plugin.shouldApplyMixin("", nameKey);
            System.clearProperty("exilecraft.fullAtlas");
        }
    }

    public static void main(String[] args) throws Exception {
        gates();
        var transformer = OfflineMixin.start("rows.json");
        for (String name : List.of("net.caffeinemc.mods.sodium.client.render.chunk.shader.DefaultShaderInterface",
                "net.minecraft.client.renderer.texture.SpriteLoader",
                "net.fabricmc.fabric.impl.renderer.SpriteFinderImpl",
                "appeng.thirdparty.fabric.SpriteFinderImpl", "guideme.scene.export.SpriteFinder")) {
            for (String suffix : !name.contains("SpriteFinder") ? List.of("") : List.of("", "$Node")) {
                String cls = name + suffix;
                String resource = cls.replace('.', '/') + ".class";
                try (var stream = ClassLoader.getSystemResourceAsStream(resource)) {
                    byte[] src = stream.readAllBytes();
                    byte[] dst = transformer.transformClassBytes(cls, cls, src);
                    if (Arrays.equals(src, dst)) throw new AssertionError(cls);
                    var file = Path.of("woven", resource);
                    Files.createDirectories(file.getParent());
                    Files.write(file, cls.endsWith("ShaderInterface") ? isolate(dst) : dst);
                    System.out.println("Wove " + cls);
                }
            }
        }
    }

    // Run the installed uniform calculation without a Minecraft client or GL device.
    // Supply its two locals as arguments and return the two arguments of the real set call.
    private static byte[] isolate(byte[] code) {
        var cls = new ClassNode();
        new ClassReader(code).accept(cls, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        var method = cls.methods.stream().filter(m -> m.name.equals("setupState")).findFirst().orElseThrow();
        var body = method.instructions;
        while (!(body.getFirst() instanceof VarInsnNode v && v.getOpcode() == DSTORE && v.var == 2))
            body.remove(body.getFirst());
        body.remove(body.getFirst());
        var handlers = cls.methods.stream().filter(m -> m.name.contains("exile$terrainV")).toList();
        assert handlers.size() == 1 && (handlers.getFirst().access & ACC_STATIC) != 0;
        int reads = 0, writes = 0;
        for (var insn : body.toArray()) {
            if (insn instanceof FieldInsnNode f && f.name.equals("uniformTexCoordShrink")) {
                assert f.getOpcode() == GETFIELD && f.getPrevious().getOpcode() == ALOAD;
                body.remove(f.getPrevious());
                body.remove(f);
                reads++;
            }
            if (insn instanceof MethodInsnNode m && m.name.equals("set") && m.desc.equals("(FF)V")) {
                while (m.getNext() != null) body.remove(m.getNext());
                body.remove(m);
                body.add(new MethodInsnNode(INVOKESTATIC,
                        "com/cybersicilian/exile_core/client/perf/TerrainUV", "capture", "(FF)[F", false));
                body.add(new InsnNode(ARETURN));
                writes++;
                break;
            }
        }
        assert reads == 1 && writes == 1;
        method.name = "sample";
        method.access = ACC_PUBLIC | ACC_STATIC;
        method.desc = "(Ljava/lang/Object;Lnet/caffeinemc/mods/sodium/mixin/core/render/texture/TextureAtlasAccessor;D)[F";
        var out = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        out.visit(cls.version, ACC_PUBLIC, cls.name, null, "java/lang/Object", null);
        method.accept(out);
        handlers.getFirst().accept(out);
        out.visitEnd();
        return out.toByteArray();
    }
}
