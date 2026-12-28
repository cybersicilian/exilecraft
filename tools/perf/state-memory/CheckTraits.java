import com.cybersicilian.exile_core.client.perf.StateTraits;
import com.cybersicilian.exile_core.compat.StateTraitLayout;
import net.minecraft.world.level.block.state.BlockBehaviour.StatePredicate;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import static org.objectweb.asm.Opcodes.*;

public class CheckTraits extends ClassLoader {
    static final String NAME="net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase";
    static ClassNode original() throws Exception {
        var node=new ClassNode();
        new ClassReader(NAME).accept(node,0);
        return node;
    }
    static void verify(ClassNode state) throws Exception {
        int n=0;
        for(var method:state.methods) {
            if ((method.access & (ACC_ABSTRACT|ACC_NATIVE))==0)
                new Analyzer<>(new BasicVerifier()).analyze(state.name,method);
            for(var op:method.instructions) {
                if(op instanceof MethodInsnNode call && call.owner.endsWith("/StateTraits")) {
                    assert call.getOpcode()==INVOKESTATIC;
                    if(method.name.equals("<init>")) assert call.name.equals("snapshot");
                    n++;
                }
            }
        }
        if(n!=11)throw new AssertionError("hooks "+n);
        assert !StateTraitLayout.apply(state);
    }
    static void checks() throws Exception {
        var transformer=OfflineMixin.start("traits.json");
        var node=new ClassNode();
        try(var in=ClassLoader.getSystemResourceAsStream(NAME.replace('.','/')+".class")){
            new ClassReader(transformer.transformClassBytes(NAME,NAME,in.readAllBytes())).accept(node,0);
        }
        if(!StateTraitLayout.apply(node))throw new AssertionError("pinned target refused");
        verify(node);
        var foreign=original();
        var f=foreign.fields.stream().filter(field->field.name.equals("isViewBlocking")).findFirst().orElseThrow();
        f.access=ACC_PUBLIC|ACC_FINAL;
        assert !StateTraitLayout.apply(foreign);
        var writer=original();
        var method=writer.methods.stream().filter(m->m.name.equals("isSuffocating")).findFirst().orElseThrow();
        method.instructions.insert(new FieldInsnNode(PUTFIELD,writer.name,f.name,f.desc));
        assert !StateTraitLayout.apply(writer);
        var modified=original();
        for(var m:modified.methods) for(var insn:m.instructions) {
            if(insn instanceof FieldInsnNode field && field.name.equals("isRedstoneConductor")
                   && field.getOpcode()==PUTFIELD) { m.instructions.insert(field,new InsnNode(NOP));break; }
        }
        assert !StateTraitLayout.apply(modified);
        System.out.println("PASS pinned state, ten reads + snapshot, bypass changed visibility, extra write and intervening operation");
    }
    static final StatePredicate a=(s,w,p)->true, b=(s,w,p)->false, c=(s,w,p)->true, d=(s,w,p)->false, e=(s,w,p)->true;
    static StateTraits sample(StatePredicate a, StatePredicate b, StatePredicate c, StatePredicate d, StatePredicate e) {
        return StateTraits.snapshot(a,b,c,d,e,null,true,null,false);
    }
    static void identity() {
        var row=sample(a,b,c,d,e);
        assert row==sample(a,b,c,d,e);
        assert StateTraits.conductor(row)==a && StateTraits.suffocating(row)==b && StateTraits.blocking(row)==c;
        assert StateTraits.post(row)==d && StateTraits.emissive(row)==e;
        assert StateTraits.conductor(null)==null && StateTraits.emissive(null)==null;
        assert row!=sample(b,b,c,d,e);
        assert row!=sample(a,a,c,d,e);
        assert row!=sample(a,b,b,d,e);
        assert row!=sample(a,b,c,c,e);
        assert row!=sample(a,b,c,d,d);
        assert StateTraits.conductor(sample(null,b,c,d,e))==null;
    }
    // Model HotSpot layout with the real field descriptors and inheritance, without booting registries.
    Class<?> layout(String name, ClassNode state) throws Exception {
        if (name.equals("java/lang/Object")) return Object.class;
        var node = new ClassNode();
        new ClassReader(name).accept(node,ClassReader.SKIP_CODE);
        if (node.name.equals(state.name)) node = state;
        var parent = layout(node.superName,state);
        var writer = new ClassWriter(0);
        writer.visit(V21, ACC_PUBLIC, name, null, Type.getInternalName(parent), null);
        for (var field : node.fields)
            if ((field.access & ACC_STATIC) == 0) writer.visitField(field.access,field.name,field.desc,null,null).visitEnd();
        var init = writer.visitMethod(ACC_PUBLIC,"<init>","()V",null,null);
        init.visitCode();
        init.visitVarInsn(ALOAD,0);
        init.visitMethodInsn(INVOKESPECIAL,node.superName,"<init>","()V",false);
        init.visitInsn(RETURN);
        init.visitMaxs(1,1);
        init.visitEnd();
        writer.visitEnd();
        var bytes = writer.toByteArray();
        return defineClass(name.replace('/','.'),bytes,0,bytes.length);
    }
    static long size(boolean share) throws Exception {
        var state = original();
        if (share) assert StateTraitLayout.apply(state);
        var model = new CheckTraits().layout("net/minecraft/world/level/block/state/BlockState",state);
        return Sizes.size(model.getConstructor().newInstance());
    }
    static void values() throws Exception {
        var row = sample(a,b,c,d,e);
        assert StateTraits.sound(null)==null && StateTraits.offset(null)==null;
        assert !StateTraits.particles(null) && !StateTraits.replaceable(null);
        assert StateTraits.particles(row);
        assert !StateTraits.replaceable(row);
        var snapshot = java.util.Arrays.stream(StateTraits.class.getMethods())
                .filter(m -> m.getName().equals("snapshot")).findFirst().orElseThrow();
        var arguments = new Object[]{a,b,c,d,e,null,true,null,false};
        var offset = (net.minecraft.world.level.block.state.BlockBehaviour.OffsetFunction) (state,level,pos) -> null;
        var others = new Object[]{b,c,d,e,a,offset,false,null,true};
        for (int i=0; i<others.length; i++) {
            if (others[i] == null) continue; // avoid initializing the vanilla sound registry
            var changed = arguments.clone();
            changed[i] = others[i];
            var baseline = snapshot.invoke(null,arguments);
            var next = snapshot.invoke(null,changed);
            assert next != baseline && snapshot.invoke(null,changed)==next;
            assert others[i].equals(StateTraits.class.getRecordComponents()[i].getAccessor().invoke(next));
        }
    }
    public static void main(String[] args) throws Exception {
        if (!CheckTraits.class.desiredAssertionStatus()) throw new AssertionError();
        checks();
        identity();
        values();
        long stock = size(false), shared = size(true), row = Sizes.size(sample(a,b,c,d,e));
        assert shared < stock;
        System.out.printf("stock=%d shared=%d row=%d%n",stock,shared,row);
        for (int run : new int[]{1,2,4,64}) {
            int n = 2048, rows = 0;
            StateTraits previous = null;
            for (int i=0; i<n; i++) {
                var traits = sample((i/run%2==0)?a:e,b,c,d,e);
                if (traits != previous) rows++;
                previous = traits;
            }
            assert rows == n/run;
            System.out.printf("run=%d rows=%d saved/state=%.3f%n",run,rows,stock-shared-(double)row*rows/n);
        }
    }
}
