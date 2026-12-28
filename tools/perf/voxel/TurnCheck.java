import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.*;
import java.io.*;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.*;
import voltaic.common.block.voxelshapes.VoxelShapeProvider;

public final class TurnCheck {
    record Input(Direction start,VoxelShape source) {}
    static final List<Input> inputs=new ArrayList<>();
    static volatile Object sink;
    public static VoxelShape box(double x,double y,double z,double x2,double y2,double z2){
        return Shapes.box(x/16,y/16,z/16,x2/16,y2/16,z2/16);
    }
    public static VoxelShapeProvider createDirectional(Direction start,VoxelShape shape){
        inputs.add(new Input(start,shape));
        return VoxelShapeProvider.createDirectional(start,shape);
    }
    static int tests=0;
    static final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    static final DataOutputStream boxes = new DataOutputStream(bytes);
    static void check(VoxelShape shape,Direction from) throws IOException {
        var result=VoxelShapeProvider.createShapes(shape,from);
        assert result.length==6;
        for(Direction to:Direction.values()){
            var actual=result[to.ordinal()];
            if (!to.getAxis().isHorizontal()) {assert actual==null; continue;}
            var expected=VoxelShapeProvider.rotateShape(from,to,shape);
            assert (expected==shape)==(actual==shape);
            assert expected.getClass()==actual.getClass();
            assert expected.isEmpty()==actual.isEmpty();
            assert expected.toAabbs().equals(actual.toAabbs());
            if (!actual.isEmpty()) assert expected.bounds().equals(actual.bounds());
            for(Direction.Axis a:Direction.Axis.values()){
                assert Double.compare(expected.min(a),actual.min(a))==0;
                assert Double.compare(expected.max(a),actual.max(a))==0;
            }
            assert !Shapes.joinIsNotEmpty(expected,actual,BooleanOp.NOT_SAME);
            boxes.writeUTF(actual.getClass().getName());
            var list = actual.toAabbs();
            boxes.writeInt(list.size());
            for (var box : list) {
                boxes.writeDouble(box.minX); boxes.writeDouble(box.minY); boxes.writeDouble(box.minZ);
                boxes.writeDouble(box.maxX); boxes.writeDouble(box.maxY); boxes.writeDouble(box.maxZ);
            }
            tests++;
        }
    }
    static void run(){
        for(var in:inputs) sink=VoxelShapeProvider.createShapes(in.source,in.start);
    }
    public static void main(String[] args) throws Exception {
        Class.forName("electrodynamics.common.block.voxelshapes.ElectrodynamicsVoxelShapes");
        Class.forName("nuclearscience.common.block.voxelshapes.NuclearScienceVoxelShapes");
        System.out.println("inputs="+inputs.size()+" "+inputs.stream().collect(java.util.stream.Collectors.groupingBy(x->x.source.getClass().getSimpleName(),java.util.stream.Collectors.counting())));
        for(var in:inputs)check(in.source,in.start);
        for(var d:Direction.values()) for(var s:List.of(Shapes.empty(),Shapes.block(),
             Shapes.box(-0.2222,0.0456,0.823,0.73,0.8,1.113),Shapes.or(box(2,5,0,6,9,10),box(-1,0,1,8,11,4)))) check(s,d);
        var dirs=VoxelShapeProvider.HORIZONTAL_DIRECTIONS;
        var keep=dirs[2];
        try {
            dirs[2]=Direction.SOUTH;
            assert VoxelShapeProvider.createShapes(Shapes.block(),Direction.EAST)[keep.ordinal()]==null;
        } finally {dirs[2]=keep;}
        assert inputs.size()==39 && tests==252;
        try (var capture = new FileOutputStream(args[0]+".boxes")) { bytes.writeTo(capture); }
        System.out.println("PASS checks="+tests);
        var bean=(ThreadMXBean)ManagementFactory.getThreadMXBean();
        for(int i=0;i<Integer.getInteger("passes",1);i++){
            long b=bean.getCurrentThreadAllocatedBytes(),t=System.nanoTime();
            run();
            long ns=System.nanoTime()-t,alloc=bean.getCurrentThreadAllocatedBytes()-b;
            System.out.printf("%s %.3f MiB %.3f ms%n",args[0],alloc/1048576.,ns/1e6);
        }
    }
}
