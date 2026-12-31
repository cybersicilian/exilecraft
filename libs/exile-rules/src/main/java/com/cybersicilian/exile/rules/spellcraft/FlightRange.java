package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.scene.V3;
import java.util.ArrayList;
import java.util.List;

/** A deterministic practice field in local coordinates. No level, living entity or inventory access. */
public final class FlightRange implements FlightField {
    public enum Target { DUMMY, MOVING, GROUP, COVER }
    // A standing player launches an Ars projectile 0.1 below the eyes. Practice against a 0.6 × 1.95 target.
    public static final V3 ORIGIN = new V3(0,1.52,0);
    private static final double WIDTH=.30, HEIGHT=.975;
    public static Target course(Flight flight) {
        if(flight.has(Flight.Mod.CHAIN) || flight.has(Flight.Mod.SEEK_WEAKEST)
                || flight.has(Flight.Mod.AVOID_ALLIES))return Target.GROUP;
        if(flight.has(Flight.Mod.INTERCEPT))return Target.MOVING;
        return flight.form()==Flight.Form.SERPENT ? Target.COVER : Target.DUMMY;
    }
    public static final V3 AIM = new V3(0,0,1);
    private final int distance;
    private final Target target;
    private final FlightPath path;
    private final List<Contact> results = new ArrayList<>();
    private final List<V3> shifts = new ArrayList<>(List.of(V3.ZERO,V3.ZERO,V3.ZERO));
    private final List<Body> bodies = new ArrayList<>();
    private int last = -1;
    private final int[] hits={-1,-1,-1};
    public FlightRange(Flight flight, FlightPath.Glyphs base, int distance, Target target) {
        this.distance = Math.clamp(distance,4,32);
        this.target = target;
        path = new FlightPath(flight,ORIGIN,AIM,base);
        update();
    }
    public List<FlightPath.Trace> step() {
        var traces = path.step(this);
        update();
        return traces;
    }
    public int age() { return path.age(); }
    public int lastHit() { return last; }
    public int lastHit(int id) { return id>=0 && id<hits.length ? hits[id] : -1; }
    public int distance() { return distance; }
    public List<Body> bodies() { return List.copyOf(bodies); }
    public List<Contact> results() { return List.copyOf(results); }
    public boolean done() { return path.done(); }
    private void update() {
        bodies.clear();
        double x = target==Target.MOVING ? 1.75*Math.sin(age()*.108) : 0;
        double next = target==Target.MOVING ? 1.75*Math.sin((age()+1)*.108) : x;
        bodies.add(new Body(0,new V3(x,HEIGHT,distance).add(shifts.get(0)),
                new V3(next-x,0,0),WIDTH,HEIGHT,20,true,false));
        if (target == Target.GROUP) {
            bodies.add(new Body(1,new V3(1.9,HEIGHT,distance+2).add(shifts.get(1)),V3.ZERO,WIDTH,HEIGHT,6,true,false));
            bodies.add(new Body(2,new V3(-1.65,HEIGHT,distance-2).add(shifts.get(2)),V3.ZERO,WIDTH,HEIGHT,16,false,true));
        }
    }

    @Override public Contact wall(V3 a,V3 b) {
        Contact wall = null;
        if (target==Target.COVER && a.z()!=b.z()) {
            double u = (distance*.5-a.z())/(b.z()-a.z());
            V3 p = a.lerp(b,u);
            if (u>=0 && u<=1 && Math.abs(p.x())<.84 && p.y()>=0 && p.y()<=2)
                wall=new Contact(-1,p,new V3(0,0,Math.signum(a.z()-b.z())));
        }
        if (a.y()>=0 && b.y()<0) {
            V3 ground=a.lerp(b,a.y()/(a.y()-b.y()));
            if (wall==null || ground.sub(a).length()<wall.point().sub(a).length())
                return new Contact(-1,ground,new V3(0,1,0));
        }
        return wall;
    }
    @Override public List<Body> nearby(V3 at,double radius) {
        return bodies.stream().filter(b -> b.center().sub(at).length()<=radius).toList();
    }
    @Override public boolean resolve(Contact hit) {
        results.add(hit);
        if (!hit.solid()) {
            last=age();
            if(hit.id()<hits.length)hits[hit.id()]=last;
        }
        return true;
    }
    @Override public void pull(Body b, V3 impulse) { shifts.set(b.id(),shifts.get(b.id()).add(impulse)); }
}
