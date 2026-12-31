package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormLook;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * A rig extends one installed moving model. Points are in controller-local blocks, in
 * the pattern's zero turn. The signature pivot and stroke are in model pixels, as in
 * FormLook. Resource packs can author hardware, never choose an NBT path or an action.
 */
record WorkingBook(Map<String,Site> sites) {
    record Metals(ResourceLocation frame,ResourceLocation shaft,ResourceLocation edge,ResourceLocation brace) {
        List<ResourceLocation> sheets() { return List.of(frame,shaft,edge,brace); }
    }

    sealed interface Drive permits Sieve,Press {
        Direction.Axis axis();
    }

    /** The centre is the upper face of the woven screen at its middle opening.
     * All coordinates are relative to the suspended tray at rest. */
    record Weave(Vec3 centre,int columns,int rows,double pitchX,double pitchZ,double gapX,double gapZ,
                 double release,double spread,double fall) {
        int capacity() { return columns*rows; }
        double clearance() { return min(gapX,gapZ)*.5; }
    }

    /** Near and far studs are opposite corners of the hanging tray at rest. */
    record Sieve(Vec3 axle,Vec3 joint,Vec3 rear,Vec3 front,double ceiling,double bracket,
                 double eccentric,double handle,Vec3 drawer,Weave weave) implements Drive {
        public Direction.Axis axis() { return Direction.Axis.X; }
        double rope() { return ceiling-rear.y; }
        double rod() { return hypot(axle.x-joint.x,axle.y-eccentric-joint.y); }
        double cx() { return (rear.x+front.x)*.5; }
        double cz() { return (rear.z+front.z)*.5; }
    }

    /** The die sits directly below the existing moving ram. Electrodes straddle it. */
    record Press(Vec3 bed,double shoulder,double dieWidth,double dieHeight,double pad,
                 double spacing,double tips,double crown,double heat,int colour) implements Drive {
        public Direction.Axis axis() { return Direction.Axis.Y; }
    }

    record Site(String body,String carrier,String part,Vec3 pivot,double swing,double scale,
                Metals metals,Drive drive,List<ChamberGlass> glass) {
        boolean fits(String model, FormLook.Signature s, float factor) {
            return body.equals(model) && carrier.equals(s.model()) && part.equals(s.part())
                    && s.motion()==FormLook.Motion.SLIDE && s.axis()==drive.axis()
                    && same(pivot.x,s.px()) && same(pivot.y,s.py()) && same(pivot.z,s.pz())
                    && same(swing,s.swing()) && same(scale,s.scale()) && factor<=1;
        }

        private static boolean same(double a,double b) { return abs(a-b)<.00001; }
    }

    static WorkingBook parse(Map<String,JsonObject> assemblies) {
        var result = new HashMap<String,Site>();
        assemblies.forEach((id,data) -> {
            if (!data.has("working_parts")) return;
            try {
                var site=site(object(data,"working_parts"));
                check(data.has("machines") && !array(data,"machines").isEmpty(),"A physical carrier needs a machine");
                double gear=number(data,"speed",.01,20,1);
                check(gear==floor(gear),"One paid operation must return the carrier to rest");
                var clock=value(Clock.class,text(data,"clock","auto"));
                check(clock==Clock.AUTO || clock==Clock.BATCH,"A physical carrier needs a batch clock");
                result.put(id,site);
            } catch (RuntimeException ex) {
                throw new IllegalArgumentException("Invalid working parts in "+id+" — "+ex.getMessage(),ex);
            }
        });
        return new WorkingBook(Map.copyOf(result));
    }

    private static Site site(JsonObject o) {
        fields(o,"body","carrier","part","pivot","swing","scale","stock","suspension","press","glass");
        String part=string(o,"part");
        check(part.matches("[a-z0-9_]+"),"Expected a named moving part");
        var stock=object(o,"stock");
        fields(stock,"frame","shaft","edge","brace");
        var metals=new Metals(texture(stock,"frame"),texture(stock,"shaft"),texture(stock,"edge"),texture(stock,"brace"));
        double swing=number(o,"swing",-32,32);
        check(o.has("suspension")!=o.has("press"),"Choose one mechanism per carrier");
        var pivot=point(o,"pivot",256);
        Drive drive=o.has("suspension") ? sieve(object(o,"suspension"),swing)
                : press(object(o,"press"),pivot,swing);
        return new Site(identifier(string(o,"body")),identifier(string(o,"carrier")),part,pivot,
                swing,number(o,"scale",.01,8,1),metals,drive,ChamberGlass.parse(o));
    }

