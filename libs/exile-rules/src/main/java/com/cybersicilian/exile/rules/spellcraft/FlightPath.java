package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.scene.V3;
import com.cybersicilian.exile.rules.spellcraft.FlightField.Body;
import com.cybersicilian.exile.rules.spellcraft.FlightField.Contact;
import java.util.*;

import static com.cybersicilian.exile.rules.spellcraft.Flight.Form.*;
import static com.cybersicilian.exile.rules.spellcraft.Flight.Mod.*;
import static java.lang.Math.*;

/** A bounded volley, advanced one game tick at a time. All paths share a hit budget. */
public final class FlightPath {
    public static final int LIFE = 96, MAX_PATHS = 12, MAX_HITS = 12;
    public enum Mark { TRAVEL, BEAM, BEAT, BURST, STRIKE, TURN }
    public record Trace(int lane, V3 from, V3 to, Mark mark) {}
    public record Glyphs(int split, int pierce, int bounce, double speed, boolean sensitive) {
        public static final Glyphs PLAIN = new Glyphs(0, 0, 0, 1, false);
        public Glyphs {
            split = clamp(split, 0, 4); pierce = clamp(pierce, 0, 4); bounce = clamp(bounce, 0, 3);
            speed = Double.isFinite(speed) ? clamp(speed, .1/.75, 3) : 1;
        }
    }

    private static final V3 UP = new V3(0,1,0);
    private static double dot(V3 a, V3 b) { return a.x()*b.x() + a.y()*b.y() + a.z()*b.z(); }
    private static V3 unit(V3 v) { return v.length() < 1e-7 ? V3.ZERO : v.scale(1/v.length()); }
    private static V3 cross(V3 a, V3 b) {
        return new V3(a.y()*b.z()-a.z()*b.y(), a.z()*b.x()-a.x()*b.z(), a.x()*b.y()-a.y()*b.x());
    }

    private final Flight plan;
    private final Glyphs glyphs;
    private final V3 origin, right, up, forward;
    private final List<Ray> rays = new ArrayList<>();
    private final List<Trace> traces = new ArrayList<>();
    private final int count;
    private int tick, paths, hits;
    // Report the operation itself. A beat can also be a waiting mine, a turn can be
    // a disc, and hits on different rays do not prove a chain or penetration.
    private Flight.Mod demonstrated;
    public Optional<Flight.Mod> demonstrated() { return Optional.ofNullable(demonstrated); }
    private void observe(Flight.Mod mod) {
        if (demonstrated == null && plan.has(mod)) demonstrated = mod;
    }

    private final class Ray {
        final int id = paths++;
        final boolean shard;
        final double phase;
        final Set<Integer> struck = new HashSet<>();
        V3 pos, dir, offset = V3.ZERO;
        int bounces, pierce, chains, age, wait, drills;
        double lift, distance;
        boolean inbound, dead;
        Flight.Mod follow;
        Contact attached;
        Ray(V3 pos, V3 dir, double phase, boolean shard) {
            this.pos = pos; this.dir = unit(dir); this.phase = phase; this.shard = shard;
            if (shard) return;
            bounces = min(4, glyphs.bounce + (plan.has(BOUNCE) ? 2 : 0));
            pierce = min(5, glyphs.pierce + (plan.has(PIERCE) ? 2 : 0) + (plan.form() == LANCE ? 3 : plan.form() == ORB ? 1 : 0));
            chains = plan.has(CHAIN) ? 2 : 0;
            // Arc back through a standing target at the ten-block practice mark.
            lift = plan.form() == MORTAR ? .28 : 0;
        }
    }

    public FlightPath(Flight plan, V3 origin, V3 direction, Glyphs glyphs) {
        this.plan = plan; this.origin = origin; this.glyphs = glyphs;
        forward = unit(direction);
        if (forward.length() < .99) throw new IllegalArgumentException("Missing aim");
        right = unit(cross(abs(forward.y()) > .98 ? new V3(0,0,1) : UP, forward));
        up = unit(cross(forward, right));
        // Native Split adds lanes instead of multiplying a formation or recursively splitting its children.
        count = min(8, plan.width() + glyphs.split);
        for (int i = 0; i < count; i++) {
            double side = i - (count-1)*.5;
            double phase = i*2*PI/count;
            V3 aim = forward;
            if (plan.has(FAN)) aim = aim.add(right.scale(side*.2));
            else if (plan.has(SCATTER)) aim = aim.add(radial(phase + i*.48, .08 + .055*i));
            else if (i >= plan.width()) aim = aim.add(right.scale(.17*side));
            rays.add(new Ray(origin, aim, phase, false));
        }
    }
    public int age() { return tick; }
    public int hits() { return hits; }
    public boolean done() { return rays.isEmpty() || tick >= LIFE || hits >= MAX_HITS; }

