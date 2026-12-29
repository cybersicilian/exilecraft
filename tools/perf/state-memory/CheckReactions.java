import com.cybersicilian.exile_core.compat.StateTraitLayout;
import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.lang.management.ManagementFactory;
import java.util.*;
import net.minecraft.world.level.material.PushReaction;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import org.objectweb.asm.util.Textifier;
import org.objectweb.asm.util.TraceMethodVisitor;
import static org.objectweb.asm.Opcodes.*;

/** The reactions-only mode should have no effect on any other state reads. */
public final class CheckReactions extends ClassLoader {
    private static final String MARKER="com.cybersicilian.exile_core.mixin.compat.neoforge.StateTraitsMixin";
    private static final String REACTION="Lnet/minecraft/world/level/material/PushReaction;";
    private static final String FLAG="exilecraft.experiment.stateTraits";
    private static final String PACKED="exile$reaction";

    private static void restore(String key,String value) {
        if (value==null) System.clearProperty(key);
        else System.setProperty(key,value);
    }

    private static ClassNode copy(ClassNode node) {
        var out=new ClassNode();
        node.accept(out);
        return out;
    }

    private static String text(MethodNode method) {
        var trace=new Textifier();
        method.instructions.accept(new TraceMethodVisitor(trace));
        return trace.getText().toString();
    }

    private static void guards(ClassNode original) {
        for (int i=0;i<5;i++) {
            var node=copy(original);
            var field=node.fields.stream().filter(f->f.name.equals("pushReaction")).findFirst().orElseThrow();
            var init=method(node,"<init>");
            switch (i) {
                case 0 -> field.access=ACC_PUBLIC;
                case 1 -> field.desc="Ljava/lang/Object;";
                case 2 -> node.fields.add(new FieldNode(ACC_PRIVATE,PACKED,"B",null,null));
                case 3 -> method(node,"ignitedByLava").name="unknown";
                case 4 -> {
                    for (var op:init.instructions.toArray())
                        if (op instanceof FieldInsnNode f && f.name.equals("liquid") && f.getOpcode()==PUTFIELD)
                            init.instructions.insert(op,new InsnNode(NOP));
                }
            }
            String before=text(init);
            assert !StateTraitLayout.reactions(node);
            assert text(init).equals(before) && node.fields.contains(field);
        }
    }

    private static MethodNode method(ClassNode node,String name) {
        return node.methods.stream().filter(m->m.name.equals(name)).findFirst().orElseThrow();
    }

    static void check(Map<String,ClassNode> nodes, ClassNode original, boolean stack) throws Exception {
        guards(original);
        var trial=copy(original);
        var oldFlag=System.getProperty(FLAG);
        var oldProfile=System.getProperty("exilecraft.compact");
        System.setProperty("exilecraft.compact","true");
        System.setProperty(FLAG,"reactions");
        try {
            var plugin=new CompatMixinPlugin();
            String target=original.name.replace('/','.');
            plugin.postApply(target,trial,MARKER,null);
            var full=copy(original);
            System.setProperty(FLAG,"true");
            plugin.postApply(target,full,MARKER,null);
            CheckTraits.verify(full);
            System.setProperty(FLAG,"unknown");
            var disabled=copy(original);
            plugin.postApply(target,disabled,MARKER,null);
            assert disabled.fields.size()==original.fields.size();
        } finally {
            restore(FLAG,oldFlag);
            restore("exilecraft.compact",oldProfile);
        }
        assert !StateTraitLayout.reactions(trial) && !StateTraitLayout.apply(trial);
        assert trial.fields.size()==original.fields.size()-1;
        assert trial.fields.stream().anyMatch(f->f.name.equals(PACKED) && f.desc.equals("B"));
        assert trial.fields.stream().anyMatch(f->f.name.equals("isAir"));
        var changed=new HashSet<String>();
        for (int i=0;i<trial.methods.size();i++) {
            var m=trial.methods.get(i);
            if (text(m).equals(text(original.methods.get(i)))) continue;
            new Analyzer<>(new BasicVerifier()).analyze(trial.name,m);
            changed.add(m.name);
        }
        assert changed.equals(Set.of("<init>","ignitedByLava","getPistonPushReaction")) : changed;
        var layouts=new HashMap<>(nodes);
        layouts.put(trial.name,trial);
        long size=CheckTraits.size(layouts);
        if (stack) {
            assert size==120 && CheckTraits.size(nodes)==128 : size;
            CheckTraits.checkViewFlag(layouts,size);
            var slots=copy(original);
            assert StateTraitLayout.Slots.apply(slots) && StateTraitLayout.reactions(slots);
            layouts.put(slots.name,slots);
            assert CheckTraits.size(layouts)==112;
            CheckTraits.checkViewFlag(layouts,112);
        }
        run(new CheckReactions().isolate(original),new CheckReactions().isolate(trial));
        System.out.println("PASS reactions only, 5 bypasses, unchanged other methods, bytes="+size);
    }

    public interface Reads {
        boolean ignitedByLava();
        PushReaction getPistonPushReaction();
    }

