package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.H;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.W;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.PanelWall.Tile;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import java.util.List;
import net.minecraft.core.BlockPos;

/** One block pitch in each axis. Keep pointer coordinates local to the operator so
 * the regular switch gestures, including rotary stops, need no translated copies. */
record WallLayout(List<Seat> seats,double left,double top,double sx,double sy,Area more,Area close) {
    private static final double DX=W+2*ConsoleOutline.X,DY=H+2*ConsoleOutline.Y;
    record Seat(Tile tile,double x,double y) {
        Area offset(Area box) {
            return new Area((int)round(x)+box.x(),(int)round(y)+box.y(),box.w(),box.h());
        }
    }

    static WallLayout fit(List<Tile> group,int width,int height) {
        var first=group.getFirst();
        var origin=first.offset();
        var right=first.face().getCounterClockWise();
        var seats=group.stream().map(tile->{
            BlockPos d=tile.offset().subtract(origin);
            int column=d.getX()*right.getStepX()+d.getZ()*right.getStepZ();
            return new Seat(tile,DX*column,-DY*d.getY());
        }).toList();
        double x0=0,x1=0,y0=0,y1=0;
        for(var seat:seats) {
            x0=min(x0,seat.x);x1=max(x1,seat.x);
            y0=min(y0,seat.y);y1=max(y1,seat.y);
        }
        // Reserve just one small line for service and close, outside the physical wall.
        double pitch=max(1,min((width-12)/(1+(x1-x0)/DX),(height-32)/(1+(y1-y0)/DY)));
        double sx=pitch/DX,sy=pitch/DY;
        double left=(width-(x0+x1+W)*sx)*.5,top=(height-22-(y0+y1+H)*sy)*.5;
        int end=(int)round(x1+W+ConsoleOutline.X);
        int y=(int)round(y1+H+ConsoleOutline.Y+2/sy);
        int h=(int)ceil(18/sy),w=(int)ceil(18/sx);
        return new WallLayout(seats,left,top,sx,sy,new Area(end-2*w-(int)ceil(3/sx),y,w,h),new Area(end-w,y,w,h));
    }

    double localX(double x) { return (x-left)/sx; }
    double localY(double y) { return (y-top)/sy; }
    double screenX(double x) { return left+x*sx; }
    double screenY(double y) { return top+y*sy; }
}
