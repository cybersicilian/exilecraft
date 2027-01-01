package com.cybersicilian.exile_core.ui.client.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.panel.PanelShape;
import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.stream.IntStream;
import org.joml.Matrix3x2f;
import org.junit.jupiter.api.Test;

class SurfaceTest {
    private static SurfaceBook parse(String world) {
        return SurfaceBook.parse(JsonParser.parseString("{\"world\":"+world+"}").getAsJsonObject());
    }
    @Test void finishesAreOptionalBoundedAndStrictlyCosmetic() {
        var book=parse("{\"mill\":{\"glass\":0.15,\"light\":\"cf3456\"},\"mechanisms\":13}");
        assertEquals(4,book.finishes().size());
        assertEquals(0xcf3456,book.finish(Era.MILL).light());
        assertEquals(.15,book.finish(Era.MILL).glass());
        assertEquals(0,book.finish(Era.MILL).heat());
        assertTrue(book.finish(Era.FOUNDRY).heat()>0);
        assertTrue(book.finish(Era.STAR).projection()>0);
        assertThrows(IllegalArgumentException.class,()->parse("{\"detail\":7,\"mechanisms\":6}"));
        assertThrows(IllegalArgumentException.class,()->parse("{\"mill\":{\"light\":\"abc\"}}"));
        assertThrows(IllegalArgumentException.class,()->parse("{\"star\":{\"projection\":1.25}}"));
        assertThrows(IllegalArgumentException.class,()->parse("{\"hearth\":{\"relief\":0}}"));
        assertThrows(IllegalArgumentException.class,()->parse("{\"reach\":600}"));
        assertThrows(IllegalArgumentException.class,()->parse("{\"command\":\"toggle\"}"));
    }

    @Test void profilesKeepTheHoleInAWheelAndCoalesceStraightEdges() {
        var ring=ReliefProfile.trace(7,5,12,(x,y)->x<2 || y<1 || x>=5 || y>=4);
        assertEquals(8,ring.edges().size());
        assertEquals(12,ring.height());
        for (var e:ring.edges()) {
            assertEquals(1,Math.abs(e.nx())+Math.abs(e.ny()));
            assertTrue(e.x()>=0 && e.y()>=0 && e.u()<=1 && e.v()<=1);
            assertTrue(e.nx()==0?e.y()==e.v():e.x()==e.u());
        }
        assertEquals(4,ReliefProfile.trace(15,12,8,(x,y)->true).edges().size());
        assertTrue(ReliefProfile.trace(100,100,12,(x,y)->(x+y)%2==0).edges().isEmpty());
    }

    @Test void quadsKeepTheirOwnLightTintAndDepthAcrossBatchGrowth() {
        var mesh=new SurfaceMesh();
        var m=new Matrix3x2f().translate(2,8);
        for(int i=0;i<2049;i++)
            mesh.front(m,SurfaceMesh.WHITE,10,9,4,5,i*.2,0,0,1,1,0xff923617+i,i,false);
        mesh.front(m,SurfaceMesh.WHITE,1,2,0,4,13,0,0,1,1,-1,0,true);
        assertEquals(2049,mesh.quads());
        var b=mesh.batch(SurfaceMesh.WHITE,-1,false,0);
        assertEquals(12,b.vertices[0]);
        assertEquals(17,b.vertices[1]);
        assertEquals(.2*2048,b.vertices[2048*32+2],.001);
        assertEquals(0xff923617+2048,b.pixels[4096]);
        assertEquals(2048,b.pixels[4097]);
        mesh.reset();
        assertEquals(0,mesh.quads());
    }

    @Test void railsSpanEachSeamWithoutCoveringEitherFace() {
        for (boolean close:new boolean[]{false,true}) for (boolean down:new boolean[]{false,true}) {
            var mesh=new SurfaceMesh();
            var ink=new WorldInk(null,null,null,mesh,parse("{}").finish(Era.MILL),Dusk.BRASS,0,close,0,0);
            CabinetCase.join(ink,new PanelWall.Tile(BlockPos.ZERO,Direction.SOUTH,0,1,false,false));
            assertEquals(0,mesh.quads());
            CabinetCase.join(ink,new PanelWall.Tile(BlockPos.ZERO,Direction.SOUTH,0,2,!down,down));
            assertTrue(ink.balanced());
            var batch=mesh.batch(SurfaceMesh.WHITE,-1,false,0);
            double face=down?PlateFrame.H:PlateFrame.W;
            double pitch=face/(2*(down?MachinePlates.HALF_H:MachinePlates.HALF_W));
            double first=pitch,last=0;
            for (int i=down?1:0;i<batch.size;i+=8) {
                first=Math.min(first,batch.vertices[i]);
                last=Math.max(last,batch.vertices[i]);
            }
            assertTrue(first>face && last<pitch);
            assertTrue(first<=face+ink.shell.lip()+5 && last>=pitch-ink.shell.lip()-5);
        }
    }

