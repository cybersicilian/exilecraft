package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.ColumnDeck.Probe;
import com.cybersicilian.exile_core.ui.client.machine.ColumnDeck.Rack;
import com.cybersicilian.exile_core.ui.client.machine.ColumnDeck.Transfer;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Native installed columns and lids stay in place. Only the actual service
 * point gets split cover leaves, a moving grab or a cooling indication. */
final class ColumnRig {
    private final DriveScene s;
    private final BodyMesh m;
    private final ColumnDeck deck;
    private final ActivityState state;
    private final long now;
    private final float partial;
    private final List<Transfer> visits;

    ColumnRig(DriveScene scene,ActivityState sample,long now,float partial) {
        this.s=scene;
        this.m=scene.mesh;
        this.deck=sample.columns;
        this.state=sample;
        this.now=now;
        this.partial=partial;
        this.visits=sample.transfers(now);
    }

    void draw() {
        if (deck==null) return;
        var path=deck.route;
        var console=path.at("console");
        if (close(console,128)) console(console);
        if (deck.populated>0) instruments();
        int bay=0;
        for (var rack:deck.ordered) {
            if (CraneReach.installed(s.master,rack.pos(),"rbmk_crane")) service(rack,bay);
            bay++;
        }
        for (var visit:visits) if (visit.manual() && CraneReach.valid(s.master,visit)) {
            var pose=CraneReach.sample(visit,visit.pulse().fraction(now,partial),0,0);
            doors(visit,pose);
            if (pose.carrying()) s.item(visit.pulse().item(),pose.at(),5,false);
        }
        for (var pulse:state.events(now)) {
            if (pulse.type().equals("rbmk_cool") && pulse.value()>0 && ColumnDeck.near(path,pulse.to())
                    && CraneReach.installed(s.master,pulse.to(),"rbmk_cooling_tower")) cooling(pulse);
            if (pulse.type().equals("rbmk_sealed") && pulse.count()>0 && pulse.item()!=null
                    && pulse.from()!=null && pulse.from().equals(pulse.to())) {
                var c=deck.column(pulse.from());
                if (c!=null && c.kind()==8 && c.covered() && close(c.lid(),120) && lid(c)) {
                    // The contents are sealed. The indicator crosses to the output register.
                    var at=c.lid().add(-3+6*ease(pulse.fraction(now,partial)),1.25,4);
                    s.item(pulse.item(),at,2.5f,true);
                }
            }
        }
    }

    private boolean close(Vec3 point,double limit) { return s.inset || point.distanceToSqr(s.eye)<=limit*limit; }
    private boolean lid(Probe column) {
        return CraneReach.installed(s.master,column.pos().above(),"rbmk_lid");
    }

    private void console(Vec3 at) {
        // Keep the complete south hand plate free. Three independent readouts
        // sit on top and use different lengths and pointers, even without glow.
        var c=at.add(0,8.51,-8);
        m.box(m.frame,c,12,.84,7);
        var hot=deck.status.equals("hot") || deck.status.equals("scrammed");
        var temp=hot?BodyMesh.light(0xffff8750):m.edge;
        s.meter(c.add(-4.6,.82,-2),c.add(4.6,.82,-2),deck.hot/(double)deck.limit,m.shaft,temp,.88);
        s.meter(c.add(-4.6,.82,0),c.add(4.6,.82,0),deck.condensate/(double)deck.capacity,
                m.shaft,BodyMesh.light(0xff7cc6d7),.88);
        if (deck.status.equals("scrammed") || deck.status.equals("too_big")) {
            m.bar(m.edge,c.add(-2,1.25,1.5),c.add(2,1.25,1.5),.69,1);
            m.box(m.brace,c.add(0,1.67,1.5),.93,.85,.8);
        } else {
            int n=min(10,deck.size);
            for (int k=0;k<n;k++)
                m.box((k+1)/(double)n<=deck.setting?m.brace:m.shaft,c.add(9*((k+.5)/n-.5),.56,2),7./n,.35,.88);
        }
    }

