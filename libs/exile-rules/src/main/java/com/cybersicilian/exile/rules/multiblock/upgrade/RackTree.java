package com.cybersicilian.exile.rules.multiblock.upgrade;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Incremental router for paid, loaded, orthogonally connected hardware. One cell per
 * physical position. Direct mounts are local to their machine and bypass this router.
 * Every edit retires affected circuits immediately, including a pass interrupted by an
 * edit. Discovery, routing and priority assignment all share the caller's step budget.
 * No recursion, world search, component-sized invalidation or arbitrary network limit.
 */
public final class RackTree<T> {
    public static final int ALL = 63;
    public static int outlets(int age) {
        if (age < 0 || age > 5) throw new IllegalArgumentException("Unknown connector grade");
        return 1 << age;
    }
    public static int reach(int age) { return outlets(age) * 4; }

    /** Directions are paired down/up, north/south, west/east. */
    public record Point(int x, int y, int z) implements Comparable<Point> {
        public Point step(int side) {
            return switch (side) {
                case 0 -> new Point(x,y-1,z);
                case 1 -> new Point(x,y+1,z);
                case 2 -> new Point(x,y,z-1);
                case 3 -> new Point(x,y,z+1);
                case 4 -> new Point(x-1,y,z);
                case 5 -> new Point(x+1,y,z);
                default -> throw new IllegalArgumentException("Unknown side");
            };
        }
        @Override public int compareTo(Point b) {
            int d = Integer.compare(x,b.x);
            if (d == 0) d = Integer.compare(y,b.y);
            return d != 0 ? d : Integer.compare(z,b.z);
        }
    }
    public record Address(Point at, int side) implements Comparable<Address> {
        public Address {
            Objects.requireNonNull(at);
            if (side < 0 || side > 5) throw new IllegalArgumentException("Face");
        }
        @Override public int compareTo(Address b) {
            int d = at.compareTo(b.at);
            return d != 0 ? d : Integer.compare(side,b.side);
        }
    }
    public enum Kind { HOST, CONDUIT, DISTRIBUTOR, RACK }
    public enum Fault {
        NONE, OFF, UNLINKED, CONTESTED, OVER_RANGE, NEEDS_SUPPORT, NEEDS_DISTRIBUTOR,
        BLOCKED, WRONG_HOST, NEEDS_HARDWARE, WRONG_GRADE, FULL, CONTROL, UNLOADED, RECHECK
    }
    public record Connector(int side, int age) {
        public Connector {
            outlets(age);
            if (side < 0 || side > 5) throw new IllegalArgumentException("Face");
        }
    }
    public record Tool<T>(int side, int age, int priority, boolean enabled, T value) {
        public Tool {
            Objects.requireNonNull(value);
            outlets(age);
            if (side < 0 || side > 5 || priority < 0 || priority > 3)
                throw new IllegalArgumentException("Invalid mount");
        }
    }
    public record Cell<T>(Kind kind, Point owner, int grade, int sides, boolean supported,
                          List<Connector> plugs, List<Tool<T>> tools) {
        public Cell {
            Objects.requireNonNull(kind);
            outlets(grade);
            plugs = List.copyOf(plugs);
            tools = List.copyOf(tools);
            int used = 0;
            for (var c : plugs) used = occupy(used,c.side);
            for (var tool : tools) used = occupy(used,tool.side);
            if ((sides & ~ALL) != 0 || kind == Kind.HOST && (owner == null || plugs.isEmpty() || sides != used)
                    || kind != Kind.RACK && !tools.isEmpty()
                    || kind != Kind.HOST && kind != Kind.RACK && (!plugs.isEmpty() || owner != null))
                throw new IllegalArgumentException("Invalid hardware");
        }
        private static int occupy(int mask,int side) {
            if ((mask & (1 << side)) != 0) throw new IllegalArgumentException("Overlapping stock");
            return mask | (1 << side);
        }
        public static <T> Cell<T> line(int grade,boolean supported) {
            return new Cell<>(Kind.CONDUIT,null,grade,ALL,supported,List.of(),List.of());
        }
        public static <T> Cell<T> distributor(int grade) {
            return new Cell<>(Kind.DISTRIBUTOR,null,grade,ALL,true,List.of(),List.of());
        }
        public static <T> Cell<T> root(Point owner,List<Connector> ports) {
            int sides = 0;
            for (var port : ports) sides |= 1 << port.side;
            return new Cell<>(Kind.HOST,owner,0,sides,true,ports,List.of());
        }
        public static <T> Cell<T> rack(Point binding,int grade,int sides,List<Connector> ports,List<Tool<T>> tools) {
            return new Cell<>(Kind.RACK,binding,grade,sides,true,ports,tools);
        }
        int sender(int side) {
            int best = kind == Kind.DISTRIBUTOR ? grade : -1;
            for (var c : plugs)
                if (kind == Kind.HOST ? c.side == side : c.age <= grade) best = Math.max(best,c.age);
            return best;
        }
    }

