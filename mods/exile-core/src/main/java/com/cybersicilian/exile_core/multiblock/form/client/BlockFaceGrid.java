package com.cybersicilian.exile_core.multiblock.form.client;

import java.util.ArrayList;
import java.util.List;

/** Cut a convex face in controller-relative block space. A cell starts at its integer
 * coordinate. Intersections are shared by both halves, including on sloping faces. */
final class BlockFaceGrid {
    private BlockFaceGrid() {}

    record Vertex(double x, double y, double z, float u, float v) {
        double axis(int a) { return a == 0 ? x : a == 1 ? y : z; }

        Vertex atPlane(Vertex b, int axis, double plane) {
            double t = (plane - axis(axis)) / (b.axis(axis) - axis(axis));
            return new Vertex(axis == 0 ? plane : x + t * (b.x - x),
                    axis == 1 ? plane : y + t * (b.y - y),
                    axis == 2 ? plane : z + t * (b.z - z),
                    (float)(u + t * (b.u - u)), (float)(v + t * (b.v - v)));
        }

        // Rotate about the controller centre, not the corner of its block.
        Vertex turn(int turns) {
            return switch (turns & 3) {
                case 1 -> new Vertex(1-z, y, x, u, v);
                case 2 -> new Vertex(1-x, y, 1-z, u, v);
                case 3 -> new Vertex(z, y, 1-x, u, v);
                default -> this;
            };
        }
    }

    interface Sink {
        void emit(int x, int y, int z, Vertex a, Vertex b, Vertex c, Vertex d);
    }

    // The model generator rounds its pivot and scale when writing JSON. Treat tiny
    // bake errors as a shared boundary, not a sliver of the neighbouring block.
    static double snap(double x) {
        return Math.abs(x - Math.rint(x)) < 0.0001 ? Math.rint(x) : x;
    }

    static void cut(List<Vertex> face, int nx, int ny, int nz, Sink sink) {
        cut(face, 0, nx, ny, nz, sink);
    }

    private static void cut(List<Vertex> face, int axis, int nx, int ny, int nz, Sink sink) {
        if (axis == 3) {
            int x = cell(face, 0, nx), y = cell(face, 1, ny), z = cell(face, 2, nz);
            emit(face, x, y, z, sink);
            return;
        }
        double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
        for (Vertex p : face) {
            lo = Math.min(lo, p.axis(axis));
            hi = Math.max(hi, p.axis(axis));
        }
        for (double plane = Math.floor(lo)+1; plane < hi; plane++) {
            var lower = new ArrayList<Vertex>(6);
            var upper = new ArrayList<Vertex>(6);
            Vertex prev = face.getLast();
            for (Vertex v : face) {
                double a = prev.axis(axis) - plane, b = v.axis(axis) - plane;
                if (a*b < 0) {
                    Vertex hit = prev.atPlane(v, axis, plane);
                    lower.add(hit);
                    upper.add(hit);
                }
                if (b <= 0) lower.add(v);
                if (b >= 0) upper.add(v);
                prev = v;
            }
            cut(lower, axis+1, nx, ny, nz, sink);
            face = upper;
        }
        cut(face, axis+1, nx, ny, nz, sink);
    }

    /** Keep one closed half-space. Interpolate texture coordinates on the original edge. */
    static List<Vertex> clip(List<Vertex> face, int axis, double plane, boolean greater) {
        if (face.size() < 3) return List.of();
        var result = new ArrayList<Vertex>(face.size() + 1);
        Vertex prev = face.getLast();
        for (Vertex p : face) {
            double a = prev.axis(axis) - plane, b = p.axis(axis) - plane;
            if (a * b < 0) result.add(prev.atPlane(p, axis, plane));
            if (greater ? b >= 0 : b <= 0) result.add(p);
            prev = p;
        }
        return result.size() < 3 ? List.of() : result;
    }

    static void emit(List<Vertex> face, int x, int y, int z, Sink sink) {
        // Preserve winding. Minecraft stores triangles as a quad with a repeated end.
        for (int i = 1; i + 1 < face.size(); i += 2)
            sink.emit(x, y, z, face.getFirst(), face.get(i), face.get(i+1),
                    face.get(Math.min(i+2, face.size()-1)));
    }

    private static int cell(List<Vertex> face, int axis, int normal) {
        // At a shared plane the supporting block is just inside the face.
        double centre = 0;
        for (Vertex v : face) centre += v.axis(axis);
        centre /= face.size();
        return (int)Math.floor(normal > 0 ? Math.nextDown(centre) : centre);
    }
}
