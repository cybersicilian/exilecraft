package com.cybersicilian.exile_core.crafting;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class RiteMotionTest {
    private record Point(double x, double y, double z, double size) {}

    @Test void everyRiteMovesAndHasItsOwnSilhouette() {
        var shapes=new HashSet<List<Point>>();
        for (var rite:RiteMotion.values()) {
            List<Point> first = new ArrayList<>();
            for (int tick=0;tick<=160;tick++) {
                var frame=new ArrayList<Point>();
                rite.draw(tick/160.,(x,y,z,r)->frame.add(new Point(x,y,z,r)));
                assertTrue(!frame.isEmpty() && frame.size()<=160,rite.name());
                for (var p:frame) assertTrue(Math.abs(p.x)<1.4 && Math.abs(p.z)<1.4 && p.y>0
                        && p.y<2.4 && p.size>0 && p.size<.1,rite.name());
                if (tick==0) first=frame;
                if (tick==80) {
                    assertNotEquals(first,frame);
                    assertTrue(shapes.add(frame));
                }
            }
        }
        assertEquals(27,shapes.size());
    }

    @Test void sustainedStacks() {
        long[] battle={100,200,300}, peace={90,110,0};
        assertEquals(2,RitualRules.balance(battle,peace,99));
        assertEquals(2,RitualRules.balance(battle,peace,110));
        assertEquals(-2,RitualRules.balance(peace,battle,110));
        assertEquals(0,RitualRules.balance(battle,peace,300));
        for (int n=-3;n<=3;n++) {
            assertEquals(Math.min(3,n+1),RitualRules.shift(n,true));
            assertEquals(Math.max(-3,n-1),RitualRules.shift(n,false));
        }
    }

    @Test void burstsAndStacks() {
        for (boolean beam:new boolean[]{false,true}) {
            var steps=new HashSet<List<Point>>();
            for (int i=0;i<96;i++) {
                var frame=new ArrayList<Point>();
                StarMotion.crackle(i/8.,beam,(x,y,z,r)->frame.add(new Point(x,y,z,r)));
                assertTrue(steps.add(frame) && frame.size()>40 && frame.size()<400);
                for (var p:frame) assertTrue(Math.abs(p.x)<2 && Math.abs(p.z)<2 &&
                        p.y>0 && p.y<3 && p.size>0 && p.size<.05);
            }
        }
        long[] times={};
        for (long t:new long[]{100,200,300,400}) times=RitualRules.stack(times,t);
        assertEquals(3,RitualRules.active(times,100));
        assertEquals(2,RitualRules.active(times,200));
        assertEquals(1,RitualRules.active(times,300));
        assertEquals(0,RitualRules.active(times,400));
        for (int i=-8;i<=8;i++)
            assertEquals(i<=0 ? 1 : Math.min(12,4*i),RitualRules.factor(i));
    }

    @Test void allFourHornsFeedOneBeam() {
        var points=new ArrayList<Point>();
        StarMotion.horns(1.6,(x,y,z,r)->points.add(new Point(x,y,z,r)));
        assertEquals(140,points.size());
        var tips=new HashSet<Point>();
        for (int i=0;i<4;i++) {
            var tip=points.get(i*35);
            assertTrue(tips.add(tip));
            assertEquals(1.2109375,Math.abs(tip.x),1e-6);
            assertEquals(1.2109375,Math.abs(tip.z),1e-6);
            var top=points.get(i*35+34);
            assertEquals(0,Math.hypot(top.x,top.z),1e-6);
            assertEquals(StarMotion.JOIN,top.y,1e-6);
        }
    }

    @Test void pumpingConservesBloodAcrossManualUse() {
        for (int mask=0;mask<16;mask++) for (int part=0;part<(mask==15 ? 1 : 250);part++) {
            int old=RitualRules.volume(mask,part);
            assertEquals(old<=750,RitualRules.openCup(mask,part)>=0);
            for (int amount:new int[]{-1,0,1,17,249,250,300,1000,Integer.MAX_VALUE}) {
                var f=RitualRules.pump(mask,part,amount);
                assertEquals(mask,mask & f.cups());
                assertEquals(Math.min(Math.max(0,amount),1000-old),f.accepted());
                assertEquals(old+f.accepted(),RitualRules.volume(f.cups(),f.partial()));
                assertTrue(f.partial()>=0 && f.partial()<250 && f.cups()<=15);
            }
        }
    }

    @Test void distinctLinksAndPowerGates() {
        for (int links=0;links<8;links++) assertEquals(100-10*Integer.bitCount(links),RitualRules.channelTicks(100,links));
        for (int gates=0;gates<32;gates++) assertEquals(gates==31,RitualRules.canGenerate(
                (gates&1)==0?4:5,(gates&2)!=0,(gates&4)!=0,(gates&8)!=0,(gates&16)==0?7:15));
    }
}
