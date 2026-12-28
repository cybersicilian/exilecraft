package net.minecraft.world.phys.shapes;
import java.io.*;
import net.minecraft.core.Direction;

public final class ShapeTrace {
    public static void write(VoxelShape s,DataOutputStream out)throws IOException{
        out.writeUTF(s.getClass().getName());
        for(var d: Direction.Axis.values()){
            var list=s.getCoords(d);
            out.writeInt(list.size());
            for(int j=0;j<list.size();j++)out.writeLong(Double.doubleToRawLongBits(list.getDouble(j)));
        }
        var boxes=s.toAabbs();
        out.writeInt(boxes.size());
        for(var b:boxes){
            out.writeDouble(b.minX);out.writeDouble(b.minY);out.writeDouble(b.minZ);
            out.writeDouble(b.maxX);out.writeDouble(b.maxY);out.writeDouble(b.maxZ);
        }
    }
}
