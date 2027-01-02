package com.cybersicilian.exile.rules.multiblock.form;

import java.util.HashMap;
import java.util.List;
import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import java.util.Map;
import java.util.Set;

/** Absolute blueprint coordinates in the file, controller-relative world offsets at the boundary.
 * Frame cells are explicit. Empty space, trim, casings and working parts are never sockets. */
public record InterfacePlan(String controller, List<List<String>> layers, String frame,
                            List<List<Integer>> required, Map<String,String> ports,
                            List<String> grades, List<List<Integer>> blocked, Map<String,List<String>> choices,
                            List<List<Mount>> arrangements, List<String> members,
                            Map<String,String> structural, List<List<Integer>> posts, Set<String> controls, Offset origin,
                            List<ReservedFace> reservedFaces, String minimum_grade) {
    public record Mount(String role, List<Integer> offset, List<Integer> face) {
        public Mount {
            offset=List.copyOf(offset);
            face=List.copyOf(face);
            if (offset.size()!=3 || face.size()!=2) throw new IllegalArgumentException("Malformed mounting example");
        }
        public Offset at(int rotation) {
            return new Offset(offset.get(0),offset.get(1),offset.get(2)).turn(rotation);
        }
        public Offset normal(int rotation) {
            return new Offset(face.get(0),0,face.get(1)).turn(rotation);
        }
    }
    public static final List<String> GRADES=List.of("primitive","brass","bronze","steel","cobalt","duratium");
    private static final Set<String> ROLES=Set.of("input","output","receiver","generator","fluid","drain","crank","optical");

    /** A fitting occupies only one exterior face, independently of the frame's other sockets. */
    public record ReservedFace(List<Integer> at, String side) {
        public ReservedFace {
            at = List.copyOf(at);
            if (at.size()!=3 || side==null || !Set.of("north","east","south","west").contains(side))
                throw new IllegalArgumentException("Expected a position and horizontal fitting face");
        }

        private boolean outward(int width, int depth) {
            return switch (side) {
                case "north" -> at.get(2)==0;
                case "east" -> at.get(0)==width-1;
                case "south" -> at.get(2)==depth-1;
                case "west" -> at.get(0)==0;
                default -> false;
            };
        }
    }

    public InterfacePlan(String controller, List<List<String>> layers, String frame,
                         List<List<Integer>> required, Map<String,String> ports) {
        this(controller, layers, frame, required, ports, List.of());
    }

    public InterfacePlan(String controller,List<List<String>> layers,String frame,
                         List<List<Integer>> required,Map<String,String> ports,List<ReservedFace> reservedFaces) {
        this(controller,layers,frame,required,ports,GRADES,List.of(),Map.of(),List.of(),
                List.of(),Map.of(),List.of(),CONTROLS,null,reservedFaces,GRADES.getFirst());
    }

    public record Offset(int x, int y, int z) {
        public Offset turn(int turns) {
            return switch (Math.floorMod(turns,4)) {
                case 1 -> new Offset(-z,y,x);
                case 2 -> new Offset(-x,y,-z);
                case 3 -> new Offset(z,y,-x);
                default -> this;
            };
        }
    }
    public enum Slot { OUTSIDE, FIXED, REQUIRED, SOCKET }

    private static final Set<String> CONTROLS=Set.of("panel","relay","signal");

    public InterfacePlan {
        controls=controls==null ? CONTROLS : Set.copyOf(controls);
        if (!controls.contains("panel") || !CONTROLS.containsAll(controls))
            throw new IllegalArgumentException("Unknown control module or missing operator panel");
        if (frame.length()!=1 || frame.isBlank() || controller.length()!=1 || controller.equals(frame))
            throw new IllegalArgumentException("A machine frame needs a distinct key");
        layers=layers.stream().map(List::copyOf).toList();
        ports=Map.copyOf(ports);
        required=required.stream().map(List::copyOf).toList();
        if (!ROLES.containsAll(ports.keySet())) throw new IllegalArgumentException("Unsupported port");
        posts=posts==null ? List.of() : posts.stream().map(List::copyOf).toList();
        structural=structural==null ? Map.of() : Map.copyOf(structural);
        members=members==null?List.of():List.copyOf(members);
        if (members.stream().anyMatch(k->k.length()!=1 || k.isBlank() || k.equals(controller)))
            throw new IllegalArgumentException("Invalid structural member");
        arrangements=arrangements==null?List.of():arrangements.stream().map(List::copyOf).toList();
        // Gson reads the same record for formed machines, standing sites and native assemblies.
        // A legacy list names its minimum first. Gaps never disqualify stronger blocks.
        if (grades!=null && (grades.isEmpty() || Set.copyOf(grades).size()!=grades.size() || !GRADES.containsAll(grades)))
            throw new IllegalArgumentException("Invalid frame grades");
        if (minimum_grade==null && grades!=null) minimum_grade=grades.getFirst();
        int minimum=minimum_grade==null ? -1 : GRADES.indexOf(minimum_grade);
        if (minimum<0 || (grades!=null && !grades.getFirst().equals(minimum_grade)))
            throw new IllegalArgumentException("Missing or inconsistent minimum frame grade");
        grades=GRADES.subList(minimum,GRADES.size());
        blocked=blocked==null ? List.of() : blocked.stream().map(List::copyOf).toList();
        var copy=new HashMap<String,List<String>>();
        if (choices!=null) choices.forEach((key,options)->copy.put(key,List.copyOf(options)));
        choices=Map.copyOf(copy);
        origin=null;
        for (int y=0;y<layers.size();y++) for (int z=0;z<layers.get(y).size();z++) {
            var layer=layers.get(y);
            var row=layer.get(z);
            if (layer.size()!=layers.getFirst().size() || row.length()!=layers.getFirst().getFirst().length())
                throw new IllegalArgumentException("Uneven machine frame");
            for (int x=0;x<row.length();x++) {
                char key=row.charAt(x);
                if (key==controller.charAt(0)) {
                    if (origin!=null) throw new IllegalArgumentException("Multiple controllers");
                    origin=new Offset(x,y,z);
                }
                if (key!=' ' && key!=frame.charAt(0) && !choices.isEmpty() && !choices.containsKey(String.valueOf(key)))
                    throw new IllegalArgumentException("No parameter for "+key);
            }
        }
        if (origin==null) throw new IllegalArgumentException("Expected one controller");
        if (Set.copyOf(posts).size()!=posts.size()) throw new IllegalArgumentException("Duplicate post");
        for (var p:posts) if (p.size()!=3 || p.get(1)<0 || p.get(1)>=layers.size()
                || p.get(2)<0 || p.get(2)>=layers.get(p.get(1)).size()
                || p.get(0)<0 || p.get(0)>=layers.get(p.get(1)).get(p.get(2)).length()
                || layers.get(p.get(1)).get(p.get(2)).charAt(p.get(0))!=frame.charAt(0))
            throw new IllegalArgumentException("Every upright must be a frame inside the selected drawing");
        if (Set.copyOf(required).size()!=required.size() || Set.copyOf(blocked).size()!=blocked.size())
            throw new IllegalArgumentException("Duplicate structural reservation");
        for (var p:required) if (p.size()!=3 || !frameAt(layers,frame,p))
            throw new IllegalArgumentException("Required position is not a frame");
        for (var side:blocked) {
            if (side.size()!=5 || !frameAt(layers,frame,side))
                throw new IllegalArgumentException("Reserved face is not on a frame");
            int dx=side.get(3), dz=side.get(4);
            if (!(dx==0 && (dz==1 || dz==-1) || dz==0 && (dx==1 || dx==-1)))
                throw new IllegalArgumentException("Invalid approach direction");
            int x=side.get(0)+dx, z=side.get(2)+dz;
            // Service posts reserve open approach lanes inside a sparse drawing.
            // The whole ray must reach open air. A fitting still needs an exterior socket.
            var layer=layers.get(side.get(1));
            while (x>=0 && z>=0 && z<layer.size() && x<layer.getFirst().length()) {
                if (layer.get(z).charAt(x)!=' ')
                    throw new IllegalArgumentException("Reserved face must be exterior");
                x+=dx;
                z+=dz;
            }
        }
        reservedFaces = reservedFaces == null ? List.of() : List.copyOf(reservedFaces);
        if (Set.copyOf(reservedFaces).size()!=reservedFaces.size())
            throw new IllegalArgumentException("Duplicate fitting face");
        var unavailable=new java.util.LinkedHashSet<>(blocked);
        for (var face:reservedFaces) {
            var p=face.at();
            int x=p.get(0), y=p.get(1), z=p.get(2);
            int depth=layers.getFirst().size(), width=layers.getFirst().getFirst().length();
            if (x<0 || x>=width || y<0 || y>=layers.size() || z<0 || z>=depth
                    || layers.get(y).get(z).charAt(x)!=frame.charAt(0) || required.contains(p)
                    || !face.outward(width,depth))
                throw new IllegalArgumentException("Fitting needs an exterior socket: "+face);
            int dx=switch (face.side()) { case "west" -> -1; case "east" -> 1; default -> 0; };
            int dz=switch (face.side()) { case "north" -> -1; case "south" -> 1; default -> 0; };
            unavailable.add(List.of(x,y,z,dx,dz));
        }
        blocked=List.copyOf(unavailable);
    }

    private static boolean frameAt(List<List<String>> layers,String frame,List<Integer> pos) {
        int x=pos.get(0),y=pos.get(1),z=pos.get(2);
        return x>=0 && y>=0 && z>=0 && y<layers.size() && z<layers.get(y).size()
                && x<layers.get(y).get(z).length() && layers.get(y).get(z).charAt(x)==frame.charAt(0);
    }

    public boolean post(Offset at,int rotation) {
        if (posts.isEmpty()) return false;
        var cell=at.turn(-rotation);
        return posts.contains(List.of(cell.x+origin.x,cell.y+origin.y,cell.z+origin.z));
    }

    /** Only the named structural keys, predeclared empty positions and a separate
     * support under the working volume may differ from the registered drawing.
     * Neither an air matcher nor an addon is a blank. */
    public boolean matches(MultiblockPattern pattern) {
        var original=pattern.layers();
        int extra=layers.size()-original.size();
        char mark=frame.charAt(0);
        if (extra<0 || extra>2 || pattern.controller()!=controller.charAt(0)
                || pattern.addonSlots().contains(mark)) return false;
        if (!pattern.keys().containsKey(mark) && (mark!='@' || extra==0 && posts.isEmpty())) return false;
        if (mark=='@' && pattern.keys().containsKey(mark)) return false;
        for (var member:members) {
            char k=member.charAt(0);
            if (k==mark || pattern.addonSlots().contains(k) || !pattern.keys().containsKey(k)) return false;
        }
        for (int y=0;y<extra;y++) for (var row:layers.get(y))
            for (int x=0;x<row.length();x++) if (row.charAt(x)!=' ' && row.charAt(x)!=mark) return false;
        int seen=0;
        for (int y=0;y<original.size();y++) {
            var actual=layers.get(y+extra);
            var expected=original.get(y);
            if (actual.size()!=expected.size()) return false;
            for (int z=0;z<actual.size();z++) {
                var from=expected.get(z);
                var to=actual.get(z);
                if (from.length()!=to.length()) return false;
                for (int x=0;x<from.length();x++) {
                    char old=from.charAt(x);
                    if (to.charAt(x)==mark && old==' ' && posts.contains(List.of(x,y+extra,z))) {
                        seen++;
                    } else if (to.charAt(x)!=(members.contains(String.valueOf(old))?mark:old)) return false;
                }
            }
        }
        if (seen!=posts.size()) return false;
        // Old drawings carry no material catalogue. Their unmodified non-frame
        // positions are resolved exclusively by the registered pattern.
        if (choices.isEmpty()) return members.isEmpty() && posts.isEmpty() && layers.equals(original);
        for (var entry:pattern.keys().entrySet()) {
            if (entry.getKey()==mark) continue;
            var options=choices.get(String.valueOf(entry.getKey()));
            if (options==null || !entry.getValue().equals(options.stream().map(BlockMatcher::parse).toList())) return false;
        }
        return true;
    }

    public boolean material(char key,BlockInfo block) {
        if (key==frame.charAt(0)) return grades.stream()
                .anyMatch(grade->block.id().equals("exile_core:"+grade+"_machine_frame"));
        var options=choices.get(String.valueOf(key));
        return options!=null && options.stream().map(BlockMatcher::parse).anyMatch(option->option.matches(block));
    }

    public Slot slot(Offset offset, int rotation) {
        var p=offset.turn(-rotation);
        var o=origin();
        int x=o.x+p.x, y=o.y+p.y, z=o.z+p.z;
        if (y<0 || y>=layers.size() || z<0 || z>=layers.get(y).size()
                || x<0 || x>=layers.get(y).get(z).length()) return Slot.OUTSIDE;
        if (layers.get(y).get(z).charAt(x)!=frame.charAt(0)) return Slot.FIXED;
        return required.contains(List.of(x,y,z)) ? Slot.REQUIRED : Slot.SOCKET;
    }

    /** Ports face out of the envelope, never into its working space. */
    public boolean allows(Offset at, int rotation, String role, int dx, int dz) {
        if (!((dx==0 && (dz==1 || dz==-1)) || (dz==0 && (dx==1 || dx==-1)))) return false;
        if (!blocked.isEmpty()) {
            var cell=at.turn(-rotation);
            var face=new Offset(dx,0,dz).turn(-rotation);
            if (blocked.contains(List.of(cell.x+origin.x,cell.y+origin.y,cell.z+origin.z,face.x,face.z))) return false;
        }
        return (role.equals("upgrade") || controls.contains(role) || role.equals("meter")
                && (ports.containsKey("receiver") || ports.containsKey("generator"))
                || role.equals("shaft") && ports.containsKey("crank")
                || role.equals("dynamo") && ports.containsKey("receiver")
                || ports.containsKey(role)) && slot(at, rotation)==Slot.SOCKET
                && slot(new Offset(at.x+dx,at.y,at.z+dz),rotation)==Slot.OUTSIDE;
    }
}