    @FunctionalInterface public interface Gate<T> {
        /** Local host validation only. No graph edits or chunk loading inside this callback. */
        Fault check(Point owner, Address face, Tool<T> tool);
        default boolean bind(Point owner, Point rack) { return true; }
        /** Positive numbers index a bounded number of hardware classes, 0 indexes the general bank. */
        default int bank(Tool<T> tool) { return 0; }
        /** Single-use cursor over display hardware, only after the complete result is live. */
        default void settled(Circuit<T> circuit, java.util.Iterator<Point> contacts) {}
    }
    public record Row<T>(Address face, Tool<T> tool, int distance, Fault fault) {
        public boolean online() { return fault == Fault.NONE; }
    }
    public record Path(int distance, Point previous) {}
    public record Problem(Point at, Fault fault) {}
    private record Hop(Point at, Point previous, int distance, int span, int grade) {}

    /** Published only on completion. Retire the entire result in constant time on edits. */
    public static final class Circuit<T> {
        private boolean valid=true;
        private boolean complete;
        private Point owner;
        private boolean contested;
        private int connectors;
        private long slots, used;
        private final Map<Point,Path> paths = new HashMap<>();
        private final Map<Point,Integer> ends = new HashMap<>();
        private final List<Row<T>> rows = new ArrayList<>();
        private final List<Row<T>> active = new ArrayList<>();
        private final Map<T,Integer> totals = new LinkedHashMap<>();
        private final Map<Integer,List<Row<T>>> banks = new HashMap<>();
        private final List<Problem> problems = new ArrayList<>();
        private final Set<Point> roots = new LinkedHashSet<>();
        private final Map<Address,Row<T>> index = new HashMap<>();

        public boolean live() { return complete && valid; }
        public Point owner() { return live() && !contested && !roots.isEmpty() ? owner : null; }
        /** A saved rack binding remains a guard against cross-ownership, never a live host. */
        public boolean connected(Point host,int side) {
            return owner()!=null && (ends.getOrDefault(host,0) & (1<<side))!=0 && paths.containsKey(host.step(side));
        }
        public boolean contested() { return live() && contested; }
        public long slots() { return live() ? slots : 0; }
        public long used() { return live() ? used : 0; }
        public int connectors() { return live() ? connectors : 0; }
        public Path path(Point at) { return live() && !contested ? paths.get(at) : null; }
        public Row<T> row(Address key) { return live() ? index.get(key) : null; }
        public List<Row<T>> rows() { return live() ? Collections.unmodifiableList(rows) : List.of(); }
        public List<Row<T>> active() { return live() ? Collections.unmodifiableList(active) : List.of(); }
        public List<Row<T>> bank(int key) {
            var group=live()?banks.get(key):null;
            return group==null?List.of():Collections.unmodifiableList(group);
        }
        public Map<T,Integer> totals() { return live() ? Collections.unmodifiableMap(totals) : Map.of(); }
        public List<Problem> problems() { return live() ? Collections.unmodifiableList(problems) : List.of(); }
        public Set<Point> roots() { return live() ? Collections.unmodifiableSet(roots) : Set.of(); }
    }

    private final Gate<T> gate;
    private final Map<Point,Cell<T>> cells = new HashMap<>();
    private final Map<Point,Circuit<T>> labels = new HashMap<>();
    private final LinkedHashSet<Point> dirty = new LinkedHashSet<>();
    private Pass pass;
    public RackTree(Gate<T> gate) { this.gate = Objects.requireNonNull(gate); }
    public int size() { return cells.size(); }
    public boolean pending() { return pass != null || !dirty.isEmpty(); }
    public Circuit<T> get(Point at) {
        var c = labels.get(at);
        return c != null && c.live() ? c : null;
    }

