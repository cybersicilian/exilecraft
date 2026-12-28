import java.util.*;
import java.nio.file.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import static org.objectweb.asm.Opcodes.*;

public class WeaveChairs {
    static final String root="com/mcwfurnitures/kikoz/", chairs=root+"objects/chairs/";
    static final String modern=chairs+"ModernChair";
    static final String voxel="net/minecraft/world/phys/shapes/VoxelShape";
    static IMixinTransformer transformer;
    static ClassNode read(String name,boolean apply)throws Exception{
        try(var in=ClassLoader.getSystemResourceAsStream(name+".class")){
            byte[] raw=Objects.requireNonNull(in,name).readAllBytes();
            String dotted=name.replace('/','.');
            if(apply)raw=transformer.transformClassBytes(dotted,dotted,raw);
            var node=new ClassNode();
            new ClassReader(raw).accept(node,ClassReader.SKIP_DEBUG);
            return node;
        }
    }
    static void write(ClassNode node,String dir)throws Exception{
        var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(w);
        var path=Path.of(dir,node.name+".class");
        Files.createDirectories(path.getParent());
        Files.write(path,w.toByteArray());
    }
    static void registrations()throws Exception{
        var init=read(root+"init/BlockInit",false);
        Map<String,String> types=new HashMap<>();
        for(var method:init.methods)for(var x:method.instructions)
            if(x instanceof TypeInsnNode n && n.getOpcode()==NEW && n.desc.startsWith(chairs))
                assert types.put(method.name,n.desc)==null;
        var rows=new ArrayList<String>();
        for(var m:init.methods)if(m.name.equals("<clinit>"))for(var x:m.instructions)
            if(x instanceof InvokeDynamicInsnNode indy)for(var arg:indy.bsmArgs)
                if(arg instanceof Handle h && types.containsKey(h.getName()))
                    rows.add(types.get(h.getName()).replace('/','.'));
        assert rows.size()==60 && types.size()==60 : List.of(rows.size(),types.size());
        for(String t:Set.copyOf(rows))assert Collections.frequency(rows,t)==20;
        Files.write(Path.of("chairs.txt"),rows);
        System.out.println("PASS BlockInit 60 suppliers, first trio "+rows.subList(0,3));
    }
    static void isolate(String name,boolean on)throws Exception{
        var node=read(chairs+name,on);
        boolean base=node.name.equals(modern);
        node.fields.removeIf(f->!Set.of("SHAPE","SHAPES").contains(f.name));
        assert node.fields.size()==2;
        if(base)node.superName="java/lang/Object";
        node.methods.removeIf(m-> !Set.of("<init>","<clinit>","runCalculation").contains(m.name)
                && !m.name.contains("exile$chairRotation") && (m.access&ACC_SYNTHETIC)==0);
        int redirects=0,writes=0;
        for(var m:node.methods){
            if(m.name.equals("<init>")){
                // Keep both original virtual calls. Drop block state setup and the properties argument.
                var shape=Arrays.stream(m.instructions.toArray()).filter(x->x instanceof FieldInsnNode f && f.name.equals("SHAPE")).findFirst().orElseThrow();
                while(m.instructions.getFirst()!=shape)m.instructions.remove(m.instructions.getFirst());
                var head=new InsnList();
                head.add(new VarInsnNode(ALOAD,0));
                head.add(new MethodInsnNode(INVOKESPECIAL,node.superName,"<init>","()V",false));
                head.add(new VarInsnNode(ALOAD,0));
                m.instructions.insert(head);
                m.desc="()V";
                m.signature=null;
            }
            for(var x:m.instructions.toArray()){
                if(x instanceof FieldInsnNode f && f.name.equals("FACING") && m.name.equals("<clinit>"))
                    m.instructions.remove(x);
                if(!(x instanceof MethodInsnNode c))continue;
                if(c.owner.equals("net/minecraft/world/level/block/Block") && c.name.equals("box"))c.owner="Probe";
                if(m.name.equals("runCalculation")&&c.name.contains("exile$chairRotation"))redirects++;
                if(m.name.equals("runCalculation")&&c.owner.equals("java/util/Map")&&c.name.equals("put")){
                    writes++;
                    m.instructions.set(x,new MethodInsnNode(INVOKESTATIC,"Probe","put","(Ljava/util/Map;Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;",false));
                }
            }
        }
        assert writes==1 && redirects==(on?1:0):List.of(name,on,writes,redirects);
        write(node,on?"on":"off");
    }
    public static void main(String[] args)throws Exception{
        registrations();
        transformer=OfflineMixin.start("chair.json");

        var calc=read(root+"MacawsFurnitures",false);
        calc.fields.clear();
        calc.methods.removeIf(m->!m.name.contains("calculateShapes"));
        assert calc.methods.size()==2;
        for(var m:calc.methods)if(m.name.equals("calculateShapes"))
            m.instructions.insert(new MethodInsnNode(INVOKESTATIC,"Probe","rotation","()V",false));
        write(calc,"input");
        for(String name:List.of("ModernChair","ClassicChair","StripedChair")){
            isolate(name,false);
            isolate(name,true);
        }
        var custom=new ClassNode();
        custom.visit(V21,ACC_PUBLIC,"CustomChair",null,modern,null);
        var ctor=custom.visitMethod(ACC_PUBLIC,"<init>","()V",null,null);
        ctor.visitVarInsn(ALOAD,0);
        ctor.visitMethodInsn(INVOKESPECIAL,modern,"<init>","()V",false);
        ctor.visitInsn(RETURN);
        ctor.visitMaxs(1,1);
        ctor.visitEnd();
        write(custom,"input");
        System.out.println("PASS all three injected call sites and Map.put sites");
    }
}
