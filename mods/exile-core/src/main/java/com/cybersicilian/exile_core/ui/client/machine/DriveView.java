package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentPose.Point;

/** Transform between the 160 × 112 drawing and the chosen opening. Ink and
 * pointer inspection both use the same offsets, crop and aspect ratio. */
record DriveView(double x,double y,double sx,double sy) {
    static DriveView centred(Area a,double sx,double sy) {
        return new DriveView(a.cx()-80*sx,a.cy()-56*sy,sx,sy);
    }
    static DriveView housing(Area a,boolean close) {
        double allowance=close?14:6;
        double scale=min((a.w()-allowance)/160,(a.h()-allowance)/112);
        return centred(a,scale,scale);
    }
    static DriveView cabinet(Area a) {
        double fit=min((a.w()-8.)/160,(a.h()-6.)/112);
        return centred(a,fit,fit);
    }
    static DriveView section(Area a) {
        double sy=min((a.h()-3.)/112,(a.w()-2.)/142);
        return centred(a,min((a.w()-2.)/160,sy*1.56),sy);
    }
    static DriveView bank(Area a,double clear) {
        double height=min(a.h()-3,clear*.744),width=min(clear,height*1.48);
        return new DriveView(a.x()+2+(clear-width)*.5,a.cy()-height*.5,width/160.,height/112.);
    }
    Area crop() { return new Area((int)round(x),(int)round(y),(int)(sx*160),(int)(sy*112)); }
    void push(InstrumentCanvas ink) { ink.push(x,y,sx,sy); }
    Point local(double px,double py) { return new Point((px-x)/sx,(py-y)/sy); }
}
