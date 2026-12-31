package com.cybersicilian.exile_command.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TownFrameTest {
    @Test void mapSpaceAndControlsAreSeparateAtEveryScale() {
        for (int w : new int[]{320,321,366,400,409,410,480,640,751,960,1200,1920,3840})
            for (int h : new int[]{180,181,200,223,224,270,320,479,540,980,1080}) {
                var b = new TownFrame(w,h);
                assertTrue(b.map() >= w * .65 && b.bottom() - b.top() >= 130);
                assertFalse(b.owns(b.map() - .001,b.top()));
                int y=b.top()+b.pad();
                assertTrue(b.layerWidth()>=32);
                assertTrue(b.turnX()+b.turnWidth()+b.pad()<=b.map());
                assertTrue(b.turnX()>=b.layerX()+b.layerWidth()+2);
                assertTrue(b.turnX()>=b.pad()+(b.compact()?131:202)+2);
                assertTrue(b.turnButton(b.turnX(),y));
                assertFalse(b.turnButton(b.turnX()-1,y));
                assertFalse(b.turnButton(b.turnX()+b.turnWidth(),y));
                assertFalse(b.turnButton(b.turnX(),y+18));
                assertTrue(b.returnX()+b.returnWidth()+b.pad()<=b.map());
                assertTrue(b.layerButton(b.layerX(),y));
                assertTrue(b.layerButton(b.layerX()+b.layerWidth()-.001,y+17.999));
                assertFalse(b.layerButton(b.layerX()+b.layerWidth(),y));
                assertFalse(b.fitButton(b.layerX(),y));
                assertFalse(b.returnButton(b.layerX(),y));
                assertFalse(b.layerButton(b.returnX(),y));
                assertFalse(b.layerButton(b.layerX(),y+18));
                assertTrue(b.owns(b.map(),b.top()));
                assertTrue(b.primary(w-b.pad()-.1,b.action()));
                assertTrue(b.owns(w-b.pad()-.1,b.action()));
                assertFalse(b.primary(w-b.pad(),b.action()));
                assertFalse(b.primary(b.map()+b.pad(),b.action()-.01));
                for (int i=0;i<10;i++) {
                    assertTrue(b.col(i+1)-b.col(i)>=19);
                    assertEquals(i,b.tool(b.col(i),b.bottom()+3));
                    assertEquals(i,b.tool(b.col(i+1)-2.001,h-3.001));
                    assertEquals(-1,b.tool(b.col(i+1)-2,h-3.001));
                    assertEquals(-1,b.tool(b.col(i)+4,b.bottom()+2.999));
                }
                for (int i=0;i<4;i++) {
                    assertTrue(b.metric(i+1)-b.metric(i)>=50);
                    assertEquals(i+1,b.fact(b.metric(i),b.top()-.01));
                    assertEquals(i+1,b.fact(b.metric(i+1)-.001,1));
                }
            }
    }
}