    /** New fragments start on the following tick. No branch can recursively spend the whole tick. */
    public List<Trace> step(FlightField field) {
        if (done()) return List.of();
        tick++;
        traces.clear();
        int n = rays.size();
        for (int i = 0; i < n && hits < MAX_HITS; i++) move(field, rays.get(i));
        rays.removeIf(r -> r.dead);
        return List.copyOf(traces);
    }

    private V3 radial(double angle, double radius) {
        return right.scale(cos(angle)*radius).add(up.scale(sin(angle)*radius));
    }
    private boolean eligible(Ray r, Body b) {
        return !r.struck.contains(b.id()) && (!plan.has(AVOID_ALLIES) || !b.ally())
                && (!plan.has(SEEK_HOSTILE) || b.hostile());
    }

    private Body target(FlightField world, Ray r, double radius, boolean forwardOnly, boolean hostileOnly) {
        Body best = null;
        double score = Double.POSITIVE_INFINITY;
        for (Body b : world.nearby(r.pos, radius)) {
            if (!eligible(r,b) || hostileOnly && !b.hostile()) continue;
            V3 delta = b.center().sub(r.pos);
            double distance = delta.length();
            if (distance > radius || forwardOnly && dot(r.dir, delta) < 0) continue;
            double value = distance + (plan.has(SEEK_WEAKEST) ? b.health()*100 : 0);
            if (value > score || value == score && best != null && best.id() < b.id()) continue;
            if (world.wall(r.pos, b.center()) != null) continue;
            score = value;
            best = b;
        }
        return best;
    }
    private double speed(Ray r) {
        if (r.shard) return .96;
        double v = plan.form().speed * glyphs.speed;
        double factor = 1;
        if (plan.form() == COMET) factor *= 1 + .057*r.age;
        if (plan.form() == WISP) factor *= min(2, .54 + .065*r.age);
        if (plan.has(ACCELERATE)) factor *= 1 + .041*r.age;
        if (plan.has(DECELERATE)) factor /= 1 + .017*r.age;
        return clamp(v*factor, .1, 3.4);
    }

    private void steer(FlightField w, Ray r) {
        if (r.shard) return;
        if (!r.inbound && (plan.has(RETURN) && r.age >= 18 || plan.has(BOOMERANG) && r.age >= 13
                || plan.form() == DISC && r.age >= 16)) turn(r);
        if (r.inbound) {
            if (r.pos.sub(origin).length() < speed(r)+.22) { r.dead = true; return; }
            V3 home = unit(origin.sub(r.pos));
            r.dir = unit(r.dir.lerp(home, plan.has(BOOMERANG) ? .62 : .9));
            return;
        }
        if (plan.form() == WISP || plan.form() == SWARM || plan.form() == SERPENT
                || plan.has(HOMING) || plan.has(SEEK_HOSTILE) || plan.has(SEEK_WEAKEST) || plan.has(INTERCEPT)) {
            Body b = target(w,r,14,plan.form()!=WISP,false);
            if (b != null) {
                V3 aim = b.center().sub(r.pos);
                if (plan.has(INTERCEPT)) aim = aim.add(b.velocity().scale(min(10,aim.length()/speed(r))));
                r.dir = unit(r.dir.lerp(unit(aim), plan.has(HOMING) ? .46 : .27));
            }
        }
        if (plan.form() == SERPENT && w.wall(r.pos,r.pos.add(r.dir.scale(2.5))) != null) {
            for (var change : List.of(right, right.scale(-1), up, up.scale(-1))) {
                var aim = unit(r.dir.add(change.scale(1.65)));
                if (w.wall(r.pos,r.pos.add(aim.scale(2.5))) == null) { r.dir = aim; break; }
            }
        }
    }

    private V3 offset(Ray r) {
        if (r.shard) return V3.ZERO;
        double t = r.age, phase = r.phase;
        V3 v = V3.ZERO;
        if (plan.has(HELIX)) v = v.add(radial(phase+t*.49,.34));
        if (plan.has(RING) && !plan.splits()) v = v.add(radial(phase,.56));
        if (plan.has(WALL)) v = v.add(right.scale(.76*(r.id-(count-1)*.5)));
        if (plan.has(CONSTELLATION)) v = v.add(radial(phase+.025*t, .79));
        if (plan.form()==SWARM) v = v.add(radial(phase+.36*t, .26+.16*sin(t*.51+phase)));
        if (plan.form()==SERPENT) v = v.add(right.scale(.51*sin(t*.59)));
        if (plan.form()==WISP) v = v.add(up.scale(.14*sin(t*.62)));
        if (plan.has(WAVE)) v = v.add(up.scale(.43*sin(.67*t)));
        if (plan.has(ZIGZAG)) v = v.add(right.scale(.47*(abs((t%6)-3)/1.5-1)));
        if (plan.has(SPIRAL)) v = v.add(radial(t*.44,min(.83,t*.045)));
        if (plan.has(CORKSCREW)) v = v.add(radial(t*1.24,.26));
        if (plan.has(BOOMERANG)) v = v.add(right.scale(.82*sin(t*PI/13)));
        return v.scale(min(1, t/3));
    }

