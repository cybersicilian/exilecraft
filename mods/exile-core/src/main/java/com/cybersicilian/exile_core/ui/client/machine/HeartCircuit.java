package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import net.minecraft.world.phys.Vec3;

/** Channeling can align the valves but cannot take an offering. The
 * native chalices own retained levels, the caster owns any refund, and
 * the native casting renderer owns the participant and sign. */
final class HeartCircuit extends TableMotion {
    private final java.util.List<PassCargo.Rack> offerings;
    private final int measure,mask,selected,paid,teeth;
    private final boolean channel;
    private final long ended;
    private final double pressure;
    private final BodyMesh.Finish light;

    HeartCircuit(ActivityState a,Job job) {
        super(a,job,StationKind.HEARTBLOOD_ALTAR);
        offerings=picks.stream().map(pick -> {
            var tray=new PassCargo.Rack(pick.lots().size());
            pick.lots().forEach(tray::add);
            return tray;
        }).toList();
        var q=a.sample;
        measure=q.getInt("measure");
        mask=q.getInt("mask")&15;
        channel=q.getBoolean("channeling") && a.status.equals("channel") && !q.getString("rite").isBlank();
        selected=channel?q.getInt("selected")&mask:0;
        ended=q.contains("ended")?q.getLong("ended"):-1;
        int diff=q.getInt("before")&~q.getInt("after")&15;
        paid=a.status.equals("done") && diff==q.getInt("spent_cups")?diff:0;
        pressure=q.getBoolean("free")?1:a.fill("drawn","due");
        var school=q.getString("school");
        teeth=switch(school) {
            case "fire" -> 3;
            case "nature","blood" -> 5;
            case "lightning","ice" -> 6;
            case "holy" -> 8;
            case "evocation","eldritch" -> 7;
            case "artifice" -> 10;
            default -> 4;
        };
        light=BodyMesh.light(switch(school) {
            case "ice" -> 0xff85d9ff;
            case "nature" -> 0xff93d689;
            case "lightning" -> 0xffe8e6ad;
            case "fire" -> 0xffff9849;
            case "holy" -> 0xfff8d58a;
            case "evocation" -> 0xffaeadec;
            case "eldritch" -> 0xff51909b;
            case "ender" -> 0xffad85d3;
            case "artifice" -> 0xff99cdce;
            default -> 0xffdd3449;
        });
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        transfers(f);
        var stop=f.latest("rite_stop");
        var done=f.latest("rite_done");
        boolean abort=stop!=null && stop.start()==ended && cell.equals(stop.from()) && !channel;
        boolean success=done!=null && done.start()==ended && done.count()==1 && done.value()==paid
                && cell.equals(done.from()) && !channel;
        double u=channel?a.phase(f.tick,f.partial):-1;
        double alignment=u<0?0:during(u,0,.32);
        if (abort) alignment=1-during(stop.fraction(f.tick,f.partial),0,.9);
        if (success) alignment=1-during(done.fraction(f.tick,f.partial),.45,1);
        for (int i=0;i<4;i++) cup(f,i,u,success);
        if (alignment>0) {
            // The inlay tightens around the altar rather than hovering above
            // its offering cells. Only the native sign depicts a recipient.
            double phase=f.reduced?0:alignment*PI/teeth;
            var axis=centre.add(0,.42+.44*alignment,0);
            for (int i=0;i<teeth;i++) {
                double angle=TAU*i/teeth+phase;
                var d=radial(X,Z,angle);
                var end=axis.add(d.scale(7.45));
                var other=axis.add(radial(X,Z,angle+TAU/teeth).scale(7.45));
                var mat=abort?f.m.shaft:i<teeth*pressure?light:f.m.edge;
                f.m.rod(mat,end,other,.126);
                f.m.rod(f.m.edge,end,end.add(d.scale(1.61*alignment)),.196);
            }
        }
        double t=phase(f.tick,f.partial);
        if (t>=0) assemble(f,t);
        return CarrierPose.replaced();
    }

