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
}
