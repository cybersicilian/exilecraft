import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public final class WeavePool {
    private static byte[] read(String name) throws Exception {
        try (var input = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
            return input.readAllBytes();
        }
    }

    private static void write(String folder, String name, byte[] bytes) throws Exception {
        Path path = Path.of(folder, name.replace('.', '/') + ".class");
        Files.createDirectories(path.getParent());
        Files.write(path, bytes);
    }

    public static void main(String[] args) throws Exception {
        boolean faces = args[0].equals("faces") || args[0].equals("both");
        boolean order = args[0].equals("order") || args[0].equals("both");
        System.setProperty("exilecraft.experiment.faceOrder", Boolean.toString(order));
        System.setProperty("exilecraft.experiment.quadFaces", Boolean.toString(faces));
        LoadingModList.installed = Map.of("ferritecore", new ModFileInfo(List.of(
                CheckOptimizationOptions.mod("ferritecore", "7.0.3"))),
                "neoforge", new ModFileInfo(List.of(CheckOptimizationOptions.mod("neoforge", "21.1.267"))));
        System.setProperty("exilecraft.compact", "true");
        boolean placed = Boolean.getBoolean("test.placed");
        var configs = new java.util.ArrayList<>(List.of("sodium.json", "access.json", "more.json",
                "builder.json", "angles.json"));
        if (placed) configs.addAll(List.of("element.json", "rotation.json"));
        configs.add("pool.json");
        var t = OfflineMixin.start(configs.toArray(String[]::new));
        if (placed) {
            String rotation = "net.minecraft.client.renderer.block.model.BlockElementRotation";
            write(args[0], rotation, t.transformClassBytes(rotation, rotation, read(rotation)));
            String bakery = "net.minecraft.client.renderer.block.model.FaceBakery";
            var baked = t.transformClassBytes(bakery, bakery, read(bakery));
            var target = new ClassNode();
            new ClassReader(baked).accept(target, 0);
            assert target.methods.stream().anyMatch(m -> m.name.contains("rotateEuler"));
            checkBakery(target,order);
            write(args[0], bakery, baked);
        }
        String angles = "net.minecraft.client.renderer.block.model.BlockElement$Deserializer";
        write(args[0], angles, t.transformClassBytes(angles, angles, read(angles)));
        String builder = "net.minecraft.client.resources.model.SimpleBakedModel$Builder";
        var resultBuilder = t.transformClassBytes(builder, builder, read(builder));
        var b = new ClassNode();
        new ClassReader(resultBuilder).accept(b, 0);
        assert b.methods.stream().anyMatch(m -> m.name.contains("shareFace")) == faces;
        assert b.methods.stream().anyMatch(m -> m.name.contains("deduplicate"));
        write(args[0], builder, resultBuilder);
        String quad = "net.minecraft.client.renderer.block.model.BakedQuad";
        byte[] result = t.transformClassBytes(quad, quad, read(quad));
        var shape = new ClassNode();
        new ClassReader(result).accept(shape, 0);
        assert shape.methods.stream().anyMatch(m -> m.name.equals("setVertices"));
        assert shape.fields.size() == 10 : shape.fields;
        write(args[0], quad, result);
        if (faces) {
            shape.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, "extra", "I", null, null));
            var extra = new ClassWriter(0);
            shape.accept(extra);
            write("unknown", quad, extra.toByteArray());
        }

        // Use NeoForge's exact normal packing without bootstrapping client events.
        String hooks = "net.neoforged.neoforge.client.ClientHooks";
        var node = new ClassNode();
        new ClassReader(read(hooks)).accept(node, 0);
        node.fields.clear();
        node.methods.removeIf(m -> !m.name.equals("fillNormal") && !m.name.equals("getVertexPos"));
        assert node.methods.size() == 2;
        var writer = new ClassWriter(0);
        node.accept(writer);
        write(args[0], hooks, writer.toByteArray());
    }

    // The shared Direction array must never escape the two length checks and read-only loop.
    private static void checkBakery(ClassNode bakery, boolean order) {
        int sites=0, guards=0;
        for (var method:bakery.methods) {
            if (!List.of("setupShape","calculateFacing","recalculateWinding","bakeQuad").contains(method.name))
                continue;
            for (var op:method.instructions) {
                if (!(op instanceof MethodInsnNode call)) continue;
                if (call.name.contains("needsWinding")) {
                    assert method.name.equals("bakeQuad");
                    guards++;
                }
                if (!call.desc.equals("()[Lnet/minecraft/core/Direction;")) continue;
                sites++;
                if (order) assert call.name.contains(method.name.equals("calculateFacing") ? "normalSides" : "shapeSides");
                else assert call.owner.equals("net/minecraft/core/Direction") && call.name.equals("values");
                if (!method.name.equals("calculateFacing")) {
                    assert call.getNext().getOpcode()==Opcodes.ARRAYLENGTH;
                    continue;
                }
                var store=(VarInsnNode)call.getNext();
                assert store.getOpcode()==Opcodes.ASTORE;
                int loads=0;
                for (var next=store.getNext();next!=null;next=next.getNext()) {
                    if (!(next instanceof VarInsnNode v) || v.var!=store.var) continue;
                    assert v.getOpcode()==Opcodes.ALOAD;
                    if (loads++==0) assert v.getNext().getOpcode()==Opcodes.ARRAYLENGTH;
                    else assert v.getNext().getOpcode()==Opcodes.ILOAD
                            && v.getNext().getNext().getOpcode()==Opcodes.AALOAD;
                }
                assert loads==2;
            }
        }
        assert sites==3 && guards==(order?1:0);
    }
}
