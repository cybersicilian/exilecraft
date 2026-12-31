package com.cybersicilian.exile_core.ui.client.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import java.util.HashSet;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class DriveCastingTest {
    private static WorldInk ink() {
        var finish=new SurfaceBook.Finish(1,.5,.85,.5,.6,0,0xff872e);
        return new WorldInk(null,null,null,new SurfaceMesh(),finish,Dusk.BRASS,0,true,.35,.1);
    }

    @Test void shippedDrivesKeepTheirCoverWhenLayersAppearAndDisappear() throws Exception {
        var definitions=new InstrumentBookTest();
        definitions.read();
        var book=definitions.load();
        var rigs=new HashSet<>(book.machines().values());
        rigs.addAll(book.hosts().values());
        rigs.addAll(book.signatures().values());
        rigs.add(book.fallback());
        var ink=ink();
        for (var rig:rigs) {
            assertTrue(rig.layers().stream().anyMatch(l->l.sprite()!=null && DriveCasting.stock(l.sprite())>0),rig.id());
            double first=0;
            for (int i=0;i<3;i++) {
                ink.mesh.reset();
                ink.plane(3);
                MachineDrive.mechanism(ink,rig,.27*i,i!=0,i==1,i==2,i==2,i==1);
                assertTrue(ink.balanced(),rig.id());
                if (i==0) first=ink.depth();
                assertEquals(first,ink.depth(),1e-6,rig.id());
            }
        }
    }

    @Test void solidPartsHaveTraceableOutlinesInTheActualSheet() throws Exception {
        var sheet=ImageIO.read(getClass().getResource("/assets/exile_core/textures/instruments/hardware.png"));
        double sx=sheet.getWidth()/(double)InstrumentSprite.SIZE,sy=sheet.getHeight()/(double)InstrumentSprite.SIZE;
        for (var s:InstrumentSprite.values()) {
            double rise=DriveCasting.stock(s);
            if (rise==0) continue;
            var profile=ReliefProfile.trace(s.width,s.height,rise,(x,y)->{
                int u=(int)((s.u+(x+.5)*InstrumentSprite.DETAIL)*sx);
                int v=(int)((s.v+(y+.5)*InstrumentSprite.DETAIL)*sy);
                return (sheet.getRGB(u,v)>>>24)>=130;
            });
            assertFalse(profile.edges().isEmpty(),s.name());
        }
    }

    @Test void draftedStationsAndSwitchesStayInsideTheDeepestMount() {
        var ink=ink();
        ink.mount(new HousingBook.Shell(2,18,22,1.75,1,true,true,true));
        double limit=(MachinePlates.MAX_REACH-ink.shell.offset())/HousingBook.UNIT;
        for (int n=1;n<=64;n++) for (double relief:new double[]{.26,1,3}) {
            double pitch=DriveCasting.pitch(n,relief);
            double last=DriveCasting.front(n-1,pitch);
            assertTrue(last+4.15<limit);
            ink.station(n-1,pitch,56);
            for(int i=0;i<56;i++) ink.tile(i,0,1,1,-1);
            assertTrue(ink.depth()<last+pitch);
        }
        for(double scale:new double[]{.4,1,2}) {
            double raised=ink.capDepth(SwitchJoints.stopHeight(0),scale);
            assertTrue(raised<=limit);
            assertTrue(ink.capDepth(SwitchJoints.stopHeight(1),scale)<raised);
        }
    }

    @Test void keyedNutTurnsWithItsSpindle() {
        var ink=ink();
        for(int i=0;i<2;i++) {
            ink.mesh.reset();
            ink.pivot(20,20,i*90);
            DriveCasting.bearing(ink,0,0,40,40,11,2);
            ink.pop();
            var b=ink.mesh.batch(SurfaceMesh.WHITE,-1,false,0);
            assertTrue(b.size>32);
            int corner=b.size-32;
            assertTrue(Math.abs(b.vertices[corner+i]-20)>3);
            assertTrue(Math.abs(b.vertices[corner+1-i]-20)<1);
            assertEquals(ink.depth(),b.vertices[corner+2],.001);
            assertTrue(ink.depth()>11 && ink.depth()<13 && ink.balanced());
        }
    }

    @Test void coldElementsKeepTheirGeometryButLoseTheirIncandescence() {
        var ink=ink();
        int cold=0;
        for(boolean hot:new boolean[]{false,true}) {
            ink.mesh.reset();
            var light=RadiantGlass.DEFAULT.emit(hot,.12,80,37,47,20.5,74);
            var stroke=new PressWindow.Stroke(null,null,null,74,47,20.5,light,hot);
            PressWindow.elements(ink,stroke,33,16.5,94,41,10,0x312d29);
            if(!hot) cold=ink.mesh.quads();
            else assertEquals(cold+6,ink.mesh.quads());
            var b=ink.mesh.batch(SurfaceMesh.WHITE,-1,false,0);
            for(int i=2;i<b.size;i+=8) assertTrue(b.vertices[i]>5 && b.vertices[i]<10);
        }
    }
}