    /** Also used for a policy / clearance change when paid stock stayed unchanged. */
    public void refresh(Point at) {
        invalidate(at);
        for (int d=0;d<6;d++) invalidate(at.step(d));
    }
    public void put(Point at,Cell<T> value) {
        if (Objects.requireNonNull(value).equals(cells.put(at,value))) return;
        refresh(at);
    }
    public void forget(Point at) {
        if (cells.remove(at)==null) return;
        refresh(at);
        labels.remove(at);
        dirty.remove(at);
    }
    private void invalidate(Point at) {
        var old = labels.get(at);
        if (old != null) old.valid=false;
        if (cells.containsKey(at)) dirty.add(at);
    }
    public int advance(int budget) {
        int steps=0;
        while (steps < budget && pending()) {
            steps++;
            if (pass == null) {
                var at = dirty.removeFirst();
                if (cells.containsKey(at) && get(at)==null) pass = new Pass(at);
            } else if (!pass.out.valid) {
                if (cells.containsKey(pass.start)) dirty.add(pass.start);
                pass=null;
            } else if (pass.step()) {
                pass.out.complete=true;
                gate.settled(pass.out,pass.displays.iterator());
                pass=null;
            }
        }
        return steps;
    }

    private int neighbors(Point at,Cell<T> cell) {
        int mask=0;
        for (int d=0;d<6;d++) {
            if ((cell.sides & (1<<d))==0) continue;
            var other=cells.get(at.step(d));
            if (other==null || (other.sides & (1<<(d^1)))==0) continue;
            // Require paid infrastructure between a host panel and a rack.
            if (cell.kind==Kind.HOST && (other.kind==Kind.HOST || other.kind==Kind.RACK)
                    || other.kind==Kind.HOST && cell.kind==Kind.RACK) continue;
            mask|=1<<d;
        }
        return mask;
    }
    private static Fault obstruction(Cell<?> cell,int neighbors) {
        if (cell.kind!=Kind.CONDUIT) return Fault.NONE;
        if (!cell.supported && cell.grade==0) return Fault.NEEDS_SUPPORT;
        int degree=Integer.bitCount(neighbors);
        if (degree>2 || cell.grade<2 && degree==2 && neighbors!=3 && neighbors!=12 && neighbors!=48)
            return Fault.NEEDS_DISTRIBUTOR;
        if (degree<2) return Fault.UNLINKED;
        return Fault.NONE;
    }

    private final class Pass {
        final Point start;
        final Circuit<T> out = new Circuit<>();
        final ArrayDeque<Point> search = new ArrayDeque<>();
        final ArrayDeque<Hop> routes = new ArrayDeque<>();
        final Map<Point,int[]> visits = new HashMap<>();
        final Map<Point,Fault> faults = new HashMap<>();
        final Map<Point,Integer> masks = new HashMap<>();
        final Set<Point> expired = new LinkedHashSet<>();
        final List<Point> displays=new ArrayList<>();
        final PriorityQueue<Row<T>> waiting = new PriorityQueue<>(
                Comparator.<Row<T>>comparingInt(r -> r.tool.priority).reversed().thenComparing(Row::face));
        final long[] vacancies = new long[6];

        Pass(Point start) {
            this.start=start;
            enqueue(start);
        }
        void enqueue(Point at) {
            if (labels.put(at,out)==out) return;
            dirty.remove(at);
            search.addLast(at);
        }
        boolean step() {
            if (!search.isEmpty()) discover(search.removeFirst());
            else if (out.roots.isEmpty() || out.contested) return true;
            else if (!routes.isEmpty()) route(routes.removeFirst());
            else if (!expired.isEmpty()) {
                var it=expired.iterator();
                var at=it.next();
                it.remove();
                if (!out.paths.containsKey(at)) out.problems.add(new Problem(at,Fault.OVER_RANGE));
            } else if (!waiting.isEmpty()) allocate(waiting.remove());
            else return true;
            return false;
        }

