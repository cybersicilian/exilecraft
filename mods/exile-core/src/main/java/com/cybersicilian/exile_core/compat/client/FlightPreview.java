package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile.rules.scene.V3;
import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile.rules.spellcraft.FlightPath.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import com.cybersicilian.exile.rules.units.PhysicalUnits;
import java.util.ArrayDeque;
import java.util.Deque;
import static java.lang.Math.*;

/** A local side-view of simulated positions. No live entities, spell resolver or block access. */
final class FlightPreview {
    private record Stroke(Trace trace,int age) {}
    private final Deque<Stroke> strokes=new ArrayDeque<>();
    private FlightRange range;
    private FlightProgram draft;
    private Glyphs traits;
    private float reach=1;
    void reach(float next) {
        if(next==reach)return;
        reach=next;
        restart();
    }
    private int clock,frame,rest;
    int distance=10;
    boolean slow=true;
    private boolean selectedTarget;
    FlightRange.Target target=FlightRange.Target.DUMMY;
    void nextTarget(){
        selectedTarget=true;
        var list=FlightRange.Target.values();
        target=list[(target.ordinal()+1)%list.length];
        restart();
    }

    void reset(FlightProgram program,Glyphs glyphs) {
        draft=program; traits=glyphs;
        if(!selectedTarget)target=FlightRange.course(program.flight());
        restart();
    }
    void restart() {
        strokes.clear(); clock=0; frame=0; rest=0;
        var shot=reach==1?traits:new Glyphs(traits.split(),traits.pierce(),traits.bounce(),traits.speed()*reach,traits.sensitive());
        range=new FlightRange(draft.flight(),shot,distance,target);
        advance();
    }
    private void advance() {
        frame++;
        if (!range.done()) for (var t:range.step()) strokes.addLast(new Stroke(t,frame));
        else rest++;
        while (!strokes.isEmpty() && frame-strokes.peekFirst().age>=FlightArt.FADE) strokes.removeFirst();
        if (rest>=FlightArt.FADE+2) restart();
    }
    void step() {
        if (++clock>=(slow?2:1)) { clock=0; advance(); }
    }
    private record Projection(GuiGraphics g,int start,int ground,double depth,double scale) implements FlightArt.Pen {
        int x(V3 p) { return start+(int)round(p.z()*depth+p.x()*scale*.39); }
        int y(V3 p) { return ground+(int)round(-p.y()*scale+p.x()*scale*.28); }
        public V3 right() { return new V3(0,0,scale/depth); }
        public V3 up() { return new V3(0,1,0); }
        @Override public void line(V3 a,V3 b,double width,int color) {
            int x=x(a),y=y(a),dx=x(b)-x,dy=y(b)-y;
            int d=max(abs(dx),abs(dy)), w=max(1,(int)round(width*scale));
            if ((color>>>24)<8) return;
            if (d<1) { g.fill(x-w/2,y-w/2,x-w/2+w,y-w/2+w,color); return; }
            for (int i=0;i<=d;i++) {
                int u=x+dx*i/d-w/2,v=y+dy*i/d-w/2;
                g.fill(u,v,u+w,v+w,color);
            }
        }
    }
    private static void plinth(GuiGraphics g,int x,int y,int w) {
        g.fill(x-w,y,x+w,y+3,0xff161b33);
        g.fill(x-w+2,y-1,x+w-2,y+1,0xff8f82a6);
        g.fill(x-3,y,x+3,y+1,0xffecd3a6);
    }
    private static void target(GuiGraphics g,int x,int y,int scale,boolean ally,boolean hit) {
        int trim=hit?0xffffffff:ally?0xff62e4b2:0xffedad6f;
        int coat=hit?0xffe6bd78:ally?0xff257a75:0xff923d52;
        int r=max(3,scale/3);
        plinth(g,x,y,r+3);
        g.fill(x-2,y-2*scale+2,x+2,y,0xff562d37);
        g.fill(x,y-scale,x+1,y-1,trim);
        g.fill(x-r-2,y-scale-1,x+r+3,y-scale+1,0xffad7451);
        Gilt.cut(g,x-r-1,y-scale-r-1,2*r+3,2*r+3,0xff41243c);
        Gilt.cut(g,x-r,y-scale-r,2*r+1,2*r+1,trim);
        Gilt.cut(g,x-r+1,y-scale-r+1,2*r-1,2*r-1,coat);
        g.fill(x-1,y-scale-1,x+2,y-scale+2,trim);
        g.fill(x-2,y-2*scale,x+3,y-2*scale+4,trim);
        g.fill(x-2,y-2*scale+1,x+3,y-2*scale+3,coat);
    }

