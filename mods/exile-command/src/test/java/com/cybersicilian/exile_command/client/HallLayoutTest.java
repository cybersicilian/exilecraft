package com.cybersicilian.exile_command.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HallLayoutTest {
    @Test void retainedWorkerIsOutsideTheSelectableRange() {
        var a=new HallLayout(new TownFrame(320,180),true);
        assertEquals(4,a.count());
        int keep=a.start()+a.count()*a.row();
        assertTrue(keep+a.row()<=a.tail());
        for(int first:new int[]{0,4}) {
            for (int i=0;i<4;i++) assertEquals(first+i,a.at(a.left()+1,a.start()+i*a.row(),first));
            for (int y=keep;y<a.tail();y++) assertEquals(-1,a.at(a.left()+1,y,first));
        }
        for (int i=0;i<128;i++) {
            int top=a.reveal(0,128,i);
            assertTrue(top<=i && i<top+a.count());
            assertEquals(i,a.at(a.left()+1,a.start()+(i-top)*a.row(),top));
        }
    }

    @Test void compactAndWideUseTheSameButtonsAndNeverLoseAWorker() {
        for (int w : new int[]{320, 321, 409, 410, 440, 480, 561, 632, 720, 800, 980, 1366})
            for (int h : new int[]{180,196,223,224,270,360,480,550,768}) {
                var a = new HallLayout(new TownFrame(w,h));
                assertTrue(a.count() >= 4);
                assertTrue(a.start()+a.count()*a.row() <= a.tail());
                assertTrue(a.middle()-a.left() >= 64);
                for (var mode : HallLayout.View.values()) {
                    for (int i=0; i<a.cols(mode); i++) {
                        assertTrue(a.size(mode,i)>=16);
                        assertEquals(i,a.column(mode,a.edge(mode,i)));
                        assertEquals(i,a.column(mode,a.edge(mode,i+1)-.001));
                    }
                    assertEquals(-1,a.column(mode,a.end()));
                }
                for (int k=0;k<128;k++) {
                    int first = a.reveal(0,128,k);
                    int y = a.start()+(k-first)*a.row();
                    assertEquals(k,a.at(a.left(),y,first));
                    assertEquals(k,a.at(a.end()-.01,y+a.row()-.01,first));
                    assertEquals(-1,a.at(a.end(),y,first));
                }
            }
    }
}
