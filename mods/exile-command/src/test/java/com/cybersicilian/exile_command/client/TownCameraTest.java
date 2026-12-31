package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.logic.BirdsEye;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class TownCameraTest {
    private static final int[][] SIZES={{320,180},{480,270},{800,480},{980,550},{2240,900}};

    /** Game matrices are relative to the camera, even far from spawn. */
    static ViewProjection lens(ZoneFrame v, TownFrame desk,double ground) {
        var axis=TownCamera.compose(v,desk);
        double[] c=BirdsEye.camera(axis.x(),ground,axis.z(),v.yaw(),v.pitch(),v.lift());
        double[] d=BirdsEye.look(v.yaw(),v.pitch());
        Matrix4f world=new Matrix4f().lookAt(0,0,0,(float)d[0],(float)d[1],(float)d[2],0,1,0);
        Matrix4f projection=new Matrix4f().perspective((float)Math.toRadians(TownCamera.angle(v.pitch())),
                (float)desk.width()/desk.height(),.05F,512);
        var out=new ViewProjection();
        out.capture(projection,world,new Vec3(c[0],c[1],c[2]));
        assertTrue(out.ready());
        return out;
    }

    @Test void streetFramingAndPickingAtEveryQuarter() {
        int samples=0;
        for (var size:SIZES) for (int heading:new int[]{225,315,45,135,180})
            for (float pitch:new float[]{35,38,55,73,89}) {
                var b=new TownFrame(size[0],size[1]);
                var v=new ZoneFrame(1234084.5,-1500563.5,42,heading,pitch);
                var capture=lens(v,b,65);
                var post=new Vec3(v.x(),65,v.z());
                var p=capture.project(post,b.width(),b.height(),true);
                assertNotNull(p);
                assertEquals(b.map()*.5,p[0],.002);
                assertEquals(b.height()*.5,p[1],.002);
                for(int x=-14;x<=14;x+=7) for(int z=-14;z<=14;z+=7) {
                    var target=post.add(x,(z+x)/7.0,z);
                    var at=capture.project(target,b.width(),b.height(),true);
                    assertNotNull(at);
                    assertTrue(at[2]>0);
                    var ray=capture.ray(at[0],at[1],b.width(),b.height());
                    assertNotNull(ray);
                    assertEquals(1,ray[1].length(),.0001);
                    double distance=(target.y-ray[0].y)/ray[1].y;
                    assertTrue(distance>0 && distance<ZoneDraft.depth(48,ray[0].distanceTo(post)));
                    var hit=ray[0].add(ray[1].scale(distance));
                    assertEquals(target.x,hit.x,.005);
                    assertEquals(target.z,hit.z,.005);
                    samples++;
                }
            }
        assertEquals(3125,samples);
    }

    @Test void noSelectionOnMissingStaleOrDegenerateFrames() {
        var capture=new ViewProjection();
        assertNull(capture.ray(0,0,320,180));
        capture.capture(new Matrix4f().zero(),new Matrix4f(),Vec3.ZERO);
        assertFalse(capture.ready());
        assertNull(capture.project(Vec3.ZERO,300,180,true));
        capture=lens(TownCamera.open(84,563),new TownFrame(320,180),64);
        assertNull(capture.project(capture.eye().add(0,30,0),320,180,true));
        assertNull(capture.project(new Vec3(Double.NaN,64,563),320,180,false));
        assertNull(capture.ray(45,45,0,320));
        assertNull(capture.ray(Double.NaN,20,320,180));
        capture.clear();
        assertNull(capture.project(new Vec3(84,64,563),320,180,true));
    }

    @Test void onlyLoadedClearLinesOfSightReachTheStreet() {
        Vec3 eye=new Vec3(-45.1,96,14.5),target=new Vec3(17.5,65.7,14.5);
        var roof=new AABB(12,67,13,19,69,17);
        var line=(java.util.function.BiPredicate<Vec3,Vec3>)(a,b)->roof.clip(a,b).isEmpty();
        assertFalse(CameraSight.visible(eye,target,(x,z)->true,line));
        assertTrue(CameraSight.visible(eye,target.add(0,7,0),(x,z)->true,line));
        for (int missing=-3;missing<=1;missing++) {
            final int gap=missing;
            assertFalse(CameraSight.visible(eye,target,(x,z)->x!=gap,(a,b)->fail("unloaded")));
            assertFalse(CameraSight.visible(target,eye,(x,z)->x!=gap,(a,b)->fail("unloaded")));
        }
        assertFalse(CameraSight.visible(new Vec3(0,4,0),new Vec3(0,2,-48),(x,z)->z!=-2,(a,b)->true));
        assertTrue(CameraSight.visible(new Vec3(0,4,0),new Vec3(0,2,0),(x,z)->true,(a,b)->true));
        assertFalse(CameraSight.visible(new Vec3(0,4,0),new Vec3(Double.NaN,2,0),(x,z)->true,(a,b)->true));
    }

    @Test void quarterTurnsRestoreTheFocusAndCentralScaleWithoutChangingNorthUp() {
        var v=TownCamera.street(86,565,225,51,55);
        assertEquals(48,TownCamera.angle(v.pitch()));
        assertEquals(70,TownCamera.angle(BirdsEye.MAX_PITCH));
        assertEquals(TownCamera.scale(89)*Math.sin(Math.toRadians(55))/51,
                TownCamera.scale(v.pitch())*Math.sin(Math.toRadians(v.pitch()))/v.lift(),1e-8);
        var turned=TownCamera.turn(v,1);
        assertEquals(315,turned.yaw());
        assertEquals(v,TownCamera.turn(turned,-1));
        for(int i=0;i<3;i++) turned=TownCamera.turn(turned,1);
        assertEquals(v,turned);
        assertTrue(TownCamera.open(0,0).lift()<BirdsEye.MAX_LIFT);
    }
}
