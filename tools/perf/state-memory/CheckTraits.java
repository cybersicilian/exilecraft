import com.cybersicilian.exile_core.client.perf.StateTraits;
import com.cybersicilian.exile_core.compat.StateTraitLayout;
import net.minecraft.world.level.block.state.BlockBehaviour.StatePredicate;
import java.util.Map;
import net.minecraft.world.level.material.PushReaction;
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
                    if(method.name.equals("<init>")) assert call.name.equals("snapshot") || call.name.equals("packReaction");
                    n++;
                }
            }
        }
        if(n!=16)throw new AssertionError("hooks "+n);
        assert !StateTraitLayout.apply(state);
    }
    // The newer full-face sharing helper has a different write signature.
    // Check published layouts without invoking the checkout's slot execution fixture.
    static void publishedSlots(Map<String,ClassNode> nodes, ClassNode node, String path) throws Exception {
        for (Class<?> type : new Class<?>[]{StateTraitLayout.class, StateTraits.class,
                com.cybersicilian.exile_core.client.perf.StateSlots.class,
                com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin.class}) {
            var source = type.getProtectionDomain().getCodeSource().getLocation().toURI();
            assert java.nio.file.Files.isSameFile(java.nio.file.Path.of(source), java.nio.file.Path.of(path)) : source;
        }
        var sparse = new ClassNode();
        node.accept(sparse);
        var layouts = new java.util.HashMap<>(nodes);
        layouts.put(sparse.name,sparse);
        assert StateTraitLayout.Slots.apply(sparse);
        assert size(layouts)==120;
        assert StateTraitLayout.apply(sparse);
        verify(sparse);
        assert size(layouts)==80;
        System.out.println("PASS published .8 helper origins, slots=120 with traits=80");
    }
    static long[] checks(String[] configs) throws Exception {
        var transformer=OfflineMixin.start(configs.length == 0 ? new String[]{"traits.json"} : configs);
        var nodes = new java.util.HashMap<String,ClassNode>();
        String root="net.minecraft.world.level.block.state.";
        for (String name : new String[]{root+"StateHolder", NAME, root+"BlockState"}) {
            var woven = new ClassNode();
            try (var in = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
                new ClassReader(transformer.transformClassBytes(name,name,in.readAllBytes())).accept(woven,0);
            }
            nodes.put(woven.name,woven);
        }
        var node = nodes.get(NAME.replace('.','/'));
        if (configs.length > 0) {
            for (String field : new String[]{"mfix$model","framedblocks$cache","moreculling$cullingShapesByFace",
                    "theSift$fluidKind","sable$properties","exile$idPlusOne","ferritecore_globalTable"})
                assert nodes.values().stream().anyMatch(n -> n.fields.stream().anyMatch(f -> f.name.equals(field))) : field;
        }
        CheckReactions.check(nodes,node,configs.length > 0);
        String published = System.getProperty("test.published");
        if (published != null) publishedSlots(nodes,node,published);
        else if (configs.length > 0) CheckSlots.check(nodes,node);
        if (configs.length > 0) CheckLighting.check(nodes,node);
        long before = size(nodes);
        if (configs.length > 0) checkViewFlag(nodes, before);
        if(!StateTraitLayout.apply(node))throw new AssertionError("pinned target refused");
        verify(node);
        new CheckAir().check(node, published != null);
        var withReader=original();
        var reader=new MethodNode(ACC_PRIVATE, "readFlag", "()Z", null, null);
        reader.visitVarInsn(ALOAD,0);
        reader.visitFieldInsn(GETFIELD,withReader.name,"isAir","Z");
        reader.visitInsn(IRETURN);
        withReader.methods.add(reader);
        assert StateTraitLayout.apply(withReader);
        assert withReader.fields.stream().anyMatch(f -> f.name.equals("isAir"));
        new TraitCallbacks().check(node);
        long after = size(nodes);
        if (configs.length > 0) checkViewFlag(nodes, after);
        for (String unchanged : new String[]{"canOcclude", "mapColor", "liquid"})
            assert node.fields.stream().anyMatch(field -> field.name.equals(unchanged));
        var events = new java.util.ArrayList<String>();
        for (var m : node.methods) if (m.name.equals("<init>")) for (var op : m.instructions) {
            if (op instanceof FieldInsnNode field && field.getOpcode()==PUTFIELD)
                events.add(field.name);
            if (op instanceof MethodInsnNode call && call.owner.equals("java/util/function/Function")
                    && call.name.equals("apply")) events.add("callback");
        }
        int cursor = -1;
        if (published == null) {
            assert java.util.Collections.frequency(events,"isAir")==1;
            assert events.indexOf("isAir") < events.indexOf("exile$reaction");
        }
        for (String event : new String[]{"liquid", "exile$reaction", "callback", "mapColor", "canOcclude", "exile$traits"}) {
            assert events.indexOf(event) > cursor : events;
            cursor = events.indexOf(event);
        }
        for (String between : new String[]{"liquid", "destroySpeed"}) {
            var broken = original();
            for (var m : broken.methods) for (var op : m.instructions)
                if (op instanceof FieldInsnNode field && field.name.equals(between) && field.getOpcode()==PUTFIELD)
                    m.instructions.insert(field, new InsnNode(NOP));
            assert !StateTraitLayout.apply(broken);
            assert broken.fields.stream().noneMatch(field -> field.name.startsWith("exile$"));
        }
        var changedSource = original();
        for (var m : changedSource.methods) for (var op : m.instructions)
            if (op instanceof FieldInsnNode field && field.name.equals("destroyTime")) field.name="otherSpeed";
        assert !StateTraitLayout.apply(changedSource);
        var altered = original();
        for (var m : altered.methods) for (var op : m.instructions) {
            if (op instanceof FieldInsnNode field && field.name.equals("canOcclude") && field.getOpcode()==PUTFIELD)
                m.instructions.insertBefore(field, new InsnNode(NOP));
        }
        assert !StateTraitLayout.apply(altered);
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
        System.out.println("PASS pinned state, fourteen reads + two writes, original callback order, bypass changed visibility, extra write and intervening operation");
        return new long[]{before,after};
    }
    static final StatePredicate a=(s,w,p)->true, b=(s,w,p)->false, c=(s,w,p)->true, d=(s,w,p)->false, e=(s,w,p)->true;
    static StateTraits sample(StatePredicate a, StatePredicate b, StatePredicate c, StatePredicate d, StatePredicate e) {
        return StateTraits.snapshot(1.0f,true,a,b,c,d,e,null,true,null,false);
    }
    static void identity() {
        var row=sample(a,b,c,d,e);
        assert !StateTraits.needsTool(null) && StateTraits.needsTool(row);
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
    Class<?> layout(String name, Map<String,ClassNode> nodes) throws Exception {
        if (name.equals("java/lang/Object")) return Object.class;
        var node = nodes.get(name);
        var parent = layout(node.superName,nodes);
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
    // FerriteCore's array-map to map-interface rewrite has the same reference width.
    // The per-holder mode flag is the only instance field added by stateViews.
    static void checkViewFlag(Map<String,ClassNode> nodes, long base) throws Exception {
        var holder=nodes.get("net/minecraft/world/level/block/state/StateHolder");
        var flag=new FieldNode(ACC_PRIVATE | ACC_SYNTHETIC,"exile$stateView$direct","Z",null,null);
        holder.fields.add(flag);
        long withFlag=size(nodes);
        holder.fields.remove(flag);
        System.out.println("stateViews layout "+base+" -> "+withFlag);
        var state=nodes.get(NAME.replace('.', '/'));
        boolean full=state.fields.stream().anyMatch(f->f.name.equals("exile$traits"))
                && state.fields.stream().anyMatch(f->f.name.equals("isAir"));
        assert withFlag==base+(full?8:0);
    }
    static long size(Map<String,ClassNode> nodes) throws Exception {
        var model = new CheckTraits().layout("net/minecraft/world/level/block/state/BlockState",nodes);
        return Sizes.size(model.getConstructor().newInstance());
    }
    static void values() throws Exception {
        var row = sample(a,b,c,d,e);
        assert StateTraits.speed(null)==0.0f && StateTraits.speed(row)==1.0f;
        assert !StateTraits.ignited((byte)0) && StateTraits.reaction((byte)0)==null;
        var reactions = java.util.Arrays.copyOf(PushReaction.values(), PushReaction.values().length + 1);
        assert reactions.length == 6;
        for (var reaction : reactions) for (boolean lava : new boolean[]{true,false}) {
            byte flags = StateTraits.packReaction(lava,reaction);
            assert StateTraits.ignited(flags)==lava && StateTraits.reaction(flags)==reaction;
        }
        for (int bits : new int[]{0,0x80000000,0x7fc00002,0x7fc00003,0xff800000,0x7f800000}) {
            float speed = Float.intBitsToFloat(bits);
            var current = StateTraits.snapshot(speed,true,a,b,c,d,e,null,true,null,false);
            assert Float.floatToRawIntBits(StateTraits.speed(current))==bits;
            assert current==StateTraits.snapshot(speed,true,a,b,c,d,e,null,true,null,false);
        }
        assert StateTraits.sound(null)==null && StateTraits.offset(null)==null;
        assert !StateTraits.particles(null) && !StateTraits.replaceable(null);
        assert StateTraits.particles(row);
        assert !StateTraits.replaceable(row);
        var snapshot = java.util.Arrays.stream(StateTraits.class.getMethods())
                .filter(m -> m.getName().equals("snapshot")).findFirst().orElseThrow();
        var arguments = new Object[]{1.0f,true,a,b,c,d,e,null,true,null,false};
        var offset = (net.minecraft.world.level.block.state.BlockBehaviour.OffsetFunction) (state,level,pos) -> null;
        var others = new Object[]{-1.0f,false,b,c,d,e,a,offset,false,null,true};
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
        var sizes = checks(args);
        identity();
        values();
        long stock = sizes[0], shared = sizes[1], row = Sizes.size(sample(a,b,c,d,e));
        assert shared < stock;
        if (args.length > 0) {
            assert stock == 128 && shared == 88 && row == 48 : stock + "/" + shared + "/" + row;
            System.out.printf("Modeled one row per .7 block: %.2f MiB%n",
                    ((stock-shared)*2405090.0 - row*51697)/1048576);
        }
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
