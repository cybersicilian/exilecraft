package com.cybersicilian.exile_core.multiblock.panel;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static com.cybersicilian.exile_core.multiblock.panel.PanelShape.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class PanelShapeTest {
    private static BlockPos local(Direction face,int x,int y) {
        return BlockPos.ZERO.relative(face.getCounterClockWise(),x).above(y);
    }

    @Test void neighboursHaveReciprocalSeamsAndOpenCorners() {
        for (var face:Direction.Plane.HORIZONTAL) {
            var positions=new HashMap<BlockPos,Direction>();
            for(int y=0;y<3;y++) for(int x=-1;x<2;x++)
                if(x!=0 || y!=1) positions.put(local(face,x,y),face);
            var ring=PanelWall.arrange(positions);
            assertEquals(8,ring.size());
            assertEquals(1,ring.stream().filter(PanelWall.Tile::operator).count());
            for(var tile:ring) {
                assertEquals(2,Integer.bitCount(tile.shape().joins()));
                assertEquals(0,tile.shape().joins()&0xf0,"covered a missing block");
            }
            positions.put(local(face,0,1),face);
            var filled=PanelWall.arrange(positions);
            assertEquals(9,filled.size());
            assertTrue(filled.stream().anyMatch(t->t.shape().joins()==255));
            assertEquals(16,filled.stream().mapToInt(t->Integer.bitCount(t.shape().joins()&0xf0)).sum());
            var corner=PanelWall.active(filled,local(face,1,0),face);
            assertNotNull(corner);
            assertEquals(LEFT|TOP|TOP_LEFT,corner.shape().joins());
            assertNull(PanelWall.active(filled,local(face,0,2),face));
        }
    }

    @Test void rotatingAnLOrAddingAnotherSideKeepsItsAnchorAndFrontPanel() {
        var face=Direction.SOUTH;
        for(int turn=0;turn<4;turn++,face=face.getClockWise()) {
            var corner=local(face,-2,1);
            var top=corner.above();
            var positions=List.of(corner,top,local(face,-1,2),local(face,2,1));
            var front=new HashMap<BlockPos,Direction>();
            for(var p:positions) front.put(p,face);
            var side=face.getClockWise();
            var attachment=new Fitting(local(face,2,2),face,Role.RECEIVER);
            var whole=PanelShape.arrange(List.of(Map.of(corner,side),front),List.of(attachment),turn);
            var mounted=PanelWall.active(whole,positions.get(2),face);
            assertNotNull(mounted);
            var shape=mounted.shape();
            assertEquals(Direction.SOUTH,shape.reference());
            assertEquals(3,shape.count());
            assertEquals(0,shape.island());
            assertEquals(3,shape.cells().size());
            assertEquals(LEFT,shape.joins());
            assertTrue(shape.primary());
            assertEquals(top,shape.cells().get(1));
            assertEquals(Role.FRAME,shape.nearest());
            assertEquals(Role.RECEIVER,PanelWall.active(whole,positions.getLast(),face).shape().nearest());
            assertNull(PanelWall.active(whole,corner,face));
            assertNotNull(PanelWall.active(whole,corner,side));
            assertNull(PanelWall.active(whole,top,side));
            assertEquals(shape.cells(),PanelWall.active(PanelWall.arrange(front),positions.get(2),face).shape().cells());
            front.remove(top);
            var split=PanelWall.arrange(front);
            assertEquals(3,split.stream().filter(PanelWall.Tile::operator).count());
            assertNull(PanelWall.active(split,top,face));
            assertNotNull(PanelWall.active(split,corner,face));
        }
    }

    @Test void orderIsIndependentOfInsertionAndPortsOnAnotherFace() {
        var face=Direction.SOUTH;
        var at=BlockPos.ZERO;
        var line=Map.of(at.west(),face,at,face,at.east(),face);
        var inlet=new Fitting(at.west(2),face,Role.INPUT);
        var outlet=new Fitting(at.east(2),face,Role.OUTPUT);
        var rear=new Fitting(at.above(),Direction.NORTH,Role.RECEIVER);
        var back=Map.of(at,Direction.NORTH);
        var forward=PanelShape.arrange(List.of(line,back),List.of(rear,inlet),0);
        var reverse=PanelShape.arrange(List.of(back,line),List.of(inlet,rear),0);
        assertEquals(forward,reverse);
        assertEquals(Role.INPUT,PanelWall.active(forward,at.east(),face).shape().nearest());
        var tied=PanelShape.arrange(List.of(line),List.of(rear,outlet,inlet),0);
        assertEquals(Role.FRAME,tied.getFirst().shape().nearest());
        for (var p:List.of(at,at.east(),at.west()))
            assertEquals(1,forward.stream().filter(t->t.face()==face && t.offset().equals(p)).count());
    }

    @Test void consoleAndTowerKeepOnePaidStationWithinReachOfTheDrive() {
        for(var face:Direction.Plane.HORIZONTAL) {
            var left=local(face,-1,0);
            var right=local(face,1,0);
            var middle=BlockPos.ZERO;
            var wide=PanelWall.arrange(Map.of(left,face,middle,face,right,face));
            assertEquals(List.of(right,middle,left),wide.getFirst().shape().cells());
            assertNull(PanelWall.active(wide,middle,face));
            var step=PanelWall.arrange(Map.of(middle.above(),face,middle,face,right,face));
            assertEquals(List.of(right,middle,middle.above()),step.getFirst().shape().cells());
            var tower=PanelWall.arrange(Map.of(middle.below(),face,middle,face,middle.above(),face));
            assertEquals(List.of(middle.below(),middle,middle.above()),tower.getFirst().shape().cells());
            assertTrue(PanelWall.active(tower,middle.below(),face).operator());
            assertNull(PanelWall.active(tower,middle.above(),face));
        }
    }
}