    private void cup(WorkshopFrame f,int i,double channelPhase,boolean success) {
        int bit=1<<i;
        var anchor=f.at("chalice_"+i);
        // A chalice centre is inset two pixels from the centre of its cell.
        var point=new Vec3(8+(anchor.x-8)*.875,26,8+(anchor.z-8)*.875);
        boolean armed=(selected&bit)!=0 && channelPhase>=0;
        double factor=armed?during(channelPhase,0,.36):0;
        ActivityPulse debit=null;
        for (var e:f.events) {
            if (e.slot()!=i || e.count()<=0 || measure<=0 || e.count()>measure) continue;
            boolean entered=e.type().equals("cup_in");
            var pos=entered?e.to():e.from();
            if (pos==null || !PhysicalRoute.cell(pos).equals(anchor)) continue;
            if (e.type().equals("rite_paid") && success && e.start()==ended && cell.equals(e.to())
                    && e.count()==measure && e.value()==paid && (paid&bit)!=0) debit=e;
            if (entered || e.type().equals("cup_out")) {
                double v=e.fraction(f.tick,f.partial);
                factor=max(factor,stroke(v,0,.22,.56,1));
            }
        }
        if (debit!=null) {
            double v=debit.fraction(f.tick,f.partial);
            factor=1-during(v,.55,1);
            // A new refill owns the same physical well immediately.
            if ((mask&bit)==0 && !(a.sample.getInt("partial_slot")==i && a.sample.getInt("partial")>0)) {
                double flowing=3.82*(1-during(v,0,.5));
                if (flowing>.01) f.m.post(BodyMesh.light(0xff943344),point,26,26+flowing,4.42);
            }
            var inner=f.at("heart");
            var floor=new Vec3(point.x,16.98,point.z);
            // The channel is cut into the TOP of the floor, never the
            // interior cell centre. The visible trace follows its two legs.
            double channelX=inner.x+(i%2==0?-.28:.28);
            var corner=new Vec3(channelX,16.98,point.z);
            var terminal=new Vec3(channelX,16.98,inner.z+(i<2?-.28:.28));
            track(f,floor,corner,v,.05,.44);
            track(f,corner,terminal,v,.44,.86);
        }
        if (factor>.001) {
            var valve=point.add(0,3.96,0);
            f.s.ring(armed?f.m.edge:light,valve,X,Z,5.78,.22,.31);
            var n=radial(X,Z,PI*i*.5+factor*PI*.5);
            f.m.rod(f.m.brace,valve.add(n.scale(5.7)),valve.add(n.scale(6.9)),.225);
        }
    }

    private void track(WorkshopFrame f,Vec3 p,Vec3 q,double t,double from,double to) {
        double head=during(t,from,to);
        double tail=during(t,from+.14,to+.14);
        if (head>tail+.001) f.m.rod(light,p.lerp(q,tail),p.lerp(q,head),.21);
    }

    private void assemble(WorkshopFrame f,double t) {
        double rise=during(t,0,.37);
        var focus=f.at("work");
        for (int i=0;i<picks.size();i++) {
            var piece=picks.get(i);
            var p=piece.centre().add(0,2.24+rise,0);
            var dest=focus.add(piece.centre().subtract(centre).scale(.37));
            double scale=1-during(t,.38,.62);
            if (scale>.001) {
                var foot=p.lerp(dest,during(t,.2,.54));
                f.m.rod(f.m.edge,piece.centre(),foot,.126*scale);
                f.m.box(f.m.edge,foot.add(0,-.1,0),1.67*scale,.2,1.67*scale);
                offerings.get(i).draw(f,foot,1.5*scale,1.5*scale,1.49*scale);
            }
        }
        if (!output.empty() && t>=.62) {
            var foot=focus.lerp(f.at("release"),during(t,.61,.9));
            f.s.ring(f.m.edge,foot,X,Z,1.78,.27,.32);
            f.m.box(f.m.brace,foot.add(0,-.145,0),2.94,.29,2.94);
            f.m.post(f.m.edge,foot,centre.y,foot.y-.29,.24);
            output.draw(f,foot,2.8,2.8,1.8*stroke(t,.62,.71,.9,1));
        }
    }
}
