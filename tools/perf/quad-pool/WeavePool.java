import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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

    // Keep the actual bakeFace implementation. Stub only BlockModel construction
    // and material lookup to avoid bootstrapping game registries or a texture atlas.
    private static void modelStub() throws Exception {
        String model = "net/minecraft/client/renderer/block/model/BlockModel";
        String bakery = "net/minecraft/client/renderer/block/model/FaceBakery";
        var node = new ClassNode();
        new ClassReader(read(model)).accept(node, 0);
        var out = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        out.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, model, null, "java/lang/Object", null);
        for (var field : node.fields)
            if (List.of("name", "parent", "FACE_BAKERY").contains(field.name)) field.accept(out);
        var init = out.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(0,0);
        init.visitEnd();
        var start = out.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        start.visitCode();
        start.visitTypeInsn(Opcodes.NEW,bakery);
        start.visitInsn(Opcodes.DUP);
        start.visitMethodInsn(Opcodes.INVOKESPECIAL,bakery,"<init>","()V",false);
        start.visitFieldInsn(Opcodes.PUTSTATIC,model,"FACE_BAKERY","L"+bakery+";");
        start.visitInsn(Opcodes.RETURN);
        start.visitMaxs(0,0);
        start.visitEnd();
        var material = out.visitMethod(Opcodes.ACC_PUBLIC,"getMaterial",
                "(Ljava/lang/String;)Lnet/minecraft/client/resources/model/Material;",null,null);
        material.visitCode();
        material.visitInsn(Opcodes.ACONST_NULL);
        material.visitInsn(Opcodes.ARETURN);
        material.visitMaxs(0,0);
        material.visitEnd();
        node.methods.stream().filter(m -> m.name.equals("bakeFace")).findFirst().orElseThrow().accept(out);
        out.visitEnd();
        write("site",model,out.toByteArray());
    }

    public static void main(String[] args) throws Exception {
        boolean faces = args[0].equals("faces") || args[0].equals("both");
        boolean elements = args[0].equals("elements") || args[0].equals("combined");
        boolean order = args[0].equals("order") || args[0].equals("both") || args[0].equals("combined");
        CheckElements.pins(elements);
        boolean packed = args[0].startsWith("packed");
        if (packed) CheckFaceBytes.pins(args[0].equals("packedStandard"));
        faces |= args[0].equals("packedShared");
        System.setProperty("exilecraft.experiment.faceOrder", Boolean.toString(order));
        System.setProperty("exilecraft.experiment.quadFaces", Boolean.toString(faces));
        if (!packed) System.setProperty("exilecraft.compact", "true");
        boolean placed = Boolean.getBoolean("test.placed");
        var configs = new java.util.ArrayList<>(List.of("sodium.json", "access.json", "more.json",
                "builder.json", "angles.json"));
        if (placed) configs.addAll(List.of("element.json", "rotation.json"));
        configs.add("pool.json");
        var t = OfflineMixin.start(configs.toArray(String[]::new));
        if (placed) {
            String model = "net.neoforged.neoforge.client.model.ElementsModel";
            var bakedModel = t.transformClassBytes(model, model, read(model));
            if (elements || args[0].equals("stock")) {
                modelStub();
                write(args[0],model,bakedModel);
            }
            var elementsNode = new ClassNode();
            new ClassReader(bakedModel).accept(elementsNode, 0);
            int redirects = 0, original = 0;
            for (var m : elementsNode.methods) if (m.name.equals("addQuads")) {
                new org.objectweb.asm.tree.analysis.Analyzer<>(new org.objectweb.asm.tree.analysis.BasicVerifier())
                        .analyze(elementsNode.name, m);
                for (var op : m.instructions) if (op instanceof MethodInsnNode call) {
                    if (call.name.contains("elementFace")) redirects++;
                    if (call.name.equals("bakeFace")) original++;
                }
            }
            assert redirects == (elements ? 1 : 0) && original == (elements ? 0 : 1);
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
        assert shape.fields.stream().anyMatch(f -> f.name.equals("flags") && f.desc.equals(packed ? "B" : "I"));
        if (args[0].equals("stock")) CheckFaceBytes.guards(result);
        write(args[0], quad, result);
        if (faces || elements) {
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
