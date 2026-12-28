import java.util.*;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Use the actual transformed allocation method. A new map stands for one multipart model. */
public final class CheckSelectors extends ClassLoader {
    static final class Key {
        @Override public boolean equals(Object other) { return other instanceof Key; }
        @Override public int hashCode() { return 7; }
    }
    static java.lang.reflect.Method factory() throws Exception {
        var transformer = OfflineMixin.start("selector.json");
        String name = "net.minecraft.client.resources.model.MultiPartBakedModel";
        var node = new ClassNode();
        try (var in = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
            new ClassReader(transformer.transformClassBytes(name, name, in.readAllBytes())).accept(node, 0);
        }
        int hooks = 0;
        MethodNode factory = null;
        for (var method : node.methods) {
            if (method.name.contains("smallSelectors")) factory = method;
            for (var insn : method.instructions) {
                if (insn instanceof MethodInsnNode call && call.name.contains("smallSelectors")) {
                    assert method.name.equals("<init>");
                    hooks++;
                }
            }
        }
        if (hooks != 1 || factory == null) throw new AssertionError("missing constructor hook");
        // Extract only the allocation code to avoid bootstrapping any game registries.
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "MapFactory", null, "java/lang/Object", null);
        factory.access = Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC;
        factory.name = "create";
        factory.localVariables = null;
        factory.accept(writer);
        writer.visitEnd();
        var bytes = writer.toByteArray();
        return new CheckSelectors().defineClass("MapFactory",bytes,0,bytes.length).getMethod("create");
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        if (!CheckSelectors.class.desiredAssertionStatus()) throw new AssertionError();
        var create = factory();
        var result = (Map<Key,BitSet>)create.invoke(null);
        var golden = new Reference2ObjectOpenHashMap<Key,BitSet>();
        var keys = new Key[512];
        for (int i=0;i<keys.length;i++) {
            keys[i]=new Key();
            var bits=new BitSet();
            bits.set(i);
            golden.put(keys[i],bits);
            assert result.put(keys[i],bits)==null;
            for(int j=0;j<=i;j++) assert result.get(keys[j])==golden.get(keys[j]);
        }
        assert result.size()==512 && result.get(new Key())==null;
        assert ((Map<?,?>)create.invoke(null)).isEmpty();
        var type=Reference2ObjectOpenHashMap.class;
        var keyArray=type.getDeclaredField("key");
        var valueArray=type.getDeclaredField("value");
        keyArray.setAccessible(true);
        valueArray.setAccessible(true);
        for(int size : new int[]{0,1,4,8,16,32,512}) {
            long stock=0;
            for(boolean small:new boolean[]{false,true}) {
                Map<Key,BitSet> map=small ? (Map<Key,BitSet>)create.invoke(null) : new Reference2ObjectOpenHashMap<>();
                for(int j=0;j<size;j++) map.put(keys[j],golden.get(keys[j]));
                long bytes=Sizes.size(map)+Sizes.size(keyArray.get(map))+Sizes.size(valueArray.get(map));
                if (!small) stock=bytes;
                else {
                    assert size<=4 ? bytes<stock : bytes<=stock;
                    System.out.printf("states=%d stock=%d small=%d saved=%d%n",size,stock,bytes,stock-bytes);
                }
            }
        }
    }
}
