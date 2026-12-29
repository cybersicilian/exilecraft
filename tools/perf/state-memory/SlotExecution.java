import java.lang.ref.SoftReference;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Execute the generated access sequences under their actual owner, omitting registry initialization. */
public final class SlotExecution extends ClassLoader {
    private static final String CACHE="xfacthd/framedblocks/api/block/cache/StateCache";
    private static final String SHAPE="net/minecraft/world/phys/shapes/VoxelShape";
    private static final String EMPTY="moreculling$EMPTY_OCCLUSION_SHAPES";
    private static final String FULL="moreculling$FULL_BLOCK_OCCLUSION_SHAPES";
    public interface Probe {
        Object model();
        Object frame();
        Object faces();
        void write0(Object value);
        void write1(Object value);
        void write2(Object value);
    }

    private ClassWriter owner(String name,String... interfaces) {
        var writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(V21,ACC_PUBLIC,name,null,"java/lang/Object",interfaces);
        var init=writer.visitMethod(ACC_PUBLIC,"<init>","()V",null,null);
        init.visitCode();
        init.visitVarInsn(ALOAD,0);
        init.visitMethodInsn(INVOKESPECIAL,"java/lang/Object","<init>","()V",false);
        init.visitInsn(RETURN);
        init.visitMaxs(0,0);
        init.visitEnd();
        return writer;
    }
    private Class<?> define(String name,ClassWriter writer) {
        writer.visitEnd();
        var bytes=writer.toByteArray();
        return defineClass(name.replace('/','.'),bytes,0,bytes.length);
    }

    void check(ClassNode node) throws Exception {
        var frame=define(CACHE,owner(CACHE)).getConstructor().newInstance();
        var writer=owner(node.name,Type.getInternalName(Probe.class));
        for(var f:node.fields) if(f.name.startsWith("exile$slot") || f.name.equals(EMPTY) || f.name.equals(FULL))
            writer.visitField(f.access,f.name,f.desc,null,null).visitEnd();
        var cl=writer.visitMethod(ACC_STATIC,"<clinit>","()V",null,null);
        cl.visitCode();
        var seen=new java.util.HashSet<String>();
        for(var m:node.methods) for(var op:m.instructions) {
            if(op instanceof FieldInsnNode f && f.getOpcode()==PUTSTATIC && f.name.startsWith("exile$slot")) {
                if(f.name.equals("exile$slotEmpty") || f.name.equals("exile$slotFull")) {
                    var source=(FieldInsnNode) f.getPrevious().getPrevious();
                    assert source.name.equals(f.name.equals("exile$slotEmpty") ? EMPTY : FULL);
                    assert f.getPrevious().getPrevious().getPrevious() instanceof FieldInsnNode assigned
                            && assigned.getOpcode()==PUTSTATIC && assigned.name.equals(source.name);
                    cl.visitInsn(ICONST_1);
                    cl.visitTypeInsn(ANEWARRAY,SHAPE);
                    cl.visitFieldInsn(PUTSTATIC,node.name,source.name,"[L"+SHAPE+";");
                }
                f.getPrevious().getPrevious().accept(cl);
                f.getPrevious().accept(cl);
                f.accept(cl);
            }
            if(!(op instanceof MethodInsnNode c) || !c.owner.endsWith("/StateSlots")
                    || c.name.equals("shared") || c.name.equals("bind")) continue;
            boolean write=c.name.equals("write");
            var name=write?"write"+(c.getPrevious().getOpcode()-ICONST_0):c.name;
            if(!seen.add(name)) continue;
            var method=writer.visitMethod(ACC_PUBLIC,name,write?"(Ljava/lang/Object;)V":"()Ljava/lang/Object;",null,null);
            method.visitCode();
            method.visitVarInsn(ALOAD,0);
            if(write) {
                method.visitVarInsn(ALOAD,1);
                c.getPrevious().getPrevious().getPrevious().getPrevious().accept(method);
                c.getPrevious().getPrevious().getPrevious().accept(method);
                c.getPrevious().getPrevious().accept(method);
            }
            c.getPrevious().accept(method);
            c.accept(method);
            if(name.equals("frame")) c.getNext().accept(method);
            method.visitInsn(write?RETURN:ARETURN);
            method.visitMaxs(0,0);
            method.visitEnd();
        }
        cl.visitInsn(RETURN);
        cl.visitMaxs(0,0);
        cl.visitEnd();
        var type=define(node.name,writer);
        var a=(Probe)type.getConstructor().newInstance();
        var b=(Probe)type.getConstructor().newInstance();
        assert a.faces()==null && a.model()==null && a.frame()==null;
        var initial=type.getDeclaredField(EMPTY);
        var slots=type.getDeclaredField("exile$slots");
        initial.setAccessible(true);
        slots.setAccessible(true);
        var blank=initial.get(null);
        a.write2(blank);
        b.write2(blank);
        assert blank!=null && a.faces()==blank && slots.get(a)==slots.get(b);
        var reference=new SoftReference<>(frame);
        var faces=new VoxelShape[6];
        var filled=type.getDeclaredField(FULL);
        filled.setAccessible(true);
        var full=(VoxelShape[])filled.get(null);
        assert full!=null && full!=blank;
        a.write2(full);
        b.write2(full);
        Object shared=slots.get(a);
        assert shared==slots.get(b) && a.faces()==full;
        a.write0(reference);
        assert slots.get(a)!=shared && b.model()==null && a.faces()==full;
        a.write0(null);
        assert slots.get(a)==shared;
        a.write1(frame);
        assert slots.get(a)!=shared && b.frame()==null;
        a.write1(null);
        assert slots.get(a)==shared;
        b.write2(blank);
        a.write2(full.clone());
        assert slots.get(a)!=shared && a.faces()!=full;
        a.write2(faces);
        a.write1(frame);
        a.write0(reference);
        assert a.faces()==faces && a.frame()==frame && a.model()==reference;
        assert b.faces()==blank && b.frame()==null && b.model()==null;
        if (System.getProperty("test.occupancy") != null)
            com.cybersicilian.exile_core.client.perf.CheckOccupancy.packed(
                    type, a, b, java.nio.file.Path.of(System.getProperty("test.occupancy")));
        a.write0(null);
        a.write2(blank);
        assert a.frame()==frame && a.faces()==blank;
        a.write1(null);
        assert slots.get(a)==slots.get(b);
        System.out.println("PASS generated class initialization, three reads and writes, shared defaults and isolation");
    }
}