    private void turn(Ray r) {
        if (plan.form() != DISC) observe(RETURN);
        r.inbound = true;
        r.dir = unit(origin.sub(r.pos));
        r.lift = 0;
        traces.add(new Trace(r.id, r.pos, r.pos, Mark.TURN));
    }

    private Contact first(FlightField w, Ray r, V3 end) {
        var hit = w.wall(r.pos, end);
        double length = end.sub(r.pos).length();
        if (length < 1e-7) return hit;
        double limit = hit == null ? 1.00001 : hit.point().sub(r.pos).length() / length;
        double size = plan.form()==NEEDLE ? .075 : plan.form()==ORB ? .42 : .16;
        for (Body b : w.nearby(r.pos, length+2)) {
            if (!eligible(r,b)) continue;
            double t = b.entry(r.pos, end, size);
            if (t < limit) {
                limit = t;
                hit = new Contact(b.id(), r.pos.lerp(end,t), V3.ZERO);
            }
        }
        return hit;
    }

    private void move(FlightField w, Ray r) {
        r.age++;
        if (!w.loaded(r.pos) || r.distance > 56 || r.shard && r.age > 14) { r.dead=true; return; }
        if (r.attached != null) {
            attached(w,r);
            return;
        }
        if (!r.shard && plan.has(FUSE) && r.age >= 16) { burst(w,r,2.65); return; }
        if (!r.shard && plan.form()==MINE && r.age > 10) {
            traces.add(new Trace(r.id,r.pos,r.pos,Mark.BEAT));
            if (target(w,r,2.8,false,true) != null) burst(w,r,2.8);
            return;
        }
        if (!r.shard && plan.has(ORBIT) && r.age <= 10) {
            double t = 2*PI*r.age/10;
            advance(w,r,origin.add(forward.scale(.82+.38*cos(t))).add(radial(t+r.phase,.78)));
            return;
        }
        steer(w,r);
        if (r.dead) return;
        if (!r.shard && plan.form()==VORTEX) {
            for (Body b : w.nearby(r.pos,3.5)) {
                V3 delta = r.pos.sub(b.center());
                if (b.hostile() && !b.ally() && delta.length() < 3.5 && w.wall(r.pos,b.center())==null)
                    w.pull(b,unit(delta).scale(.12));
            }
        }
        if (!r.shard && (plan.has(PULSE) || plan.form()==ORB) && r.age % 8==0) {
            traces.add(new Trace(r.id,r.pos,r.pos,Mark.BEAT));
            if (plan.form()!=ORB) observe(PULSE);
            Body b = target(w,r,1.6,false,false);
            if (b!=null && !strike(w,r,new Contact(b.id(),b.center(),V3.ZERO))) return;
        }
        if (demonstrated==null && !r.shard) {
            if (r.id>0) {
                observe(FAN); observe(SCATTER); observe(HELIX); observe(WALL); observe(CONSTELLATION);
                if (!plan.splits()) observe(RING);
            }
            if (r.age>=2) {
                observe(SPIRAL); observe(ZIGZAG); observe(WAVE); observe(CORKSCREW);
                observe(ACCELERATE); observe(DECELERATE);
                if (!r.inbound) observe(GRAVITY);
            }
        }
        V3 extra = offset(r);
        if (!r.inbound && !r.shard) {
            if (plan.form()==MORTAR) r.lift -= .042;
            if (plan.has(GRAVITY)) r.lift -= .009*speed(r)*speed(r);
        }
        V3 delta = r.dir.scale(speed(r)).add(extra.sub(r.offset)).add(UP.scale(r.lift));
        r.offset = extra;
        advance(w,r,r.pos.add(delta));
    }

