package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** The kept pot owns its liquid, map and tipping animation. A feed is a
 * committed portion, never inferred from a positive cistern balance. */
final class Ladle implements WorkRig {
    private static final BlockPos POT=new BlockPos(1,0,0);
    private static final BlockPos HEARTH=POT.below();
    private final ActivityState a;
    private final double surface;
    private final boolean immersed,installed;
    private final int thirds;
    private final String bellows;

    Ladle(ActivityState a) {
        this.a=a;
        var q=a.sample;
        installed=q.getBoolean("occupied");
        thirds=q.getInt("thirds");
        surface=q.getFloat("surface");
        immersed=installed && q.getBoolean("liquid") && thirds>=1 && thirds<=3
                && Double.isFinite(surface) && surface>=7 && surface<=14.01;
        bellows=a.route.model()+"_bellows";
    }

    private ActivityPulse pump(long now) {
        ActivityPulse best=null;
        for (var e:a.events(now)) if ((e.type().equals("vat_heat") || e.type().equals("vat_fan"))
                && e.count()==1 && HEARTH.equals(e.from()) && POT.equals(e.to())
                && (best==null || e.serial()>best.serial())) best=e;
        return best;
    }

    @Override public float slide(String model,long tick,float partial) {
        if (!model.equals(bellows)) return Float.NaN;
        var e=pump(tick);
        return !installed || e==null?0:(float)(2*stroke(e.fraction(tick,partial),0,.46,.56,.96));
    }

    @Override public boolean replaces(String model) {
        // The previous hot and working overlays can both address one mesh.
        return model.endsWith("_fire");
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        if (!installed) return CarrierPose.PARKED;
        var air=pump(f.tick);
        double blast=air==null?0:stroke(air.fraction(f.tick,f.partial),.27,.51,.72,1);
        double fire=a.sample.getBoolean("heated")?.58+.42*blast:.63*blast;
        if (fire>0) {
            var hearth=f.at("hearth").add(0,-4.6,8.21);
            double h=7.27*fire;
            for (int i=-1;i<=1;i++) {
                double y=h*(1-.31*abs(i));
                f.m.box(BodyMesh.light(0xffdc632e),hearth.add(4*i,y*.5,0),3.42,y,.34);
            }
        }
        var q=a.sample;
        if (q.getInt("pumps")>0) {
            var scale=f.at("hearth").add(7,-4,8.41);
            f.s.meter(scale,scale.add(0,7,0),a.fill("heat","pumps"),f.m.brace,f.m.edge,.79);
        }
        var tip=f.latest("vat_tip");
        if (tip!=null && POT.equals(tip.from()) && tip.count()>0) {
            double up=1-during(tip.fraction(f.tick,f.partial),.8,1);
            return new CarrierPose(0,Y.scale(8*up),0,0);
        }
        ActivityPulse stir=null,feed=null,vial=null;
        for (var e:f.events) {
            if (e.count()<=0) continue;
            switch(e.type()) {
                case "vat_stir","vat_reverse","vat_ladle" -> {
                    if (POT.equals(e.to()) && POT.equals(e.from()) && (stir==null || e.serial()>stir.serial())) stir=e;
                }
                case "vat_feed" -> {
                    if (POT.equals(e.to()) && e.item()!=null && (feed==null || e.serial()>feed.serial())) feed=e;
                }
                case "vat_fill" -> {
                    if (immersed && POT.equals(e.to()) && q.getBoolean("plain") && e.slot()>=0
                            && e.value()==thirds && e.count()==thirds-e.slot()) water(f,e);
                }
                case "vat_vial" -> {
                    if (e.count()==1 && e.item()!=null && POT.equals(e.from()) && (vial==null || e.serial()>vial.serial())) vial=e;
                }
                case "vat_draw","vat_effect" -> {
                    if (POT.equals(e.from()) && !f.reduced)
                        f.s.ring(f.m.edge,f.at("vat").add(0,8.36,0),X,Z,4.5,.22,.3);
                }
                default -> { /* A courier, spared ingredient or recipe summary is not another issue. */ }
            }
        }
        if (vial!=null) vial(f,vial);
        if (!immersed) return CarrierPose.PARKED;
        double park=f.limit("park_deg");
        if (feed!=null) {
            double u=feed.fraction(f.tick,f.partial);
            ingredients(f,feed,u);
            if (u<.93) return CarrierPose.turned(park*stroke(u,0,.16,.81,.93));
        }
        if (stir==null) return CarrierPose.PARKED;
        double u=stir.fraction(f.tick,f.partial);
        double depth=stroke(u,0,.24,.77,1);
        double sign=stir.type().equals("vat_reverse")?-1:1;
        double angle=sign*min(8,f.limit("arc_deg"))*sin(TAU*during(u,.19,.82));
        // Arm length is 14 px. Counter the rise of its centre as it rocks,
        // then dip 0.42 px below the measured surface. The bowl stays
        // inside the 12 px iron mouth even at the lowest plain-water level.
        double drop=depth*(16-surface+.42+14*(1-cos(toRadians(angle))));
        var pin=f.at("pivot");
        if (drop>.01) {
            f.m.post(f.m.shaft,pin,pin.y-drop,pin.y,.46);
            f.m.post(f.m.edge,pin,pin.y-drop,pin.y-drop+.54,.71);
        }
        return new CarrierPose((float)angle,Y.scale(-drop),0,0);
    }

