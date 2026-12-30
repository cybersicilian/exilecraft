import com.cybersicilian.exile_core.client.perf.StateTraits;
import com.cybersicilian.exile_core.client.perf.StateTraits.Lit;
import com.cybersicilian.exile_core.compat.StateTraitLayout;
import java.lang.management.ManagementFactory;
import java.util.*;
import net.minecraft.world.level.material.PushReaction;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Validate the combined layout, then execute the transformed writes without starting a game. */
public class CheckLighting extends ClassLoader {
    private static final String FIELD="exile$lit";
    private static final String LIT=Type.getDescriptor(Lit.class);
    private static final String SIFT="$theSift$ichorLight";
    private static ClassNode copy(ClassNode base) {
        var out=new ClassNode();
        base.accept(out);
        return out;
    }

    static void check(Map<String,ClassNode> nodes, ClassNode base) throws Exception {
        assert !StateTraitLayout.lighting(CheckTraits.original());
        for (int i=0;i<5;i++) {
            var broken=copy(base);
            var hook=broken.methods.stream().filter(m->m.name.endsWith(SIFT)).findFirst().orElseThrow();
            switch (i) {
                case 0 -> broken.fields.stream().filter(f->f.name.equals("liquid")).findFirst().orElseThrow().access=ACC_PUBLIC;
                case 1 -> hook.instructions.insert(new FieldInsnNode(PUTFIELD,base.name,"lightEmission","I"));
                case 2 -> { for (var op:hook.instructions) if (op instanceof IntInsnNode push) push.operand=14; }
                case 3 -> broken.methods.remove(hook);
                case 4 -> broken.methods.getFirst().instructions.insert(new FieldInsnNode(GETFIELD,base.name,"liquid","Z"));
            }
            assert !StateTraitLayout.lighting(broken);
            assert broken.fields.size()==base.fields.size() && broken.fields.stream().anyMatch(f->f.name.equals("destroySpeed"));
        }
        for (boolean slots:new boolean[]{false,true}) {
            var state=copy(base);
            if (slots) assert StateTraitLayout.Slots.apply(state);
            assert StateTraitLayout.lighting(state);
            assert !StateTraitLayout.lighting(state);
            CheckTraits.verify(state);
            var removed=Set.of("lightEmission","useShapeForLightOcclusion","liquid","exile$reaction","exile$traits");
            assert state.fields.stream().noneMatch(f->removed.contains(f.name));
            for (var m:state.methods) for (var op:m.instructions) {
                if (!(op instanceof FieldInsnNode f) || !f.owner.equals(base.name)) continue;
                assert !removed.contains(f.name);
                if (FIELD.equals(f.name) && f.getOpcode()==PUTFIELD) assert m.name.equals("<init>");
            }
            var layouts=new HashMap<>(nodes);
            layouts.put(state.name,state);
            long bytes=CheckTraits.size(layouts);
            System.out.println("lighting slots="+slots+" bytes="+bytes);
            boolean published = System.getProperty("test.published") != null;
            new CheckAir().check(state, published);
            assert bytes==(slots?80:88)-(published?8:0);
            var holder=copy(nodes.get("net/minecraft/world/level/block/state/StateHolder"));
            holder.fields.add(new FieldNode(ACC_PRIVATE|ACC_SYNTHETIC,"exile$stateView$direct","Z",null,null));
            layouts.put(holder.name,holder);
            assert CheckTraits.size(layouts)==bytes+(published?8:0);
            new CheckLighting().exercise(state);
        }
    }