        void discover(Point at) {
            var cell=cells.get(at);
            if (cell.owner!=null) {
                if (out.owner==null) out.owner=cell.owner;
                else if (!out.owner.equals(cell.owner)) out.contested=true;
            }
            int mask=neighbors(at,cell);
            masks.put(at,mask);
            if (cell.kind!=Kind.CONDUIT) displays.add(at);
            var issue=obstruction(cell,mask);
            if (issue!=Fault.NONE) {
                faults.put(at,issue);
                out.problems.add(new Problem(at,issue));
            }
            if (cell.kind==Kind.HOST) {
                out.roots.add(at);
                out.ends.put(at,mask);
                routes.addLast(new Hop(at,null,0,0,5));
                for (var c:cell.plugs)
                    if ((mask & (1<<c.side))==0) out.problems.add(new Problem(at.step(c.side),Fault.UNLINKED));
            }
            for (var tool:cell.tools)
                waiting.add(new Row<>(new Address(at,tool.side),tool,-1,Fault.RECHECK));
            for (int d=0;d<6;d++) if ((mask & (1<<d))!=0) enqueue(at.step(d));
        }

        void route(Hop hop) {
            Point at=hop.at;
            var cell=cells.get(at);
            if (cell.kind==Kind.HOST && hop.previous!=null || faults.containsKey(at)) return;
            // Count every physical step. A weaker span limits the entire current link.
            int age=cell.kind==Kind.CONDUIT ? Math.min(hop.grade,cell.grade) : hop.grade;
            if (hop.span>reach(age)) {
                expired.add(at);
                return;
            }
            // Breadth first gives actual minimum distance. A longer route via a fresh
            // relay may still reach further. Keep its non-dominated span per grade.
            int[] seen=visits.computeIfAbsent(at,key->{
                var a=new int[6];
                Arrays.fill(a,Integer.MAX_VALUE);
                return a;
            });
            for (int i=age;i<seen.length;i++) if (seen[i]<=hop.span) return;
            seen[age]=hop.span;
            if (cell.kind==Kind.RACK && !out.paths.containsKey(at)) {
                if (!gate.bind(out.owner,at)) {
                    faults.put(at,Fault.CONTROL);
                    out.problems.add(new Problem(at,Fault.CONTROL));
                    return;
                }
                // The paid bracket is now pledged to this owner even if a link is
                // cut before the next save. Carry that same pledge into discovery.
                // Only ownership changes. The cell's edges and allocations stay put.
                if (cell.owner==null) cells.put(at,Cell.rack(out.owner,cell.grade,cell.sides,cell.plugs,cell.tools));
            }
            if (out.paths.putIfAbsent(at,new Path(hop.distance,hop.previous))==null) {
                for (var c:cell.plugs) {
                    // An unused socket on a second host face cannot supply slots to
                    // the first lead. A connector on a reached rack is already linked.
                    if (cell.kind==Kind.HOST && ((masks.get(at)&(1<<c.side))==0
                            || faults.containsKey(at.step(c.side)))) continue;
                    if (cell.kind==Kind.RACK && c.age>cell.grade) {
                        out.problems.add(new Problem(at,Fault.WRONG_GRADE));
                        continue;
                    }
                    out.connectors++;
                    out.slots+=outlets(c.age);
                    vacancies[c.age]+=outlets(c.age);
                }
            }
            int mask=masks.get(at);
            for (int d=0;d<6;d++) if ((mask & (1<<d))!=0) {
                int relay=cell.sender(d);
                var next=at.step(d);
                if (relay<0 && next.equals(hop.previous)) continue;
                routes.addLast(new Hop(next,at,hop.distance+1,relay<0 ? hop.span+1 : 1,relay<0 ? age : relay));
            }
        }

        void allocate(Row<T> row) {
            var at=row.face.at;
            var path=out.paths.get(at);
            var tool=row.tool;
            var issue=path==null ? Fault.UNLINKED
                    : !tool.enabled ? Fault.OFF
                    : tool.age>cells.get(at).grade ? Fault.WRONG_GRADE
                    : Objects.requireNonNull(gate.check(out.owner,row.face,tool));
            if (issue==Fault.NONE) {
                int grade=tool.age;
                while (grade<vacancies.length && vacancies[grade]==0) grade++;
                if (grade==vacancies.length) issue=Fault.FULL;
                else {
                    vacancies[grade]--;
                    out.used++;
                }
            }
            var result=new Row<>(row.face,tool,path==null ? -1 : path.distance,issue);
            out.rows.add(result);
            out.index.put(row.face,result);
            if (result.online()) {
                out.active.add(result);
                out.totals.merge(tool.value,1,Integer::sum);
                out.banks.computeIfAbsent(gate.bank(tool),k->new ArrayList<>()).add(result);
            }
        }
    }
}
