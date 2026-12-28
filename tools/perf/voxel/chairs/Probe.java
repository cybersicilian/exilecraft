import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.lang.reflect.*;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.*;

public final class Probe {
    static int rotations,writes;
    static boolean capture;
    static final VoxelShape[] results=new VoxelShape[600];
    static final Direction[] directions=new Direction[600];
    static final Object[] targets=new Object[600];
    public static VoxelShape box(double x,double y,double z,double x1,double y1,double z1){
        return Shapes.box(x/16,y/16,z/16,x1/16,y1/16,z1/16);
    }
    public static void rotation(){rotations++;}
    public static Object put(Map<Object,Object> target,Object key,Object value){
        if(capture){
            results[writes]=(VoxelShape)value;
            targets[writes]=target;
            directions[writes]=(Direction)key;
            writes++;
        }
        return target.put(key,value);
    }
    public static void main(String[] args)throws Exception{
        boolean on=args[0].equals("on");
        var ids=Files.readAllLines(Path.of("chairs.txt"));
        var constructors=new ArrayList<Constructor<?>>();
        var maps=new IdentityHashMap<Object,String>();
        for(var id:ids){
            var cl=Class.forName(id);
            constructors.add(cl.getConstructor());
            var f=cl.getDeclaredField("SHAPES");f.setAccessible(true);maps.put(f.get(null),id);
        }
        assert maps.size()==3;
        var bean=ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        capture=true;
        long bytes=bean.getCurrentThreadAllocatedBytes(),cpu=bean.getCurrentThreadCpuTime();
        for(var c:constructors)c.newInstance();
        cpu=bean.getCurrentThreadCpuTime()-cpu;
        bytes=bean.getCurrentThreadAllocatedBytes()-bytes;
        capture=false;
        System.out.println(args[0]+" rotations="+rotations+" writes="+writes+" bytes="+bytes+" cpu_ns="+cpu);
        assert writes==600;
        int expected=18+6*ids.indexOf("com.mcwfurnitures.kikoz.objects.chairs.ModernChair");
        assert rotations==(on?expected:600):List.of(rotations,expected);
        try(var out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(args[0]+".trace"))))){
            var keys=Direction.values();
            for(int i=0;i<writes;i++){
                assert directions[i]==keys[i%6];
                out.writeUTF(maps.get(targets[i]));
                out.writeUTF(directions[i].name());
                ShapeTrace.write(results[i],out);
            }
        }
        int before=rotations;
        Class.forName("CustomChair").getConstructor().newInstance();
        assert rotations-before==6;
        var test=constructors.get(0).newInstance();
        var apply=test.getClass().getDeclaredMethod("runCalculation",VoxelShape.class);
        apply.setAccessible(true);
        var alt=Shapes.or(box(2,0,3,11,8,8),box(4,6,4,9,15,15));
        assert alt.getClass()==ArrayVoxelShape.class;
        before=rotations;
        apply.invoke(test,alt);apply.invoke(test,alt);
        assert rotations-before==12;
        before=rotations;
        for(var c:constructors.subList(0,3))c.newInstance();
        assert rotations-before==(on?0:30);
        for(var map:maps.keySet())assert ((Map<?,?>)map).size()==6;
        System.out.println("PASS subclass, foreign source and restoration "+args[0]);
    }
}
