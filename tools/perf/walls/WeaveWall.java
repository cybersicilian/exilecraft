import java.nio.file.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

class WeaveWall {
    static final String block = "net/minecraft/world/level/block/";
    static final String wall = block+"WallBlock";
    static final String cache = "com/cybersicilian/exile_core/client/perf/WallShapes";
    static final SimpleRemapper names = new SimpleRemapper(Map.of(wall,"Fixture",block+"Block","Base",
            block+"state/BlockState","State",block+"state/StateDefinition","Definition",cache,"Cache"));
    static byte[] read(String name) throws Exception {
        try(var in = ClassLoader.getSystemResourceAsStream(name+".class")) { return in.readAllBytes(); }
    }
    static ClassNode remap(byte[] bytes) {
        var type = new ClassNode();
        new ClassReader(bytes).accept(new ClassRemapper(type,names),0);
        return type;
    }
    static void emit(ClassNode n) throws Exception {
        var cw = new ClassWriter(0);
        n.accept(cw);
        Files.write(Path.of("woven",n.name+".class"),cw.toByteArray());
    }
    public static void main(String[] args) throws Exception {
        boolean active = args[0].equals("on");
        String[] configs = active ? new String[]{"lithium-shapes.json","access.json","grid.json","modern.json","wall.json"} :
                new String[]{"lithium-shapes.json","access.json","grid.json","modern.json"};
        var t=OfflineMixin.start(configs);
        LithiumShapes.weave(t);
        for(String simple:List.of("DiscreteVoxelShape","ArrayVoxelShape","BitSetDiscreteVoxelShape")) {
            String name="net/minecraft/world/phys/shapes/"+simple, dotted=name.replace('/','.');
            byte[] bytes=t.transformClassBytes(dotted,dotted,read(name));
            var n=new ClassNode();
            new ClassReader(bytes).accept(n,0);
            if(simple.equals("BitSetDiscreteVoxelShape")) {
                assert n.interfaces.stream().anyMatch(x->x.endsWith("/BitSetDVSAccess"));
                assert n.methods.stream().anyMatch(x->x.name.contains("exile$join"));
            }
            Path file=Path.of("input",name+".class");
            Files.createDirectories(file.getParent());
            Files.write(file,bytes);
        }
        String id=wall.replace('/','.');
        var host=remap(t.transformClassBytes(id,id,read(wall)));
        var shell=remap(read("Fixture"));
        shell.methods.removeIf(m->m.name.equals("makeShapes"));
        for(var f:host.fields) if(f.name.contains("CACHE_BY_SHAPE_VALS")) {
            assert f.desc.equals("Ljava/util/Map;") && f.name.equals("CACHE_BY_SHAPE_VALS");
        }
        for(var m:host.methods) {
            if(m.name.equals("makeShapes")) {
                m.access=ACC_PUBLIC;
                var calls=new ArrayList<String>();
                for(var inst:m.instructions) if(inst instanceof MethodInsnNode call) calls.add(call.name);
                String list=calls.toString();
                assert list.contains("useCachedShapeMap") && list.contains("storeCachedShapesByProperty"):list;
                assert list.contains("exile$wallLookup")==active && list.contains("exile$wallCapture")==active:list;
                if(active)assert list.indexOf("useCachedShapeMap")<list.indexOf("exile$wallLookup")
                        && list.indexOf("exile$wallLookup")<list.indexOf("box");
                System.out.println("PASS makeShapes weave ModernFix and cache="+active);
            } else if(!m.name.equals("applyWallShape")&&!m.name.contains("exile$wall")&&
                    !m.name.contains("useCachedShapeMap")&&!m.name.contains("storeCachedShapesByProperty"))continue;
            shell.methods.add(m);
        }
        emit(shell);
        emit(remap(read(cache)));
    }
}
