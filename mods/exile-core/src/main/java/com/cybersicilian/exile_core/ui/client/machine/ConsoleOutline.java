package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.multiblock.panel.PanelShape.*;
import static com.cybersicilian.exile_core.multiblock.panel.MachinePlates.*;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static java.lang.Math.*;

/** A clockwise cross section of a fitted display, in the same coordinates as its pick plane.
 * One open side extends right to the next casting. At an inside step, the two free ends
 * meet through a chamfer. Closed internal edges have no rim or overlapping side walls. */
final class ConsoleOutline {
    static final double X=W/(4.*HALF_W)-W*.5, Y=H/(4.*HALF_H)-H*.5;
    static final double PAD_X=10, PAD_Y=26, THROAT=46;
    private static final int[] SIDE={TOP,RIGHT,BOTTOM,LEFT};
    private static final int[] CORNER={TOP_LEFT,TOP_RIGHT,BOTTOM_RIGHT,BOTTOM_LEFT};
    private static final int[] DX={1,0,-1,0},DY={0,1,0,-1};
    final double[] x=new double[16],y=new double[16];
    final boolean[] edge=new boolean[16];
    int size;

    ConsoleOutline(int joins,double cut,double inset) {
        for(int i=0;i<4;i++) {
            boolean before=(joins&SIDE[(i+3)%4])!=0;
            boolean after=(joins&SIDE[i])!=0;
            double l=(i%2==0?PAD_X:PAD_Y)+inset;
            double t=(i%2==0?PAD_Y:PAD_X)+inset;
            if (!before && !after) {
                double c=max(6,cut+17-.54*inset);
                point(i,l,t+c,true);
                point(i,l+c,t,true);
            } else if (before && after && (joins&CORNER[i])==0) {
                double c=min(min(l,t),9+.54*inset);
                point(i,0,t,true);
                point(i,l-c,t,true);
                point(i,l,t-c,true);
                point(i,l,0,false);
            } else {
                point(i,before?0:l,after?0:t,!after);
            }
        }
    }

    private void point(int i,double u,double v,boolean exposed) {
        x[size]=(i==0 || i==3?-X:W+X)+DX[i]*u-DY[i]*v;
        y[size]=(i<2?-Y:H+Y)+DY[i]*u+DX[i]*v;
        edge[size++]=exposed;
    }

    void sweep(Moulding mould,double back,ConsoleOutline next,double front,int metal) {
        for(int i=0;i<size;i++) if(edge[i]) {
            int j=(i+1)%size;
            mould.face(x[i],y[i],x[j],y[j],back,next.x[i],next.y[i],next.x[j],next.y[j],front,metal);
        }
    }

    void close(WorldInk ink) {
        var finish=ink.shell.skin();
        for(int i=0;i<size;i++) {
            int j=(i+1)%size;
            ink.lining(finish,x[i],y[i],x[j],y[j]);
        }
    }
}
