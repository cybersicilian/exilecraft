package com.cybersicilian.exile_core.multiblock.panel;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.*;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class PlateSightTest {
    private static Plate face(Direction facing,Mount mount) {
        return new Plate(BlockPos.ZERO,facing,MachinePanel.Era.HEARTH,List.of(),mount);
    }

    @Test void controlSoundsAreOutsideTheMountedCellInEveryRotation() {
        var origin = new BlockPos(40, 102, 40);
        for (var facing : Direction.Plane.HORIZONTAL) {
            var offset = BlockPos.ZERO.relative(facing, 4).above();
            var cell = origin.offset(offset);
            var plate = new Plate(offset, facing, MachinePanel.Era.HEARTH, List.of(), new Mount(.8f, .125f, .25f));
            var sound = plate.soundPosition(cell);
            assertEquals(cell.relative(facing), BlockPos.containing(sound));
            assertEquals(cell.getY() + .625, sound.y, 1e-6);
            assertEquals(.75, sound.subtract(Vec3.atCenterOf(cell)).dot(Vec3.atLowerCornerOf(facing.getNormal())), 1e-6);
        }
    }

    @Test void rotatedRaisedAndInsetWorktopsProjectTheSamePoints() {
        for (var facing:Direction.Plane.HORIZONTAL) for (var mount:List.of(
                Mount.FULL,Mount.ofTexels(.55f,9,1.5f),Mount.ofTexels(.42f,6,2))) {
            var plate=face(facing,mount);
            var across=Vec3.atLowerCornerOf(facing.getCounterClockWise().getNormal());
            var out=Vec3.atLowerCornerOf(facing.getNormal());
            var eye=out.scale(2).add(across.scale(-1.1)).add(0,.65,0);
            for (double depth:new double[]{0,.016,.035}) {
                for (double x:new double[]{-.1,.04,.5,.86,1.07}) for (double y:new double[]{-.15,.02,.5,.93,1.03}) {
                    var at=out.scale(.502-mount.inset()+depth*mount.scale())
                            .add(across.scale((x-.5)*.84*mount.scale()))
                            .add(0,mount.rise()-(y-.5)*.56*mount.scale(),0);
                    var aim=plate.aim(eye,at.subtract(eye).normalize(),depth);
                    assertEquals(x>=0 && y>=0 && x<1 && y<1,aim.isPresent());
                    if (aim.isPresent()) {
                        assertEquals(x,aim.get().u(),1e-6);
                        assertEquals(y,aim.get().v(),1e-6);
                    }
                }
            }
            assertTrue(plate.aim(eye,across,0).isEmpty());
            assertTrue(plate.aim(eye,out,0).isEmpty());
            assertTrue(plate.aim(out.scale(.1),out.scale(-1),0).isEmpty());
        }
    }

    @Test void compactGlanceIsOptionalAndRoundTrips() {
        for (var state:MachinePanel.Kind.values()) for (int stroke:new int[]{0,1,89,255})
            for (int load=0;load<4;load++) for (int selection:new int[]{-1,0,1,2,9}) {
                var tag=new CompoundTag();
                var sample=new Glance(state,stroke,load,selection);
                sample.write(tag);
                assertEquals(sample,Glance.load(tag));
                assertEquals(sample.equals(Glance.EMPTY)?0:1,tag.size());
            }
        var tag=new CompoundTag();
        tag.putInt("glance",7);
        assertEquals(Glance.EMPTY,Glance.load(tag));
    }

    @Test void aCursorBelongsToOneShortLivedHostAndSession() {
        var cursor=new PlateSight.Cursor();
        Object host=new Object();
        var at=GlobalPos.of(Level.OVERWORLD,BlockPos.ZERO);
        assertFalse(cursor.matches(at,host,991,40));
        cursor.watch=new MachinePanels.Watch(at);
        cursor.last=40;
        cursor.owner=host;
        cursor.session=991;
        assertTrue(cursor.matches(at,host,991,41));
        assertFalse(cursor.matches(at,host,990,41));
        assertFalse(cursor.matches(at,new Object(),991,41));
        assertFalse(cursor.matches(at,host,991,61));
        assertFalse(cursor.matches(GlobalPos.of(Level.END,BlockPos.ZERO),host,991,41));
        assertFalse(cursor.matches(GlobalPos.of(Level.OVERWORLD,BlockPos.ZERO.above()),host,991,41));
    }

    @Test void rateLimitDoesNotEatTheFirstActionAfterALook() {
        var c=new PlateSight.Cursor();
        assertTrue(c.due(10,true));
        assertFalse(c.due(11,true));
        assertTrue(c.due(11,false));
        assertFalse(c.due(11,false));
        assertTrue(c.due(12,false));
        assertTrue(c.due(15,true));
        assertTrue(c.due(15,false));
    }

    @Test void sightIsNotAnInventoryOrCrewChannel() {
        for (String id:List.of("adjust","setting","crank","lock")) assertTrue(PlateSight.operation(id),id);
        for (String id:List.of("crew_on","crew_off","close","pick","take","put","order","why","job","ghost","all",""))
            assertFalse(PlateSight.operation(id),id);
    }

    @Test void projectedHitsFitTheServerEnvelopeButNeverReachBackwards() {
        for (var side:Direction.Plane.HORIZONTAL) for (var mount:List.of(Mount.FULL,Mount.ofTexels(.5f,6,2))) {
            var plate=face(side,mount);
            var across=Vec3.atLowerCornerOf(side.getCounterClockWise().getNormal());
            var out=Vec3.atLowerCornerOf(side.getNormal());
            var eye=out.scale(2).add(across.scale(1.43)).add(0,.48,0);
            var ray=out.scale(-1);
            assertFalse(plate.aimedAtCabinet(eye,ray));
            assertFalse(plate.aimedAtCabinet(eye,out));
            assertFalse(plate.aimedAtCabinet(eye,across));
            assertFalse(plate.aimedAtCabinet(Vec3.ZERO,ray));
            for (int i=0;i<20;i++) for(double u:new double[]{.002,.44,.998}) for(double v:new double[]{.002,.81,.998}) {
                var d=.153*i/19;
                var at=out.scale(.502-mount.inset()+d*mount.scale())
                        .add(across.scale((u-.5)*.84*mount.scale()))
                        .add(0,mount.rise()-(v-.5)*.56*mount.scale(),0);
                var look=at.subtract(eye).normalize();
                var aim=plate.aim(eye,look,d).orElseThrow();
                assertEquals(u,aim.u(),1e-5);
                assertEquals(v,aim.v(),1e-5);
                assertTrue(plate.aimedAtCabinet(eye,look));
            }
        }
    }

    @Test void wallOperatorsStayBesideTheDriveAndNeverBorrowAGrip() {
        for (var face:Direction.Plane.HORIZONTAL) {
            var base=new Plate(BlockPos.ZERO,face,MachinePanel.Era.HEARTH,List.of(),Mount.FULL,Lever.RUN);
            var left=BlockPos.ZERO.relative(face,2);
            var right=left.relative(face.getCounterClockWise());
            var cells=new java.util.HashMap<BlockPos,Direction>();
            cells.put(left,face);
            cells.put(left.below(),face);
            cells.put(right,face);
            cells.put(left.above(2),face);
            cells.put(right.above(),face.getOpposite());
            var wall=PanelWall.arrange(cells);
            assertEquals(5,wall.size());
            var corner=PanelWall.find(wall,left,face);
            var desk=PanelWall.find(wall,right,face);
            assertEquals(3,desk.size());
            assertTrue(corner.right() && corner.below());
            assertEquals(0,desk.index());
            assertTrue(desk.operator());
            assertEquals(1,corner.index());
            assertFalse(corner.operator());
            assertEquals(List.of(right,left,left.below()),desk.shape().cells());
            assertEquals(desk.shape().cells(),corner.shape().cells());
            assertEquals(2,PanelWall.find(wall,left.below(),face).index());
            assertNull(PanelWall.find(wall,right,face.getOpposite()));
            assertEquals(1,wall.stream().filter(PanelWall.Tile::right).count());
            assertEquals(1,wall.stream().filter(PanelWall.Tile::below).count());
            assertEquals(3,wall.stream().filter(PanelWall.Tile::operator).count());
            assertEquals(Lever.RUN,PanelWall.operator(wall,base,right).lever());
            assertEquals(face.getOpposite(),PanelWall.operator(wall,base,right.above()).face());
            assertNull(PanelWall.operator(wall,base,left));
            assertNull(PanelWall.operator(wall,base,left.below()));
            for (var tile:wall) {
                var mounted=tile.mount(base);
                assertEquals(tile.offset(),mounted.control());
                assertEquals(tile.operator()?Lever.RUN:Lever.NONE,mounted.lever());
            }
            cells.remove(left);
            var split=PanelWall.arrange(cells);
            assertEquals(4,split.stream().filter(PanelWall.Tile::operator).count());
            assertNull(PanelWall.find(split,left,face));
            assertTrue(split.stream().allMatch(tile->tile.size()==1 && !tile.right() && !tile.below()));
            assertNotNull(PanelWall.operator(split,base,right));
            assertNull(PanelWall.operator(split,base,left));
        }
    }

    @Test void replacingTheSamePanelOrMovingToTheNextOneRequiresANewSession() {
        var c=new PlateSight.Cursor();
        Object host=new Object(), part=new Object();
        var at=GlobalPos.of(Level.OVERWORLD,BlockPos.ZERO);
        c.watch=new MachinePanels.Watch(at);
        c.owner=host;
        c.last=30;
        c.session=44;
        var cell=BlockPos.ZERO.north();
        var side=Direction.NORTH;
        c.target=new PlateSight.Target(cell,side,Mount.FULL,part,5);
        assertFalse(c.invalidated(at,host,44,34,new PlateSight.Target(cell,side,Mount.FULL,part,5)));
        for (var changed:List.of(new PlateSight.Target(cell,side,Mount.FULL,part,6),
                new PlateSight.Target(cell,side,Mount.FULL,new Object(),5),
                new PlateSight.Target(cell.east(),side,Mount.FULL,part,5),
                new PlateSight.Target(cell,side.getOpposite(),Mount.FULL,part,5))) {
            assertTrue(c.invalidated(at,host,44,34,changed));
            assertFalse(c.invalidated(at,host,45,34,changed));
        }
        assertTrue(c.invalidated(at,host,44,34,null));
        assertTrue(c.invalidated(at,host,44,51,c.target));
        c.watch=null;
        assertTrue(c.invalidated(at,host,44,34,c.target));
    }

    @Test void nativeDrawerUseCannotThrowTheLeverBehindAnActiveDesk() {
        var at=GlobalPos.of(Level.OVERWORLD,BlockPos.ZERO);
        for (var face:Direction.Plane.HORIZONTAL) for (var offset:List.of(BlockPos.ZERO,BlockPos.ZERO.east(2))) {
            var plate=new Plate(offset,face,MachinePanel.Era.MILL,List.of(),Mount.FULL,Lever.RUN);
            var cursor=new PlateSight.Cursor();
            assertFalse(cursor.covers(at,plate,5));
            cursor.watch=new MachinePanels.Watch(at);
            cursor.target=PlateSight.Target.of(plate,new Object());
            cursor.last=10;
            // Centre of the Machine Shop's Balance reading from a two-block approach.
            var point=Vec3.atLowerCornerOf(face.getCounterClockWise().getNormal())
                    .scale(.84*(432.5/528-.5)*1.05).add(0,.56*(.5-118./384)*1.05,0);
            assertTrue(plate.hitsLever(face,point));
            assertTrue(cursor.covers(at,plate,15));
            assertTrue(cursor.covers(at,new Plate(offset,face,plate.era(),List.of(),Mount.FULL,Lever.HOLD),15));
            assertFalse(cursor.covers(at,new Plate(offset.above(),face,plate.era(),List.of(),Mount.FULL,Lever.RUN),15));
            assertFalse(cursor.covers(at,new Plate(offset,face.getOpposite(),plate.era(),List.of(),Mount.FULL,Lever.RUN),15));
            assertFalse(cursor.covers(GlobalPos.of(Level.END,at.pos()),plate,15));
            assertFalse(cursor.covers(GlobalPos.of(Level.OVERWORLD,at.pos().north()),plate,15));
            assertFalse(cursor.covers(at,plate,31));
            cursor.watch=null;
            assertFalse(cursor.covers(at,plate,15));
        }
    }

    @Test void publicHardwareNeverGuessesTheKnobFromItsPosition() {
        for(var axis:List.of(Knob.REDSTONE,Knob.DIRECTION)) for(int i=0;i<axis.stops;i++) {
            var tag=new CompoundTag();
            var sample=new Glance(MachinePanel.Kind.WORKING,151,3,i,"",axis,true);
            sample.write(tag);
            assertEquals(sample,Glance.load(tag));
            tag.remove("plate_axis");
            assertEquals(Knob.NONE,Glance.load(tag).knob());
            tag.putString("plate_axis","unknown");
            assertEquals(Knob.NONE,Glance.load(tag).knob());
            tag.remove("plate_stroke");
            assertFalse(Glance.load(tag).manual());
        }
        assertEquals(Knob.NONE,Knob.of("redstone",2,0));
        assertEquals(Knob.NONE,Knob.of("direction",3,1));
        assertEquals(Knob.NONE,Knob.of("direction",2,2));
    }
}
