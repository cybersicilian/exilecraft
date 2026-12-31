package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.form.client.BlockFaceGrid.Vertex;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.IQuadTransformer;

/** Run with the built mod on the NeoForge dev classpath. Does not launch Minecraft. */
public final class FrameGeometryChecks {
    private static Vertex at(double x, double z) {
        return new Vertex(x, .5, z, (float) x, (float) z);
    }

    private static void close(double a, double b) {
        if (Math.abs(a-b)>1e-6 || !Double.isFinite(a+b)) throw new AssertionError(a+" vs "+b);
    }

    private static List<Vertex> cut(FaceOpenings cuts, BlockPos cell) {
        int x = cell.getX(), z = cell.getZ();
        var out = new ArrayList<Vertex>();
        cuts.fit(cell, at(x,z), at(x+1,z), at(x+1,z+1), at(x,z+1),
                (i,j,k,a,b,c,d) -> out.addAll(List.of(a,b,c,d)));
        return out;
    }

    private static double area(List<Vertex> corners) {
        double sum = 0;
        for (int i = 0; i < corners.size(); i++) {
            var a = corners.get(i);
            var b = corners.get(i % 4 == 3 ? i-3 : i+1);
            sum += a.x()*b.z() - a.z()*b.x();
        }
        return .5*sum;
    }

    private static void checkOpenings() {
        var origin = new BlockPos(-9,0,13);
        for (Direction face : Direction.Plane.HORIZONTAL) for (Role role : Role.values()) {
            var cuts = new FaceOpenings();
            cuts.add(origin,face,role);
            if (cuts.empty() != (role == Role.FRAME)) throw new AssertionError(role);
            var outer = cut(cuts,origin.relative(face));
            double depth = FaceOpenings.depth(role);
            close(area(outer),1-depth);
            for (Vertex p : outer) {
                close(p.u(),p.x());
                close(p.v(),p.z());
                double along = (p.x()-origin.getX()-.5)*face.getStepX()
                        +(p.z()-origin.getZ()-.5)*face.getStepZ()-.5;
                if (along < depth-1e-6 || along>1+1e-6) throw new AssertionError(p);
            }
            close(area(cut(cuts,origin)),role==Role.FRAME ? 1 : 63.0/64);
            close(area(cut(cuts,origin.above())),1);
            close(area(cut(cuts,origin.relative(face,2))),1);
            for (int i=0; i<4; i++) for (var p : outer)
                if (!p.equals(p.turn(i).turn(-i))) throw new AssertionError("rotation");
        }
        var corner = new FaceOpenings();
        corner.add(origin.north(),Direction.SOUTH,Role.PANEL);
        corner.add(origin.west(),Direction.EAST,Role.CRANK);
        var remainder = cut(corner,origin);
        close(area(remainder),(1-2.5/16)*(1-5.5/16));
        // The edge in the swept space disappears. The far edge keeps its exact UVs.
        var behind = List.of(at(0,0),at(1,0),at(1,.025),at(0,.025));
        if (!BlockFaceGrid.clip(behind,2,.125,true).isEmpty()) throw new AssertionError();
        var tri = BlockFaceGrid.clip(List.of(at(0,0),at(1,0),at(0,1)),0,.25,true);
        if (tri.size()!=3) throw new AssertionError(tri);
        for (Vertex p:tri) { close(p.u(),p.x()); close(p.v(),p.z()); }
    }

    private static void checkJoints() {
        for (int mask=0; mask<64; mask++) for (var side:Direction.values()) {
            int stride=IQuadTransformer.STRIDE;
            int[] strip=new int[4*stride];
            int[] web=new int[4*stride];
            boolean high=side.getAxisDirection()==Direction.AxisDirection.POSITIVE;
            int offset=side.getAxis().ordinal()+IQuadTransformer.POSITION;
            for (int k=0;k<4;k++) {
                for (int j=0; j<3; j++) strip[k*stride+j]=web[k*stride+j]=Float.floatToRawIntBits(.5f);
                strip[k*stride+offset]=Float.floatToRawIntBits(high?.875f:.125f);
                if (k<2) web[k*stride+offset]=strip[k*stride+offset];
            }
            boolean connected=(mask&(1<<side.get3DDataValue()))!=0;
            if (JoinedFrames.stretch(strip,mask)==connected || !JoinedFrames.stretch(web,mask))
                throw new AssertionError(mask+" "+side);
            close(Float.intBitsToFloat(web[offset]),connected?(high?1:0):(high?.875:.125));
            close(Float.intBitsToFloat(web[3*stride+offset]),.5);
        }
    }

    public static void main(String[] args) {
        checkOpenings();
        checkJoints();
        System.out.println("Checked all 64 frame masks on six sides, all horizontal roles, rotations, corner and UV clipping.");
    }
}
