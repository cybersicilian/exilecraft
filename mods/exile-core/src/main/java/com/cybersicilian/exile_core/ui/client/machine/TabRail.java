package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;

/** Keep the main casting at a constant aspect ratio. Mount the same service keys
 * above it on a narrow screen, or along the hinge on a wide one. The selected
 * page never affects the fit. All coordinates stay in the cabinet's input plane. */
record TabRail(int keys,int rows) {
    static final int SIDE=70;
    private static final int WIDTH=InstrumentBook.WIDTH, HEIGHT=InstrumentBook.HEIGHT;
    private static final int ROW=36, EDGE=7;

    static TabRail fit(int n,int w,int h) {
        var left=new TabRail(n,0);
        if (n==0 || left.scale(w,h)>=.98f) return left;
        var above=new TabRail(n,ceilDiv(n,8));
        return above.scale(w,h)>=left.scale(w,h)*1.035f?above:left;
    }

    boolean horizontal() { return rows>0; }
    int extraX() { return keys==0 || horizontal()?0:SIDE; }
    int extraY() { return horizontal()?rows*ROW+EDGE*2:0; }
    float scale(int w,int h) {
        return max(.1f,min((w-4)/(float)(WIDTH+extraX()),(h-4)/(float)(HEIGHT+extraY())));
    }
    int pitch() { return horizontal()?ROW:min(29,276/max(1,keys)); }

    Area key(int index) {
        if (!horizontal()) return new Area(5-SIDE,36+pitch()*index,SIDE-6,pitch());
        int cols=ceilDiv(keys,rows);
        int row=index/cols, col=index%cols, count=min(cols,keys-row*cols);
        int start=12, room=WIDTH-2*start;
        int width=min(130,room/count);
        int x=(WIDTH-count*width)/2+width*col;
        return new Area(x,-extraY()+EDGE+row*ROW,width,ROW);
    }
}
