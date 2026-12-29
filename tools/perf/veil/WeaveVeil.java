import java.nio.file.*;
import java.util.*;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public final class WeaveVeil implements Opcodes {
    private static final String OWNER = "foundry/veil/impl/client/render/dynamicbuffer/DynamicBufferManager";

    private static ModFileInfo mod(String name, String version) {
        return new ModFileInfo(List.of(CheckOptimizationOptions.mod(name, version)));
    }

    public static void main(String[] args) throws Exception {
        String mode = args[0];
        boolean active = mode.equals("auto");
        if (mode.equals("off")) System.setProperty("exilecraft.optimize.veilBuffers", "false");
        LoadingModList.installed = Map.of("neoforge", mod("neoforge", "21.1.267"),
                "sable", mod("sable", mode.equals("sable") ? "2.0.7" : "2.0.6"),
                "veil", mod("veil", mode.equals("veil") ? "4.3.3" : "4.3.2"));
        var transformer = OfflineMixin.start("buffers.json");
        for (var owner : List.of(OWNER + "$DynamicBuffer", OWNER,
                "foundry/veil/api/client/render/framebuffer/AdvancedFbo$Builder",
                "foundry/veil/api/client/render/framebuffer/FramebufferManager")) {
            var name = owner.replace('/', '.');
            try (var in = ClassLoader.getSystemResourceAsStream(owner + ".class")) {
                byte[] woven = transformer.transformClassBytes(name, name, in.readAllBytes());
                var node = new ClassNode();
                new ClassReader(woven).accept(node, 0);
                if (owner.equals(OWNER)) {
                    check(node, active);
                    var writer = new ClassWriter(0);
                    node.accept(writer);
                    woven = writer.toByteArray();
                } else if (owner.endsWith("AdvancedFbo$Builder")) {
                    assert node.methods.stream().anyMatch(m -> m.name.contains("exile$lightDepth")) == active;
                } else if (owner.endsWith("FramebufferManager")) {
                    for (String hook : new String[]{"exile$release", "exile$prepare", "exile$lookup", "exile$publish"}) {
                        assert node.methods.stream().anyMatch(m -> m.name.contains(hook)) == active : hook;
                    }
                } else {
                    assert node.interfaces.stream().anyMatch(i -> i.endsWith("/VeilBufferAccess")) == active;
                }
                Path out = Path.of(mode, owner + ".class");
                Files.createDirectories(out.getParent());
                Files.write(out, woven);
            }
        }
        lighting(mode, transformer, active);
        System.out.println("PASS Veil routing " + mode);
    }

    // Transform the installed target before transplanting drawLights into the GL fixture.
    // The control keeps the same woven managers but uses the original draw method.
    private static void lighting(String mode, org.spongepowered.asm.mixin.transformer.IMixinTransformer transformer,
                                 boolean active) throws Exception {
        String owner = "foundry/veil/api/client/render/VeilRenderSystem";
        String name = owner.replace('/', '.');
        byte[] original;
        try (var jar = new java.util.jar.JarFile("veil.jar")) {
            original = jar.getInputStream(jar.getJarEntry(owner + ".class")).readAllBytes();
        }
        byte[] woven = transformer.transformClassBytes(name, name, original);
        project(mode, owner, woven, active);
        if (active) project("prior", owner, original, false);
    }

    private static void project(String mode, String owner, byte[] source, boolean active) throws Exception {
        var target = new ClassNode();
        new ClassReader(source).accept(target, 0);
        var fixture = new ClassNode();
        try (var in = ClassLoader.getSystemResourceAsStream(owner + ".class")) {
            new ClassReader(in).accept(fixture, 0);
        }
        fixture.methods.removeIf(m -> m.name.equals("drawLights"));
        for (var m : target.methods) {
            if (m.name.equals("drawLights") || m.name.contains("exile$")) fixture.methods.add(m);
        }
        for (var f : target.fields) if (f.name.contains("exile$")) fixture.fields.add(f);
        assert fixture.methods.stream().anyMatch(m -> m.name.contains("exile$emptyPass")) == active;
        var writer = new ClassWriter(0);
        fixture.accept(writer);
        var out = Path.of(mode, owner + ".class");
        Files.createDirectories(out.getParent());
        Files.write(out, writer.toByteArray());
    }

    private static void check(ClassNode node, boolean active) {
        List<String> hooks = new ArrayList<>(), users = new ArrayList<>();
        for (var m : node.methods) {
            for (var i : m.instructions) {
                if (i instanceof MethodInsnNode c && c.owner.equals(OWNER) && c.name.contains("exile$"))
                    hooks.add(m.name + "/" + c.name.substring(c.name.indexOf("exile$")));
                if (i instanceof FieldInsnNode f && f.owner.equals(OWNER+"$DynamicBuffer") && f.name.equals("textureId"))
                    users.add(m.name);
            }
        }
        assert users.equals(List.of("getBufferTexture","free","setupRenderState")) : users;
        assert hooks.equals(active ? List.of("<init>/exile$initialImage", "setActiveBuffers/exile$activateImages",
                "resizeFramebuffers/exile$resizeImage") : List.of()) : hooks;
        // Keep the real mask and layer computation. Omit the global renderer, shader
        // notifications and wrapper teardown. The test owns and frees its own FBOs.
        for (var m : node.methods) {
            if (m.name.equals("deleteFramebuffers")) {
                m.instructions.clear();
                m.instructions.add(new InsnNode(RETURN));
            } else if (m.name.equals("setActiveBuffers")) {
                var it = m.instructions.getFirst();
                while (!(it instanceof MethodInsnNode c && c.name.equals("renderer"))) it=it.getNext();
                while (it != null) {
                    var next = it.getNext();
                    m.instructions.remove(it);
                    it = next;
                }
                m.instructions.add(new InsnNode(ICONST_1));
                m.instructions.add(new InsnNode(IRETURN));
            } else continue;
            m.tryCatchBlocks.clear();
            m.localVariables.clear();
        }
    }
}
