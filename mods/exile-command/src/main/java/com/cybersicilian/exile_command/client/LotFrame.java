package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.client.ZoneMesh.Point;

/** A single projected hull for the street preview and accepted sites, in the same ink as the land.
 * Width and depth have been turned by StreetPlan already. Never imply an entry for an unknown facade.
 */
final class LotFrame {
    @FunctionalInterface interface Project { Point at(double x, double y, double z); }
    private final Project camera;
    private final ZoneMesh pen;
    private final ZoneMesh.Quads paint;
    enum Warning {
        NONE, UNSEEN, TOO_LONG;
        static Warning of(boolean longRow, int hidden) {
            return longRow ? TOO_LONG : hidden>0 ? UNSEEN : NONE;
        }
    }

    static final int ENTRY = 0xFFFFCE6E, INVALID = 0xFFFF7763;

    LotFrame(int width, int height, Project camera, ZoneMesh.Quads paint) {
        this.camera = camera;
        this.paint = paint;
        pen = new ZoneMesh(width, height, (x,z) -> null, paint, width < 500 ? .61 : .82);
    }

    void paint(int x, double y, int z, int width, int depth, int turn, int color, boolean blocked, boolean raised) {
        paint(x,y,z,width,depth,turn,color,blocked,raised,null);
    }

    void paint(int x, double y, int z, int width, int depth, int turn, int color, boolean blocked, boolean raised,
               MapCaptions labels) {
        if (width < 1 || depth < 1) return;
        Point[] floor = new Point[4], roof = new Point[4];
        for (int i = 0; i < 4; i++) {
            double a = i == 0 || i == 3 ? x : (double)x + width, b = i < 2 ? z : (double)z + depth;
            floor[i] = camera.at(a, y, b);
            if (!valid(floor[i])) return;
            if (raised) {
                roof[i] = camera.at(a, y+2.8, b);
                if (!valid(roof[i])) raised = false;
            }
        }
        if (labels!=null) reserve(labels, floor, raised ? roof : floor);
        int ink = blocked ? INVALID : color;
        var a = floor[0]; var b = floor[1]; var c = floor[2]; var d = floor[3];
        paint.put(a.x(),a.y(),d.x(),d.y(),c.x(),c.y(),b.x(),b.y(),
                (blocked ? 0x60 : raised ? 0x4D : 0x28) << 24 | ink & 0xFFFFFF);
        if (raised) {
            // Show a low translucent volume. The roof rim is a preview, not another paid foundation.
            for (int i = 0; i < 4; i++) {
                Point low=floor[i],next=floor[(i+1)%4],high=roof[i],end=roof[(i+1)%4];
                int wash=(i%2==0?0x23:0x17)<<24 | ink & 0xFFFFFF;
                paint.put(low.x(),low.y(),high.x(),high.y(),end.x(),end.y(),next.x(),next.y(),wash);
            }
            for (int i=0;i<4;i++) {
                int rim=blocked?INVALID:0xFFFFF5D8;
                pen.preview(floor[i],roof[i],rim);
                pen.preview(roof[i],roof[(i+1)%4],rim);
            }
        }
        for (int i = 0; i < 4; i++) pen.preview(floor[i],floor[(i+1)%4],ink);
        if (blocked) {
            pen.preview(a,c,INVALID);
            pen.preview(b,d,INVALID);
        } else if (turn >= 0) {
            // A door has a distinct inward notch as well as the gold facing.
            int i = turn & 3;
            Point from = floor[i], to = floor[(i+1)%4];
            Point left = between(from,to,.31), right = between(from,to,.69);
            Point tip = between(between(from,to,.5), between(floor[(i+2)%4],floor[(i+3)%4],.5),.22);
            pen.preview(from,to,ENTRY);
            pen.preview(left,tip,ENTRY);
            pen.preview(right,tip,ENTRY);
        }
    }

    // Reserve the projected edges, not a fixed radius around the middle of a lot.
    private static void reserve(MapCaptions labels, Point[] floor, Point[] roof) {
        double x=floor[0].x(), right=x, y=floor[0].y(), bottom=y;
        for (int i=0; i<floor.length; i++) {
            x=Math.min(x,Math.min(floor[i].x(),roof[i].x()));
            right=Math.max(right,Math.max(floor[i].x(),roof[i].x()));
            y=Math.min(y,Math.min(floor[i].y(),roof[i].y()));
            bottom=Math.max(bottom,Math.max(floor[i].y(),roof[i].y()));
        }
        int l=(int)Math.floor(x)-1, t=(int)Math.floor(y)-1;
        labels.reserve(l,t,(int)Math.ceil(right)+1-l,(int)Math.ceil(bottom)+1-t);
    }

    private static boolean valid(Point p) {
        return p != null && p.near() > 0 && Double.isFinite(p.x()) && Double.isFinite(p.y())
                && Math.abs(p.x()) < 1e7 && Math.abs(p.y()) < 1e7;
    }

    private static Point between(Point a, Point b, double t) {
        // A fraction of a world edge, not a fraction of its foreshortened image.
        double along = t*a.near()/((1-t)*b.near()+t*a.near());
        return new Point(a.x()+(b.x()-a.x())*along,a.y()+(b.y()-a.y())*along,
                a.near()+(b.near()-a.near())*along);
    }
}