    @Test void everyOpeningKeepsTheSameConnectedFaceAndItsMissingCorner() {
        for (var face:Direction.Plane.HORIZONTAL) {
            var right=face.getCounterClockWise();
            var cells=List.of(BlockPos.ZERO,BlockPos.ZERO.relative(right),BlockPos.ZERO.above());
            var shape=new PanelShape(0,2,0,face,cells,PanelShape.RIGHT|PanelShape.TOP,Role.FRAME,true);
            var group=IntStream.range(0,3).mapToObj(i->new PanelWall.Tile(cells.get(i),face,i,shape)).toList();
            var all=new java.util.ArrayList<>(group);
            all.add(new PanelWall.Tile(BlockPos.ZERO,face.getOpposite(),0));
            var other=BlockPos.ZERO.below(3);
            all.add(new PanelWall.Tile(other,face,0,new PanelShape(1,2,1,face,List.of(other),0,Role.FRAME,false)));
            for(var clicked:group) assertEquals(group,WallView.group(all,clicked));
            var layout=WallLayout.fit(group,320,240);
            var seats=layout.seats();
            assertEquals(3,seats.size());
            assertTrue(seats.get(1).x()>0 && seats.get(1).y()==0);
            assertTrue(seats.get(2).x()==0 && seats.get(2).y()<0);
            assertEquals(seats.get(1).x()*layout.sx(),-seats.get(2).y()*layout.sy(),1e-6);
        }
    }

    @Test void distantDialsClearTheLampProgressAndEachOther() {
        for (int count=1;count<=MachinePlates.MAX_GAUGES;count++) {
            int edge=12;
            for (int i=0;i<count;i++) {
                var box=PlateFrame.distantGauge(count,i);
                assertTrue(box.x()>=edge && box.end()<=PlateFrame.W-12);
                assertTrue(box.y()>=112 && box.bottom()<325);
                assertEquals(box.w(),box.h());
                edge=box.end()+1;
            }
        }
    }

    @Test void drawersAndCaptionsStayInsideBothFramesAtEveryDensity() {
        for(var bay:new RackLayout.Bay[]{RackLayout.Bay.SCREEN,RackLayout.Bay.PLATE}) {
            for(int total=1;total<=45;total++) {
                var ids=IntStream.range(0,total).boxed().toList();
                int used=0;
                for(int page=0;;page++) {
                    var sheet=RackLayout.arrange(ids,n->n%7==3?2:1,page,bay);
                    for(var slot:sheet.entries()) {
                        var a=slot.tile();
                        assertTrue(a.x()>=11 && a.end()<=517 && a.y()>=27);
                        assertTrue(a.bottom()<=(sheet.pages()>1?bay.footer():bay.height()+27));
                        assertTrue(RackLayout.Plane.fit(a,1).scale()>.6);
                        if (bay==RackLayout.Bay.PLATE) assertTrue(a.bottom()+30+PlateKeys.SUB_HEIGHT<=301);
                        used++;
                    }
                    if (page+1>=sheet.pages()) break;
                }
                assertEquals(total,used);
            }
        }
    }

    @Test void pointerTransformAndServiceKeysFitTallAndWideWalls() {
        for (var direction:List.of(Direction.UP,Direction.WEST)) {
            var group=IntStream.range(0,4).mapToObj(i->
                    new PanelWall.Tile(BlockPos.ZERO.relative(direction,i),Direction.SOUTH,i)).toList();
            for(int width:new int[]{320,1280}) for(int height:new int[]{240,720}) {
                var layout=WallLayout.fit(group,width,height);
                for(var seat:layout.seats()) {
                    double x=layout.screenX(seat.x()),y=layout.screenY(seat.y());
                    assertTrue(x>=0 && y>=0);
                    assertTrue(layout.screenX(seat.x()+PlateFrame.W)<=width);
                    assertTrue(seat.y()+PlateFrame.H<layout.more().y());
                    assertEquals(seat.x(),layout.localX(x),1e-6);
                    assertEquals(seat.y(),layout.localY(y),1e-6);
                }
                assertTrue(layout.more().end()<layout.close().x());
                assertTrue(layout.screenX(layout.more().x())>=0 && layout.screenX(layout.close().end())<=width);
                assertTrue(layout.screenY(layout.close().bottom())<=height);
            }
        }
    }
}