    public static final class Input {
        public boolean ignitedByLava, liquid;
        public PushReaction pushReaction;
    }
    public static PushReaction override;

    // Use the actual constructor span and both getters. Replace the block callback
    // with a controllable return, leaving its null test and early return in place.
    private Class<?> isolate(ClassNode node) {
        var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        w.visit(V21,ACC_PUBLIC,node.name,null,"java/lang/Object",new String[]{"CheckReactions$Reads"});
        for (var f:node.fields) if (Set.of(PACKED,"ignitedByLava","pushReaction","liquid").contains(f.name))
            w.visitField(ACC_PUBLIC|ACC_FINAL,f.name,f.desc,null,null).visitEnd();
        var body=w.visitMethod(ACC_PUBLIC,"<init>","(LCheckReactions$Input;)V",null,null);
        body.visitCode();
        body.visitVarInsn(ALOAD,0);
        body.visitMethodInsn(INVOKESPECIAL,"java/lang/Object","<init>","()V",false);
        var start=method(node,"<init>").instructions.getFirst();
        while (!(start instanceof FieldInsnNode first && first.getOpcode()==GETFIELD && first.name.equals("ignitedByLava")))
            start=start.getNext();
        for (var op=start.getPrevious().getPrevious();;op=op.getNext()) {
            if (op.getOpcode()<0) continue;
            if (op instanceof VarInsnNode load) body.visitVarInsn(ALOAD,load.var==0?0:1);
            else if (op instanceof FieldInsnNode f && f.getOpcode()==GETFIELD)
                body.visitFieldInsn(GETFIELD,"CheckReactions$Input",f.name,f.desc);
            else op.accept(body);
            if (op instanceof FieldInsnNode f && f.getOpcode()==PUTFIELD
                    && (f.name.equals(PACKED) || f.name.equals("pushReaction"))) break;
        }
        body.visitInsn(RETURN);
        body.visitMaxs(0,0);
        body.visitEnd();
        method(node,"ignitedByLava").accept(w);
        var getter=method(copy(node),"getPistonPushReaction");
        int replaced=0;
        for (var op:getter.instructions.toArray()) {
            if (!(op instanceof MethodInsnNode call) || call.getOpcode()!=INVOKEVIRTUAL) continue;
            if (call.name.equals("asState") || call.name.equals("getBlock")) {
                getter.instructions.insertBefore(call,new InsnNode(POP));
                getter.instructions.set(call,new InsnNode(ACONST_NULL));
            } else if (call.name.equals("getPistonPushReaction")) {
                getter.instructions.insertBefore(call,new InsnNode(POP2));
                getter.instructions.set(call,new FieldInsnNode(GETSTATIC,"CheckReactions","override",REACTION));
            } else throw new AssertionError(call.name);
            replaced++;
        }
        assert replaced==3;
        getter.accept(w);
        w.visitEnd();
        var bytes=w.toByteArray();
        return defineClass(node.name.replace('/','.'),bytes,0,bytes.length);
    }

    private static Reads[] states(Class<?> type) throws Exception {
        var make=type.getConstructor(Input.class);
        var input=new Input();
        assert PushReaction.values().length==5;
        var reactions=Arrays.copyOf(PushReaction.values(),6);
        var states=new Reads[12];
        int i=0;
        for (var value:reactions) for (boolean fire:new boolean[]{false,true}) {
            input.pushReaction=value;
            input.ignitedByLava=fire;
            input.liquid=!fire;
            var state=(Reads)make.newInstance(input);
            states[i++]=state;
            input.pushReaction=null;
            input.ignitedByLava=!fire;
            assert type.getField("liquid").getBoolean(state)!=fire;
            for (var forced:reactions) {
                override=forced;
                assert state.ignitedByLava()==fire;
                assert state.getPistonPushReaction()==(forced==null?value:forced);
            }
        }
        return states;
    }

    private static volatile int sink;
    private static long time(Reads[] rows) {
        var clock=ManagementFactory.getThreadMXBean();
        long before=clock.getCurrentThreadCpuTime();
        int n=0;
        for (int i=0;i<1048576;i++) {
            var row=rows[i%rows.length];
            var reaction=row.getPistonPushReaction();
            if (row.ignitedByLava()) n++;
            if (reaction==PushReaction.PUSH_ONLY) n++;
        }
        sink=n;
        return clock.getCurrentThreadCpuTime()-before;
    }

    private static void run(Class<?> stock,Class<?> patch) throws Exception {
        var rows=new Reads[][]{states(stock),states(patch)};
        assert override==null;
        var times=new long[2][9];
        for (int i=-4;i<9;i++) {
            int j=i&1;
            long a=time(rows[j]);
            int expected=sink;
            long b=time(rows[1-j]);
            assert sink==expected && expected>0;
            if (i>=0) { times[j][i]=a; times[1-j][i]=b; }
        }
        for (var data:times) Arrays.sort(data);
        System.out.printf(Locale.ROOT,"reaction pairs 1048576 stock=%.3f trial=%.3f ms%n",
                times[0][4]/1e6,times[1][4]/1e6);
    }
}