    private void exercise(ClassNode state) throws Exception {
        var out=new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        out.visit(V21,ACC_PUBLIC,state.name,null,"java/lang/Object",null);
        out.visitField(ACC_PUBLIC|ACC_FINAL,FIELD,LIT,null,null).visitEnd();
        out.visitField(ACC_PUBLIC,"theSift$fluidKind","B",null,null).visitEnd();

        // Keep the transformed Sift branches, replacing only its external test with a boolean input.
        var hook=state.methods.stream().filter(m->m.name.endsWith(SIFT)).findFirst().orElseThrow();
        String desc="(ZLjava/lang/Object;)"+LIT;
        var hv=out.visitMethod(ACC_PRIVATE,hook.name,desc,null,null);
        hv.visitCode();
        for (var op:hook.instructions) {
            if (op instanceof FrameNode || op instanceof LineNumberNode || op.getOpcode()==CHECKCAST) continue;
            if (op instanceof MethodInsnNode call && call.name.equals("isIchorlogged")) {
                hv.visitInsn(POP);
                hv.visitVarInsn(ILOAD,1);
            } else op.accept(hv);
        }
        hv.visitMaxs(0,0);
        hv.visitEnd();

        var ctor=state.methods.stream().filter(m->m.name.equals("<init>")).findFirst().orElseThrow();
        var mv=out.visitMethod(ACC_PUBLIC,"<init>","(IZZB"+Type.getDescriptor(StateTraits.class)
                +"ZLjava/lang/Object;["+LIT+")V",null,null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD,0);
        mv.visitMethodInsn(INVOKESPECIAL,"java/lang/Object","<init>","()V",false);
        var names=List.of("light","shape","liquid","reaction","late");
        int index=0;
        for (var op:ctor.instructions) {
            if (!(op instanceof FieldInsnNode f) || !f.name.equals(FIELD) || f.getOpcode()!=PUTFIELD) continue;
            mv.visitVarInsn(ALOAD,8);
            mv.visitInsn(ICONST_0+index);
            mv.visitVarInsn(ALOAD,0);
            mv.visitFieldInsn(GETFIELD,state.name,FIELD,LIT);
            mv.visitInsn(AASTORE);
            mv.visitVarInsn(ALOAD,0);
            if (index<5) {
                mv.visitVarInsn(index==4?ALOAD:ILOAD,index+1);
                assert ((MethodInsnNode) op.getPrevious()).name.equals(names.get(index));
                var first=op;
                for (int i=0;i<4;i++) first=first.getPrevious();
                for (var p=first;p!=op;p=p.getNext()) p.accept(mv);
            } else {
                mv.visitVarInsn(ILOAD,6);
                mv.visitVarInsn(ALOAD,7);
                var load=op.getPrevious().getPrevious();
                assert ((MethodInsnNode) load.getPrevious()).name.equals(hook.name);
                mv.visitMethodInsn(INVOKESPECIAL,state.name,hook.name,desc,false);
                load.accept(mv);
                op.getPrevious().accept(mv);
            }
            op.accept(mv);
            index++;
        }
        assert index==6;
        mv.visitInsn(RETURN);
        mv.visitMaxs(0,0);
        mv.visitEnd();
        out.visitEnd();
        var bytes=out.toByteArray();
        var type=defineClass(null,bytes,0,bytes.length);
        var construct=type.getConstructors()[0];
        var field=type.getField(FIELD);
        var fluid=type.getField("theSift$fluidKind");
        var traits=CheckTraits.sample(null,null,null,null,null);
        assert Sizes.size(Lit.late(traits,Lit.light(0,null)))==24;
        var reactions=new ArrayList<>(Arrays.asList(PushReaction.values()));
        reactions.add(null);
        int count=0;
        for (int emission:new int[]{Integer.MIN_VALUE,-1,0,11,12,15,16,Integer.MAX_VALUE})
            for (var reaction:reactions) for (int bits=0;bits<32;bits++) {
                boolean shape=(bits&1)!=0,liquid=(bits&2)!=0,fire=(bits&4)!=0,ichor=(bits&8)!=0,empty=(bits&16)!=0;
                var seen=new Lit[6];
                byte flags=StateTraits.packReaction(fire,reaction);
                var result=construct.newInstance(emission,shape,liquid,flags,traits,ichor,empty?null:this,seen);
                for (int i=0;i<seen.length;i++) {
                    assert Lit.light(seen[i])==(i>0?emission:0);
                    assert Lit.shape(seen[i])==(i>=2 && shape);
                    assert Lit.liquid(seen[i])==(i>=3 && liquid);
                    assert Lit.reaction(seen[i])==(i>=4?flags:0);
                    assert Lit.late(seen[i])==(i>=5?traits:null);
                }
                var row=(Lit) field.get(result);
                assert Lit.light(row)==(ichor&&!empty?Math.max(emission,12):emission);
                assert Lit.shape(row)==shape && Lit.liquid(row)==liquid && Lit.late(row)==traits;
                assert StateTraits.reaction(Lit.reaction(row))==reaction && StateTraits.ignited(Lit.reaction(row))==fire;
                assert fluid.getByte(result)==(empty?1:0);
                count++;
            }
        System.out.println("PASS lighting stages, full-range emission and Sift branches "+count);
    }