    private void effect(Projection p,V3 at,int dt) {
        var words=draft.page().glyphs();
        if (words.contains("ars_nouveau:glyph_lightning") && dt<4) {
            V3 v=at;
            for (int i=1;i<=8;i++) {
                var n=p.shift(at,(i%2==0?-.31:.22)+.11*i,.54*i);
                p.line(v,n,.18,0x8256bfff); p.line(v,n,.067,0xffffffff);
                v=n;
            }
        }
        if (words.contains("ars_nouveau:glyph_freeze")) {
            for (int i=-1;i<=1;i++)
                p.line(p.shift(at,i*.28,-.81),p.shift(at,i*.47,1-.38*abs(i)),.18,0xc69beeff);
        }
        if (words.contains("ars_nouveau:glyph_ignite")) {
            for (int i=-3;i<=3;i++)
                p.line(p.shift(at,i*.13,-.81),p.shift(at,i*.16,.2+.41*sin(i+dt)),.16,i%2==0?0xfffd8d37:0xffffdd70);
        }
        if (words.contains("ars_nouveau:glyph_firework")) {
            for (int i=0;i<14;i++) {
                double a=2*PI*i/14;
                p.dot(p.shift(at,cos(a)*dt*.17,sin(a)*dt*.17+.63),.145,
                        0xff000000|draft.flight().look().color(0xff9358,i/14.,dt));
            }
        }
        if (draft.flight().has(Flight.Mod.POISON)) for (int i=0;i<4;i++)
            p.dot(p.shift(at,sin(i+dt*.2)*.52,(dt+i)*.13),.12,0xff9cf766);
    }

    void render(GuiGraphics g,Font font,int x,int y,int w,int h,float delta) {
        int floor=y+h-16;
        int scale=clamp((h-20)/4,9,19);
        // Reserve room for the second chain target and for the moving dummy at the far edge.
        double depth=switch(target) {
            case GROUP -> (w-24.-1.9*scale*.39)/(distance+2);
            case MOVING -> (w-24.-1.75*scale*.39)/distance;
            default -> (w-34.)/(distance+1);
        };
        var p=new Projection(g,x+12,floor,depth,scale);
        Gilt.cut(g,x-2,y-2,w+4,h+4,0xff76502e);
        g.enableScissor(x,y,x+w,y+h);
        g.fillGradient(x,y,x+w,y+h,0xff14142e,0xff4c3965);
        for (int i=0;i<43;i++) {
            int u=x+(i*37+13)%w,v=y+(i*i*17+9)%max(1,h-32);
            g.fill(u,v,u+1,v+1,i%4==0?0xffe4c7ae:0x775ebbd2);
        }
        for (int i=0;i<2;i++) {
            int u=x+3+i*(w-10);
            g.fill(u,y+16,u+4,floor+2,0x9e19172f);
            g.fill(u-2,y+14,u+6,y+16,0xff67526e);
        }
        g.fill(x,floor+1,x+w,y+h,0xff211c36);
        g.fill(x,floor+1,x+w,floor+2,0xffa88c9a);
        for (int i=0;i<=distance;i+=2) {
            int at=x+12+(int)round(i*depth);
            g.fill(at,floor+2,at+1,floor+5,i%4==0?0xffecbe72:0xff937385);
        }
        if (target==FlightRange.Target.COVER) {
            int u=x+12+(int)round(depth*distance*.5);
            for (int j=0;j<4;j++) {
                int v=floor-(j+1)*scale/2;
                g.fill(u-2,v,u+4,v+scale/2,0xff937b95);
                g.fill(u-1,v+1,u+4,v+scale/2,0xff534660);
            }
        }
        plinth(g,x+12,floor,7);
        g.fill(x+11,p.y(FlightRange.ORIGIN),x+14,floor,0xff755674);
        Gilt.gem(g,x+12,p.y(FlightRange.ORIGIN),0xff66d8dc);
        for (var body:range.bodies()) {
            V3 v=body.center();
            int last=range.lastHit(body.id());
            int elapsed=last<0?Integer.MAX_VALUE:frame-last;
            boolean hit=elapsed<FlightArt.FADE;
            target(g,p.x(v),p.y(v)+scale,scale,body.ally(),hit);
            if (hit) effect(p,v,elapsed);
        }
        double fraction=(clock+clamp(delta,0,1))/(slow ? 2. : 1.);
        for (var s:strokes) FlightArt.draw(p,draft.flight(),s.trace,s.age,frame-s.age+fraction);
        boolean surface=range.results().stream().anyMatch(FlightField.Contact::solid);
        String result=range.lastHit()>=0 ? "Hit · "+PhysicalUnits.duration(range.lastHit()) :
                surface ? "Surface" : range.done() ? "Miss" : "In Flight";
        g.drawString(font,result,x+5,y+5,range.lastHit()>=0?0xff9ef8c5:0xffffdfa2,true);
        String speed=slow ? "½×" : "1×";
        g.drawString(font,speed,x+w-font.width(speed)-5,y+5,0xffdbc5fb,true);
        String label=PhysicalUnits.METRES.show(distance);
        g.drawCenteredString(font,label,x+w/2,y+h-10,0xfff6dca2);
        g.disableScissor();
    }
}
