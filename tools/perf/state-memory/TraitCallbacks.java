import com.cybersicilian.exile_core.client.perf.StateTraits;
import java.util.HashMap;
import java.util.function.Consumer;
import net.minecraft.world.level.material.PushReaction;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Execute the two transformed constructor spans in isolation, with a callback between them.
 * The test supplies mutable properties so the second span must read fresh values. */
final class TraitCallbacks extends ClassLoader {
    private Class<?> define(String name, ClassWriter writer) {
        writer.visitEnd();
        var bytes = writer.toByteArray();
        return defineClass(name.replace('/', '.'), bytes, 0, bytes.length);
    }

    private static ClassWriter type(String name) {
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(V21, ACC_PUBLIC, name, null, "java/lang/Object", null);
        return writer;
    }

    void check(ClassNode node) throws Exception {
        var fields = new HashMap<String, String>();
        var state = type(node.name);
        var init = node.methods.stream().filter(m -> m.name.equals("<init>")).findFirst().orElseThrow();
        var props = node.name.substring(0, node.name.indexOf('$')) + "$Properties";
        var body = state.visitMethod(ACC_PUBLIC,"<init>","(L"+props+";Ljava/util/function/Consumer;)V",null,null);
        body.visitCode();
        body.visitVarInsn(ALOAD,0);
        body.visitMethodInsn(INVOKESPECIAL,"java/lang/Object","<init>","()V",false);
        for (String start : new String[]{"ignitedByLava","destroyTime"}) {
            var read = init.instructions.getFirst();
            while (!(read instanceof FieldInsnNode first && first.getOpcode()==GETFIELD && first.name.equals(start)))
                read = read.getNext();
            for (var op = read.getPrevious().getPrevious(); ; op=op.getNext()) {
                if (op.getOpcode()<0) continue;
                if (op instanceof VarInsnNode load) body.visitVarInsn(ALOAD,load.var==0 ? 0 : 1);
                else op.accept(body);
                if (op instanceof FieldInsnNode f) {
                    if (f.getOpcode()==GETFIELD) fields.put(f.name,f.desc);
                    else {
                        state.visitField(ACC_PUBLIC|ACC_FINAL,f.name,f.desc,null,null).visitEnd();
                        if (f.name.startsWith("exile$")) break;
                    }
                }
            }
            body.visitVarInsn(ALOAD,2);
            body.visitVarInsn(ALOAD,0);
            body.visitMethodInsn(INVOKEINTERFACE,"java/util/function/Consumer","accept","(Ljava/lang/Object;)V",true);
        }
        body.visitInsn(RETURN);
        body.visitMaxs(0,0);
        body.visitEnd();

        var inputs = type(props);
        fields.forEach((name,desc)->inputs.visitField(ACC_PUBLIC,name,desc,null,null).visitEnd());
        var empty = inputs.visitMethod(ACC_PUBLIC,"<init>","()V",null,null);
        empty.visitCode();
        empty.visitVarInsn(ALOAD,0);
        empty.visitMethodInsn(INVOKESPECIAL,"java/lang/Object","<init>","()V",false);
        empty.visitInsn(RETURN);
        empty.visitMaxs(0,0);
        empty.visitEnd();
        var source = define(props,inputs);
        var target = define(node.name,state);
        var p = source.getConstructor().newInstance();
        source.getField("ignitedByLava").setBoolean(p,true);
        source.getField("pushReaction").set(p,PushReaction.PUSH_ONLY);
        source.getField("liquid").setBoolean(p,true);
        int[] calls={0};
        Consumer<Object> observer = obj -> {
            try {
                byte packed = target.getField("exile$reaction").getByte(obj);
                var row = (StateTraits)target.getField("exile$traits").get(obj);
                assert StateTraits.ignited(packed) && StateTraits.reaction(packed)==PushReaction.PUSH_ONLY;
                assert target.getField("liquid").getBoolean(obj);
                if (calls[0]++ == 0) {
                    assert row==null && StateTraits.speed(row)==0 && !StateTraits.needsTool(row);
                    source.getField("pushReaction").set(p,PushReaction.BLOCK);
                    source.getField("destroyTime").setFloat(p,-3.25f);
                    source.getField("requiresCorrectToolForDrops").setBoolean(p,true);
                    source.getField("canOcclude").setBoolean(p,true);
                } else {
                    assert StateTraits.speed(row)==-3.25f && StateTraits.needsTool(row);
                    assert target.getField("canOcclude").getBoolean(obj);
                }
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        };
        target.getConstructor(source,Consumer.class).newInstance(p,observer);
        assert calls[0]==2;
    }
}