    private void advance(FlightField w, Ray r, V3 end) {
        if (!w.loaded(end)) { r.dead=true; return; }
        Contact hit = first(w,r,end);
        V3 previous = r.pos;
        r.pos = hit==null ? end : hit.point();
        r.distance += r.pos.sub(previous).length();
        boolean beam = plan.form()==LANCE && !r.shard;
        traces.add(new Trace(r.id,beam ? origin : previous,r.pos,beam ? Mark.BEAM : Mark.TRAVEL));
        if (hit==null) return;
        if (!r.shard && (plan.has(STICK) || plan.form()==MINE)) {
            r.attached=hit;
            r.wait=plan.form()==MINE ? 0 : 6;
            return;
        }
        if (hit.solid() && r.bounces>0) {
            if (r.bounces>glyphs.bounce) observe(BOUNCE);
            r.bounces--;
            r.dir = unit(r.dir.sub(hit.normal().scale(2*dot(r.dir,hit.normal()))));
            r.pos = r.pos.add(hit.normal().scale(.05));
            r.lift = hit.normal().y()!=0 ? -r.lift : r.lift;
            traces.add(new Trace(r.id,r.pos,r.pos,Mark.TURN));
            return;
        }
        if (!strike(w,r,hit)) return;
        if (r.shard) { r.dead=true; return; }
        if (hit.solid() && plan.has(DRILL)) {
            r.attached = hit; r.drills = 2; r.wait = 4; return;
        }
        after(w,r,hit);
    }

    private void attached(FlightField w, Ray r) {
        var hit = r.attached;
        if (!hit.solid()) {
            var body = w.nearby(r.pos,4).stream().filter(b -> b.id()==hit.id()).findFirst().orElse(null);
            if (body==null || !eligible(r,body) || w.wall(r.pos,body.center())!=null) { r.dead=true; return; }
            r.pos = body.center();
        }
        traces.add(new Trace(r.id,r.pos,r.pos,Mark.BEAT));
        if (plan.form()==MINE) {
            if (target(w,r,2.8,false,true)!=null) burst(w,r,2.8);
            return;
        }
        if (--r.wait>0) return;
        if (hit.solid()) {
            var check = w.wall(r.pos.add(hit.normal().scale(.035)), r.pos.sub(hit.normal().scale(.08)));
            if (check==null) { r.dead=true; return; }
        }
        if (!strike(w,r,new Contact(hit.id(),r.pos,hit.normal()))) return;
        if (r.drills>1) { r.drills--; r.wait=4; return; }
        r.attached=null;
        after(w,r,hit);
    }

    private boolean strike(FlightField w, Ray r, Contact hit) {
        if (hits>=MAX_HITS || !w.resolve(hit)) { r.dead=true; return false; }
        hits++;
        if (!hit.solid() && r.follow!=null) observe(r.follow);
        r.follow=null;
        if (!hit.solid()) r.struck.add(hit.id());
        traces.add(new Trace(r.id,r.pos,hit.point(),Mark.STRIKE));
        return true;
    }
    private void after(FlightField w, Ray r, Contact hit) {
        if (plan.form()==MORTAR || plan.has(FUSE)) { burst(w,r,2.65); return; }
        if (plan.splits()) scatter(r);
        if (!hit.solid() && r.chains>0) {
            var b = target(w,r,6,false,false);
            if (b!=null) { r.follow=CHAIN; r.chains--; r.dir=unit(b.center().sub(r.pos)); return; }
        }
        if (!hit.solid() && r.pierce>0) {
            int nativePasses = glyphs.pierce + (plan.form()==LANCE ? 3 : plan.form()==ORB ? 1 : 0);
            if (r.pierce>nativePasses) r.follow=PIERCE;
            r.pierce--; return;
        }
        if (!r.inbound && (plan.form()==DISC || plan.has(RETURN) || plan.has(BOOMERANG))) { turn(r); return; }
        r.dead=true;
    }
    private void burst(FlightField w, Ray r, double radius) {
        traces.add(new Trace(r.id,r.pos,r.pos,Mark.BURST));
        for (int i=0; i<3 && hits<MAX_HITS; i++) {
            var b = target(w,r,radius,false,plan.form()==MINE);
            if (b==null) break;
            if (!strike(w,r,new Contact(b.id(),b.center(),V3.ZERO))) return;
        }
        if (plan.splits()) scatter(r);
        r.dead=true;
    }
    private void scatter(Ray r) {
        int n = plan.has(RING) ? 6 : 3;
        for (int i=0; i<n && paths<MAX_PATHS; i++) {
            V3 direction = plan.has(RING) ? radial(i*PI*2/n,1).add(r.dir.scale(.16))
                    : r.dir.add(radial(i*PI*2/n,.62));
            if (plan.form()!=SHARD) observe(FRAGMENT);
            observe(RING);
            Ray fragment = new Ray(r.pos, direction, 0, true);
            fragment.struck.addAll(r.struck);
            rays.add(fragment);
        }
    }
}
