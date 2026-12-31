package com.cybersicilian.exile.rules.multiblock.form;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Absolute blueprint coordinates in the file, controller-relative world offsets at the boundary.
 * Frame cells are explicit. Empty space, trim, casings and working parts are never sockets. */
public record InterfacePlan(String controller, List<List<String>> layers, String frame,
                            List<List<Integer>> required, Map<String,String> ports,
                            List<ReservedFace> reservedFaces) {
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

    public InterfacePlan {
        if (frame.length()!=1 || frame.isBlank() || controller.length()!=1 || controller.equals(frame))
            throw new IllegalArgumentException("A machine frame needs a distinct key");
        layers=layers.stream().map(List::copyOf).toList();
        ports=Map.copyOf(ports);
        required=required.stream().map(List::copyOf).toList();
        if (!Set.of("input","output","receiver","generator","fluid").containsAll(ports.keySet()))
            throw new IllegalArgumentException("Unsupported port");
        int controllers=0;
        for (var layer:layers) for (var row:layer) {
            if (layer.size()!=layers.getFirst().size() || row.length()!=layers.getFirst().getFirst().length())
                throw new IllegalArgumentException("Uneven machine frame");
            for (int x=0;x<row.length();x++) if (row.charAt(x)==controller.charAt(0)) controllers++;
        }
        if (controllers!=1) throw new IllegalArgumentException("Expected one controller");
        for (var p:required) if (p.size()!=3 ||
                layers.get(p.get(1)).get(p.get(2)).charAt(p.get(0))!=frame.charAt(0))
            throw new IllegalArgumentException("Required position is not a frame");
        reservedFaces = reservedFaces == null ? List.of() : List.copyOf(reservedFaces);
        if (Set.copyOf(reservedFaces).size()!=reservedFaces.size())
            throw new IllegalArgumentException("Duplicate fitting face");
        for (var face:reservedFaces) {
            var p=face.at();
            int x=p.get(0), y=p.get(1), z=p.get(2);
            int depth=layers.getFirst().size(), width=layers.getFirst().getFirst().length();
            if (x<0 || x>=width || y<0 || y>=layers.size() || z<0 || z>=depth
                    || layers.get(y).get(z).charAt(x)!=frame.charAt(0) || required.contains(p)
                    || !face.outward(width,depth))
                throw new IllegalArgumentException("Fitting needs an exterior socket: "+face);
        }
    }

    public Offset origin() {
        for (int y=0;y<layers.size();y++) for (int z=0;z<layers.get(y).size();z++) {
            int x=layers.get(y).get(z).indexOf(controller);
            if (x>=0) return new Offset(x,y,z);
        }
        throw new IllegalStateException();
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
        if (!reservedFaces.isEmpty()) {
            var local=at.turn(-rotation);
            var direction=new Offset(dx,0,dz).turn(-rotation);
            String side=direction.x<0 ? "west" : direction.x>0 ? "east" : direction.z<0 ? "north" : "south";
            var o=origin();
            for (var face:reservedFaces) {
                var p=face.at();
                if (side.equals(face.side()) && p.get(0)==o.x+local.x
                        && p.get(1)==o.y+local.y && p.get(2)==o.z+local.z) return false;
            }
        }
        return (role.equals("panel") || role.equals("relay") || role.equals("meter")
                && (ports.containsKey("receiver") || ports.containsKey("generator")) || ports.containsKey(role)) && slot(at, rotation)==Slot.SOCKET
                && slot(new Offset(at.x+dx,at.y,at.z+dz),rotation)==Slot.OUTSIDE;
    }
}