    // Match the full and lighting instance sizes. No game classes or maps on the timed path.
    private static class Padding { long a,b,c,d,e,f,g,h; }
    private static final class Plain extends Padding {
        final int light;
        final boolean shape,liquid;
        final byte reaction;
        final StateTraits traits;
        Plain(int light,boolean shape,boolean liquid,byte reaction,StateTraits traits) {
            this.light=light;
            this.shape=shape;
            this.liquid=liquid;
            this.reaction=reaction;
            this.traits=traits;
        }
    }
    private static final class Packed extends Padding {
        boolean isAir;
        final Lit row;
        Packed(Lit row) { this.row=row; }
    }
    private static final Plain[] plain=new Plain[8192];
    private static final Packed[] packed=new Packed[plain.length];
    private static int reads(boolean shared,boolean onlyLight) {
        int sum=0;
        for (int i=0;i<1048576;i++) {
            int j=(i*317)&(plain.length-1);
            if (shared) {
                var row=packed[j].row;
                sum+=Lit.light(row);
                if (!onlyLight) sum+=Lit.reaction(row)+(Lit.liquid(row)?2:0)+(Lit.shape(row)?4:0)
                        +(StateTraits.needsTool(Lit.late(row))?1:0);
            } else {
                var p=plain[j];
                sum+=p.light;
                if (!onlyLight) sum+=p.reaction+(p.liquid?2:0)+(p.shape?4:0)+(StateTraits.needsTool(p.traits)?1:0);
            }
        }
        return sum;
    }
    public static void main(String[] args) {
        if (!CheckLighting.class.desiredAssertionStatus()) throw new AssertionError();
        var traits=CheckTraits.sample(null,null,null,null,null);
        var other=CheckTraits.sample(CheckTraits.a,null,null,null,null);
        var first=Lit.late(traits,Lit.light(0,null));
        var collision=Lit.late(other,Lit.light(0,null));
        assert first!=collision && first.traits()==traits && collision.traits()==other;
        assert Lit.light(16,first).emission()==16 && first.emission()==0;
        for (int variants:new int[]{1,2,4,8,16,32,64}) {
            var rows=new IdentityHashMap<Lit,Boolean>();
            for (int i=0;i<plain.length;i++) {
                int k=i%variants;
                var p=plain[i]=new Plain(k&15,(k&16)!=0,(k&32)!=0,(byte)3,traits);
                var row=Lit.late(traits,Lit.reaction(p.reaction,Lit.liquid(p.liquid,Lit.shape(p.shape,Lit.light(p.light,null)))));
                packed[i]=new Packed(row);
                rows.put(row,true);
            }
            System.out.println("lighting variants="+variants+" rows="+rows.size()+" of "+plain.length);
            assert rows.size()==variants;
        }
        assert Sizes.size(plain[0])==88 && Sizes.size(packed[0])==88;
        System.out.println("lighting repeated grid");
        for (boolean onlyLight:new boolean[]{true,false}) time(onlyLight);
        // 128 blocks of 64 states each, switching snapshots between blocks and repeating four lights.
        var live=new IdentityHashMap<Lit,Boolean>();
        for (int i=0;i<plain.length;i++) {
            var snapshot=CheckTraits.sample((i&64)==0?CheckTraits.a:null,null,null,null,null);
            var p=plain[i]=new Plain(i&3,(i&128)!=0,(i&256)!=0,(byte)((i>>>6)%12),snapshot);
            var row=Lit.late(snapshot,Lit.reaction(p.reaction,Lit.liquid(p.liquid,Lit.shape(p.shape,Lit.light(p.light,null)))));
            packed[i]=new Packed(row);
            live.put(row,true);
        }
        assert live.size()==512;
        System.out.println("lighting block groups rows="+live.size()+" of "+plain.length);
        for (boolean onlyLight:new boolean[]{true,false}) time(onlyLight);
    }
    private static void time(boolean onlyLight) {
        int expected=reads(false,onlyLight);
        var timer=ManagementFactory.getThreadMXBean();
        long[][] samples=new long[2][9];
        for (int n=-6;n<9;n++) for (int trial=0;trial<2;trial++) {
            int which=(n+trial)&1;
            long start=timer.getCurrentThreadCpuTime();
            int result=reads(which==1,onlyLight);
            long cpu=timer.getCurrentThreadCpuTime()-start;
            assert result==expected && cpu>0;
            if (n>=0) samples[which][n]=cpu;
        }
        for (var times:samples) Arrays.sort(times);
        System.out.printf(Locale.ROOT,"lighting %s 1M synthetic groups median CPU full=%.3f ms lighting=%.3f ms%n",
                onlyLight?"emission":"mixed",samples[0][4]/1e6,samples[1][4]/1e6);
    }
}
