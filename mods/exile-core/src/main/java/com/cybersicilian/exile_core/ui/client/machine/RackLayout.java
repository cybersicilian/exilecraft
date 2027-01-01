package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import static java.lang.Math.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** The physical drawings and input share a 100 by 60 plane. Titles and readings keep their type size. */
final class RackLayout {
    private RackLayout() {}

    record Plane(Area tile,double scale) {
        static Plane fit(Area a,double scale) { return new Plane(a,scale*min((a.w()-10)/100.,(a.h()-2*CabinetType.rail(a)-1)/60.)); }
        double x(double screen) { return 50+(screen-tile.cx())/scale; }
        double y(double screen) { return 30+(screen-tile.cy())/scale; }
        void enter(InstrumentCanvas ink) { ink.push(tile.cx()-50*scale,tile.cy()-30*scale,scale,scale); }
        Area box(double x,double y,double w,double h) {
            int x0=(int)round(tile.cx()+(x-50)*scale),y0=(int)round(tile.cy()+(y-30)*scale);
            return new Area(x0,y0,(int)round(tile.cx()+(x+w-50)*scale)-x0,(int)round(tile.cy()+(y+h-30)*scale)-y0);
        }
    }
    record Mount<T>(T value,Area tile) {}
    record Panel<T>(List<Mount<T>> entries,int page,int pages) {}

    /** Space below the tabs and above the foot rail. Drawers reserve their own navigation strip. */
    record Bay(int height) {
        static final Bay SCREEN=new Bay(292),PLATE=new Bay(244-PlateKeys.SUB_HEIGHT);
        static final Bay TALL=new Bay(PLATE.height()+PlateFrame.TALL-PlateFrame.H-BatchReadout.HEIGHT);
        boolean plate() { return equals(PLATE) || equals(TALL); }
        int footer() { return 27+height-18; }
    }

    /** Fill contiguous rows in declaration order. Extra fittings go in the next drawer, never below the cabinet. */
    static <T> Panel<T> arrange(List<T> available,ToIntFunction<T> span,int requested) {
        return arrange(available,span,requested,Bay.SCREEN);
    }
    static <T> Panel<T> arrange(List<T> available,ToIntFunction<T> span,int requested,Bay bay) {
        return arrange(available,span,requested,bay,WindowBook.Grid.AUTO);
    }
    static <T> Panel<T> arrange(List<T> available,ToIntFunction<T> span,int requested,Bay bay,WindowBook.Grid grid) {
        int units=available.stream().mapToInt(span).sum();
        int cols=units<=1?1:units<=4?2:units<=9?3:4;
        if (grid.columns()>0) cols=grid.columns();
        cols=max(cols,available.stream().mapToInt(span).max().orElse(1));
        // Reserve both lettering rails and a usable switch face before adding another row.
        int capacity=min(grid.rows(),max(1,(bay.height()-18)/75));
        int size=cols*capacity;
        record Slot(int index,int page,int column,int row,int width) {}
        var slots=new ArrayList<Slot>();
        int at=0;
        for (int index=0;index<available.size();index++) {
            int width=span.applyAsInt(available.get(index));
            if (at%cols+width>cols) at+=cols-at%cols;
            slots.add(new Slot(index,at/size,at%cols,(at%size)/cols,width));
            at+=width;
        }
        int pages=max(1,ceilDiv(at,size)),page=clamp(requested,0,pages-1);
        int rows=pages>1?capacity:max(1,ceilDiv(at,cols));
        int height=bay.height()-(pages>1?18:0);
        var mounts=new ArrayList<Mount<T>>();
        for (var slot:slots) {
            if (slot.page()!=page) continue;
            int x=506*slot.column()/cols, y=height*slot.row()/rows;
            int end=506*(slot.column()+slot.width())/cols, bottom=height*(slot.row()+1)/rows;
            mounts.add(new Mount<>(available.get(slot.index()),new Area(11+x,27+y,end-x,bottom-y)));
        }
        return new Panel<>(List.copyOf(mounts),page,pages);
    }
}