    private void ingredients(WorkshopFrame f,ActivityPulse newest,double u) {
        if (u>=.81) return;
        var rack=new PassCargo.Rack(16);
        for (var e:f.events) if (e.type().equals("vat_feed") && e.start()==newest.start()
                && e.count()>0 && e.item()!=null && POT.equals(e.to()))
            rack.add(new Goods(e.sample(),e.count()));
        var lip=f.at("lip");
        double open=stroke(u,.09,.18,.31,.4);
        var inlet=f.at("inlet");
        for (int side:new int[]{-1,1}) {
            double w=1.45-1.33*open;
            f.m.box(f.m.brace,inlet.add(side*(1.45-w*.5),-1.67,0),w,.34,2.92);
        }
        double fall=during(u,.18,.58);
        var p=f.on("feed",fall*fall).lerp(new Vec3(lip.x,surface+1.5,lip.z),during(u,.58,.74));
        double fade=1-during(u,.72,.81);
        rack.draw(f,p.add(0,-1.5,0),2.56,2.56,2.88*fade);
    }

    private void water(WorkshopFrame f,ActivityPulse e) {
        double u=e.fraction(f.tick,f.partial);
        var spout=f.at("vat").add(-3.8,10.6,-2.4);
        var end=new Vec3(spout.x,surface,spout.z);
        var head=spout.lerp(end,during(u,0,.29));
        var tail=spout.lerp(end,during(u,.67,1));
        if (head.y<tail.y) f.m.rod(BodyMesh.light(0xff549acd),tail,head,.17+.05*e.count());
    }

    private void vial(WorkshopFrame f,ActivityPulse e) {
        double u=e.fraction(f.tick,f.partial);
        var item=e.sample();
        if (item.isEmpty()) return;
        // The inner part of the route belongs to the ladle. The manual
        // catch engages outside its z=11.68 swept rim.
        var p=f.at("release").add(0,-6.2,2.2).lerp(f.at("bin"),during(u,.18,.88));
        var rest=p.add(0,-1.21,0);
        f.m.box(f.m.brace,rest,2.45,.22,2.45);
        var end=f.at("bin");
        f.m.rod(f.m.edge,end.add(0,-1.21,0),rest,.18);
        double size=2.2*stroke(u,0,.18,.88,1);
        f.article(new Goods(item,1),rest.add(0,.11+size*.5,0),size);
    }
}