    private static Sieve sieve(JsonObject o,double swing) {
        fields(o,"axle","joint","rear","front","ceiling","bracket","eccentric","handle","drawer","weave");
        var s=new Sieve(point(o,"axle",16),point(o,"joint",16),point(o,"rear",16),point(o,"front",16),
                number(o,"ceiling",-16,16),number(o,"bracket",0,.8),number(o,"eccentric",.01,.4),
                number(o,"handle",.04,.8),point(o,"drawer",16),weave(object(o,"weave")));
        check(swing>0 && s.rope()>.15 && abs(s.front.y-s.rear.y)<.0001
                && s.front.x-s.rear.x>.3 && s.front.z-s.rear.z>.18,"Invalid tray suspension");
        check(s.joint.x>s.cx() && s.axle.x>s.joint.x+s.handle && s.handle>s.eccentric
                && s.joint.z>s.front.z && s.joint.z>s.axle.z && s.drawer.y<s.joint.y,"Invalid drive clearance");
        var grid=s.weave();
        var c=grid.centre();
        double halfX=grid.columns()*grid.pitchX()*.5, halfZ=grid.rows()*grid.pitchZ()*.5;
        check(c.x-halfX>=s.rear.x && c.x+halfX<=s.front.x && c.z-halfZ-.032>=s.rear.z
                && c.z+halfZ<=s.front.z && c.y<s.rear.y && c.y>s.drawer.y+.18,"Weave outside tray");
        // The two circles must have two intersections through the whole revolution.
        double d=hypot(s.axle.x-s.joint.x,s.axle.y-s.joint.y-s.rope());
        check(d-s.eccentric>abs(s.rod()-s.rope())+.001 && d+s.eccentric<s.rod()+s.rope()-.001,
                "Rod reaches a dead centre");
        for (int i=0;i<=128;i++) {
            var p=DrivenPose.sieve(s,i/128.);
            check(abs(p.slide())<=swing/16 && p.rise()>=-.00001 && p.rise()<s.rope()*.5,
                    "Carrier exceeds the installed stroke");
        }
        return s;
    }

    private static Weave weave(JsonObject o) {
        fields(o,"centre","columns","rows","pitch","opening","release","spread","fall");
        var pitch=array(o,"pitch");
        var gap=array(o,"opening");
        check(pitch.size()==2 && gap.size()==2,"Expected X and Z spacings");
        var w=new Weave(point(o,"centre",16),integer(o,"columns",1,15),integer(o,"rows",1,15),
                decimal(pitch.get(0),.04,1),decimal(pitch.get(1),.04,1),
                decimal(gap.get(0),.02,1),decimal(gap.get(1),.02,1),
                number(o,"release",.01,.9),number(o,"spread",0,.95),number(o,"fall",.04,.9));
        check((w.columns&1)==1 && (w.rows&1)==1 && w.capacity()<=81 && w.gapX<w.pitchX && w.gapZ<w.pitchZ,
                "Expected an open, centred weave");
        check(w.release+w.spread+w.fall<=1.0000001,"Material still falling after recovery");
        return w;
    }

    private static Press press(JsonObject o,Vec3 pivot,double swing) {
        fields(o,"bed","shoulder","die_width","die_height","pad","spacing","tips","crown","heat","colour");
        String colour=string(o,"colour");
        check(colour.matches("[a-fA-F0-9]{6}"),"Expected RGB light colour");
        var s=new Press(point(o,"bed",16),number(o,"shoulder",-16,16),number(o,"die_width",.35,4),
                number(o,"die_height",.05,1),number(o,"pad",.04,2),number(o,"spacing",.3,4),
                number(o,"tips",-16,16),number(o,"crown",-16,16),number(o,"heat",0,1),Integer.parseInt(colour,16));
        check(swing<0 && s.shoulder<=pivot.y/16 && abs(s.bed.x-pivot.x/16)<.0001
                && abs(s.bed.z-pivot.z/16)<.0001,"Ram is not centred over its bed");
        check(s.shoulder+swing/16-s.dieHeight>=s.bed.y+s.pad+.04
                && s.spacing>s.dieWidth*.5+.17 && s.crown>s.tips+.22 && s.tips>s.bed.y+s.pad+.08,
                "Ram, electrodes or workpiece do not clear the bed");
        return s;
    }

    static Vec3 point(JsonObject o,String key,int limit) {
        var a=array(o,key);
        check(a.size()==3,"Expected three coordinates for "+key);
        return new Vec3(decimal(a.get(0),-limit,limit),decimal(a.get(1),-limit,limit),decimal(a.get(2),-limit,limit));
    }

    private static ResourceLocation texture(JsonObject o,String key) {
        var id=ResourceLocation.parse(identifier(string(o,key)));
        check(id.getPath().startsWith("textures/") && id.getPath().endsWith(".png"),"Invalid mechanical stock");
        return id;
    }
}