    private void instruments() {
        // At most seven by seven detailed probes around the player and no
        // per-cell tickers. The main indication is computed once per packet.
        int eyeX=(int)round((s.eye.x-deck.origin.x)/16);
        int eyeZ=(int)round((s.eye.z-deck.origin.z)/16);
        int near=s.inset?1:3;
        if (s.inset) eyeX=eyeZ=deck.size/2;
        for (int z=max(0,eyeZ-near);z<=min(deck.size-1,eyeZ+near);z++)
            for (int x=max(0,eyeX-near);x<=min(deck.size-1,eyeX+near);x++) {
                var p=deck.grid[z*deck.size+x];
                if (p==null || !p.covered() || !close(p.lid(),72)) continue;
                double ratio=unit(p.heat()/(double)deck.limit);
                if (!p.adjustable() && p.count()==0 && ratio<.08 && p.kind()!=7 && p.kind()!=8) continue;
                if (!lid(p)) continue;
                var q=p.lid().add(-5.7,.24,0);
                m.box(m.frame,q,1.85,.42,12.1);
                if (ratio>0) {
                    var hot=ratio>.75?BodyMesh.light(0xffff8c52):m.edge;
                    m.box(hot,q.add(0,.31,5.55*(1-ratio)),1.12,.21,11.1*ratio);
                }
                if (p.adjustable()) {
                    var foot=p.lid().add(0,.21,0);
                    var stop=foot.add(0,.74+p.setting()*.045,0);
                    m.box(m.frame,foot,5.1,.4,5.1);
                    m.box(m.shaft,foot.lerp(stop,.5),1.9,stop.y-foot.y,1.9);
                    m.box(m.edge,stop,3.4,.4,3.4);
                    if (p.kind()==3) m.box(m.brace,stop.add(0,.34,0),.94,.28,2.6);
                } else if (p.kind()==7) {
                    var at=p.lid().add(0,.3,0);
                    m.box(m.frame,at,5,.5,8.3);
                    if (p.wet()) m.box(m.brace,at.add(-1,.4,0),.97,.33,6.6);
                    if (p.boiling()) m.box(BodyMesh.light(0xffd1ead9),at.add(1,.44,0),1.25,.41,6.6);
                    m.box(m.edge,at.add(0,.55,3.5),min(4,.58*p.setting()),.38,.52);
                } else if (p.kind()==8) {
                    var at=p.lid().add(0,.35,-4);
                    m.box(m.frame,at,9,.56,1.91);
                    m.box(p.input()?m.edge:m.shaft,at.add(-3.65,.48,0),1,.45,1.5);
                    m.box(p.output()?m.brace:m.shaft,at.add(3.65,.48,0),1,.45,1.5);
                    m.box(m.edge,at.add((unit(p.setting()/100.)-.5)*5,.43,0),.62,.44,1.1);
                }
                for (int i=0;i<p.count();i++)
                    m.box(m.edge,p.lid().add(5.4,.35,2.7*(i-1)),1.2,.64,1.45);
            }
    }

    private void service(Rack rack,int bay) {
        Transfer active=null;
        for (var t:visits) if (t.rack()==rack && (active==null || t.pulse().serial()>active.pulse().serial()))
            active=t;
        double progress=active==null?1:active.pulse().fraction(now,partial);
        if (active==null && !close(rack.top(),192) && !close(deck.origin,200)) return;
        boolean allowed=active==null || CraneReach.valid(s.master,active);
        var height=allowed?state.flight(s.master,rack,active,bay):null;
        if (close(rack.top(),135)) sockets(rack,height!=null && progress<.82?active:null);
        if (height==null) return;
        if (active==null) {
            var grab=new Vec3(rack.top().x,height.travel(),rack.top().z);
            bridge(new CraneReach(grab,grab.add(0,height.rail()-height.travel(),0),0,0,0,false),rack);
            return;
        }
        var line=CraneReach.sample(active,progress,height.travel(),height.rail());
        doors(active,line);
        if (!close(line.at(),288) && !close(line.girder(),288)) return;
        bridge(line,rack);
        if (line.carrying()) {
            double t=active.source()==null?during(progress,.29,.42):active.target()==null?1-during(progress,.66,.78):1;
            s.item(active.pulse().item(),line.at(),(float)(3.1+1.4*t),false);
        } else if (progress<.29 && active.source()==null) {
            var p=rack.socket(active.pulse().slot());
            // The snapshot already debited this particular piece. Preserve it
            // between the confirmed visit and pickup, clear of any next stack.
            boolean next=rack.occupied(active.pulse().slot());
            double t=during(progress,.245,.29);
            s.item(active.pulse().item(),p.add(0,next?1.8:1.8*t,0),3.1f,t<.25);
        } else if (progress>=.78 && progress<.82 && active.target()==null) {
            var p=rack.socket(active.pulse().slot());
            s.item(active.pulse().item(),p.add(0,1.8*(1-during(progress,.78,.82)),0),3.1f,true);
        } else if (progress<.29 && active.source()!=null && line.first()>.03)
            s.item(active.pulse().item(),active.start().add(0,-2.9*(1-line.first()),0),4.5f,false);
        else if (progress>=.78 && active.target()!=null && line.second()>.03)
            s.item(active.pulse().item(),active.end().add(0,-2.9*(1-line.second()),0),4.5f,false);
    }

