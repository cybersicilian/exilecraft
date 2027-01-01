package com.cybersicilian.exile_core.ui.client.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.PanelShape;
import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SinglePlateTest {
    private static PanelShape shape(int joins,boolean primary) {
        return new PanelShape(0,1,0,Direction.SOUTH,List.of(BlockPos.ZERO),joins,Role.FRAME,primary);
    }

    @Test void onlyTheSingleFittedOperatorUsesTheTallDrawing() {
        int h=PlateFrame.height(shape(0,true));
        assertEquals(PlateFrame.W*PanelWall.SINGLE_HALF_HEIGHT/MachinePlates.HALF_W,h,.5);
        assertTrue(PanelWall.SINGLE_HALF_HEIGHT>=.45f);
        assertEquals(PlateFrame.H,PlateFrame.height(null));
        assertEquals(PlateFrame.H,PlateFrame.height(shape(PanelShape.BOTTOM,true)));
        assertEquals(PlateFrame.H,PlateFrame.height(shape(0,false)));
        assertEquals(h-PlateFrame.H-BatchReadout.HEIGHT,RackLayout.Bay.TALL.height()-RackLayout.Bay.PLATE.height());
        assertTrue(RackLayout.Bay.TALL.plate());
        assertFalse(RackLayout.Bay.SCREEN.plate());
    }

    @Test void tabAndLowerRailAgreeWithTheServerOnEveryFace() {
        for(var side:Direction.Plane.HORIZONTAL) {
            var plate=new MachinePlates.Plate(BlockPos.ZERO,side,Era.FOUNDRY,List.of());
            var eye=Vec3.ZERO.relative(side,2).add(0,.22,0).relative(side.getClockWise(),.28);
            var local=PanelWall.plateSpace(PanelWall.localEye(eye,side),true);
            for(int y:new int[]{1,31,PlateFrame.TALL-31,PlateFrame.TALL-1}) {
                double depth=.06;
                double dy=PanelWall.SINGLE_HALF_HEIGHT*(1-2.*y/PlateFrame.TALL);
                var point=Vec3.ZERO.relative(side,.502+PanelWall.RISE+depth).add(0,dy,0);
                var ray=PanelWall.plateSpace(point.subtract(eye).normalize(),true);
                var aim=plate.aim(local,ray,depth).orElseThrow();
                assertEquals(.5,aim.u(),1e-5);
                assertEquals(y,aim.v()*PlateFrame.TALL,1e-4);
                assertTrue(plate.aimedAtCabinet(local,ray));
            }
            for(double dy:new double[]{-.47,.47}) {
                var outside=PanelWall.plateSpace(Vec3.ZERO.relative(side,2).add(0,dy,0),true);
                var ray=Vec3.ZERO.relative(side,-1);
                assertTrue(plate.aim(outside,ray,.06).isEmpty());
                assertFalse(plate.aimedAtCabinet(outside,ray));
            }
        }
    }

    @Test void expansionPreservesEdgesAndInspectionTargets() {
        var a=new FaceLayout.Pocket(new Area(12,58,500,123),FaceLayout.Style.APERTURE,"work","",false,"cycle");
        var b=new FaceLayout.Pocket(new Area(12,181,500,120),FaceLayout.Style.ROUND,"gauge.0","",false,"power");
        var face=new FaceLayout(List.of(a,b),Set.of());
        assertSame(face,face.expand(0));
        int extra=PlateFrame.TALL-PlateFrame.H;
        var list=face.expand(extra).pockets();
        assertEquals(58+BatchReadout.HEIGHT,list.getFirst().box().y());
        assertEquals(list.getFirst().box().bottom(),list.getLast().box().y());
        assertEquals(301+extra,list.getLast().box().bottom());
        assertEquals(b.inspect(),list.getLast().inspect());
    }
}