    private void sockets(Rack rack,Transfer incoming) {
        var top=rack.top();
        m.box(m.frame,top.add(0,.17,0),15.62,.34,13.5);
        for (int k=0;k<8;k++) {
            var p=rack.socket(k);
            m.box(m.shaft,p.add(0,-.64,0),3.11,.27,4.76);
            m.box(k<4?m.edge:m.brace,p.add(0,-.53,k<4?-2.6:2.6),2.98,.37,.4);
            boolean enRoute=incoming!=null && incoming.pulse().type().equals("rbmk_unload")
                    && k==incoming.pulse().slot() && incoming.pulse().item().equals(rack.slots()[k]);
            if (rack.occupied(k) && !enRoute) s.item(rack.slots()[k],p,3.2f,true);
        }
    }

    private void doors(Transfer t,CraneReach hand) {
        if (t.source()!=null) hatch(t.source(),hand.first());
        if (t.target()!=null) hatch(t.target(),hand.second());
    }

    private void hatch(Probe p,double aperture) {
        if (!p.hatch() || !close(p.lid(),189)) return;
        // Split over the native retained lid. Never substitute an animated
        // glass hole for a sealed column or a boiler.
        var centre=p.lid().add(0,.19,0);
        m.box(m.frame,centre,8.1,.33,8.08);
        for (int side:new int[]{-1,1}) {
            double leaf=3.92-3.26*aperture;
            var at=centre.add(side*(3.96-.5*leaf),.41,0);
            m.box(m.shaft,at,leaf,.48,7.9);
            m.box(m.edge,at.add(-side*(.5*leaf-.31),.31,0),.42,.19,6.94);
        }
    }

    private void bridge(CraneReach hand,Rack rack) {
        var q=hand.girder();
        var p=hand.at();
        // The bridge covers just this bay and its real receiving rack.
        var span=CraneReach.Span.of(deck.route,rack);
        double west=span.west(),east=span.east(),near=span.near(),far=span.far();
        // A cantilever at the receiving rack supports both tracks. The
        // centre stays open for all eight drawers and the travelling load.
        var foot=rack.top();
        double rise=q.y-3.45-foot.y;
        for (int side:new int[]{-1,1}) {
            var post=foot.add(side*7.52,.5*rise,0);
            m.box(m.frame,post,.84,rise,1.6);
            m.box(m.edge,post.add(0,-.5*rise+.52,0),.95,1.04,4.38);
            double end=side<0?west:east;
            m.box(m.shaft,new Vec3((post.x+end)*.5,q.y-3.46,post.z),abs(post.x-end)+1.2,1.37,1.94);
        }
        for (double x:new double[]{west,east}) {
            m.box(m.frame,new Vec3(x,q.y-2.1,(near+far)/2),2,1.45,far-near+8);
            m.box(m.edge,new Vec3(x,q.y-1.24,(near+far)/2),.94,.34,far-near+7.6);
            m.box(m.shaft,new Vec3(x,q.y,q.z),3.8,2.13,7.98);
        }
        for (int sign:new int[]{-1,1}) {
            var rail=new Vec3((west+east)/2,q.y,q.z+2.8*sign);
            m.box(m.frame,rail,east-west,1.82,1.6);
            m.box(m.edge,rail.add(0,1,0),east-west,.33,.51);
        }
        m.box(m.shaft,q,8,3.5,8.77);
        m.box(m.edge,q.add(0,2,0),6,.5,6);
        var latch=p.add(0,4.54,0);
        m.box(m.frame,latch,5.4,1.6,4.1);
        for (int side:new int[]{-1,1}) {
            var anchor=q.add(side*1.9,-1.75,0);
            var shoe=latch.add(side*1.9,.72,0);
            m.box(m.edge,anchor.lerp(shoe,.5),.31,anchor.y-shoe.y,.31);
            var finger=latch.add(side*(2.5+.8*(1-hand.jaws())),-2.34,0);
            m.box(m.shaft,finger,.59,4.9,1.1);
            m.box(m.edge,finger.add(-side*.34,-2.44,0),1.2,.5,1.28);
        }
    }

    private void cooling(ActivityPulse pulse) {
        var at=PhysicalRoute.cell(pulse.to()).add(0,8.85,0);
        if (!close(at,185)) return;
        var t=pulse.fraction(now,partial);
        s.ring(m.frame,at,X,Z,5.6,1.34,1.5);
        s.wheel(m.shaft,at,X,Z,4.7,1.14,s.quiet?0:TAU*ease(t),0);
        double f=unit(pulse.value()/1000.);
        s.arc(m.brace,at.add(0,.81,0),X,Z,5.6,.64,.21,0,TAU*f,12);
    }
}
