package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.client.BlockFaceGrid.Vertex;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Standalone Java 21 geometry checks. No registry, world or graphics context needed. */
public final class BlockFaceGridCheck {
    private record Cell(int x, int y, int z) {}

    private static void check(boolean ok, Object detail) {
        if (!ok) throw new AssertionError(detail);
    }

    private static Vertex point(double x, double y, double z) {
        return new Vertex(x, y, z, (float)(x * .125 + z), (float)(y * .25 - z));
    }

    private static void wall(int width, int height, int turns) {
        var original = List.of(point(-1, 0, -4), point(-1, height, -4),
                point(width-1, height, -4), point(width-1, 0, -4));
        var rotated = original.stream().map(p -> p.turn(turns)).toList();
        int[] dx = {0,1,0,-1}, dz = {-1,0,1,0};
        var cells = new HashSet<Cell>();
        BlockFaceGrid.cut(rotated, dx[turns], 0, dz[turns], (x,y,z,a,b,c,d) -> {
            var cell = new Cell(x,y,z);
            check(cells.add(cell), cell);
            for (var p : List.of(a,b,c,d)) {
                check(p.x() >= x && p.x() <= x+1 && p.y() >= y && p.y() <= y+1
                        && p.z() >= z && p.z() <= z+1, p);
                var q = p.turn(-turns);
                check(q.z() == -4 && Math.abs(q.u() - (q.x()*.125-4)) < .00001
                        && Math.abs(q.v() - (q.y()*.25+4)) < .00001, q);
            }
        });
        for (int i = -1; i < width-1; i++) for (int j = 0; j < height; j++) {
            var p = point(i+.5, j+.5, -3.5).turn(turns);
            var key = new Cell((int)Math.floor(p.x()), j, (int)Math.floor(p.z()));
            check(cells.remove(key), key);
        }
        check(cells.isEmpty(), cells);
    }

    private static void slope() {
        // This face intersects all three sets of grid planes. Each part must
        // preserve winding and the total projected area, including triangles.
        var points = List.of(point(-1.5, -.5, -.875), point(1.5, -.5, .625),
                point(1.5, 2.5, 1.375), point(-1.5, 2.5, -.125));
        var area = new double[1];
        BlockFaceGrid.cut(points, 0, 0, 1, (x,y,z,a,b,c,d) -> {
            var loop = List.of(a,b,c,d);
            double cross = 0;
            for (int i = 0; i < 4; i++) {
                Vertex p = loop.get(i), q = loop.get((i+1)%4);
                check(p.x() >= x && p.x() <= x+1 && p.y() >= y && p.y() <= y+1
                        && p.z() >= z && p.z() <= z+1, p);
                check(Math.abs(p.z() - p.x()*.5 - p.y()*.25) < 1e-7, p);
                cross += p.x()*q.y() - p.y()*q.x();
            }
            check(cross > 0, loop);
            area[0] += cross / 2;
        });
        check(Math.abs(area[0] - 9) < 1e-7, area[0]);
    }

    private static double area(List<Vertex> face) {
        double sum = 0;
        for (int axis = 0; axis < 3; axis++) {
            int a = (axis+1)%3, b = (axis+2)%3;
            double cross = 0;
            Vertex last = face.getLast();
            for (Vertex v : face) {
                cross += last.axis(a)*v.axis(b) - last.axis(b)*v.axis(a);
                last = v;
            }
            sum += cross*cross;
        }
        return Math.sqrt(sum) * .5;
    }

    private static final class Sweep implements BlockFaceGrid.Sink {
        int pieces;
        double covered;

        public void emit(int x, int y, int z, Vertex a, Vertex b, Vertex c, Vertex d) {
            var face = List.of(a,b,c,d);
            for (Vertex v : face)
                check(v.x() >= x-1e-7 && v.x() <= x+1+1e-7 && v.y() >= y-1e-7 && v.y() <= y+1+1e-7
                        && v.z() >= z-1e-7 && v.z() <= z+1+1e-7, v);
            covered += area(face);
            pieces++;
        }
    }

    private static void models(Path path) throws IOException {
        long stride = 3*Integer.BYTES + 12*Double.BYTES;
        long length = Files.size(path);
        check(length > 0 && length % stride == 0, length);
        var sweep = new Sweep();
        int splits = 0;
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
            for (long read = 0; read < length; read += stride) {
                int nx = in.readInt(), ny = in.readInt(), nz = in.readInt();
                List<Vertex> face = new ArrayList<>(4);
                for (int j = 0; j < 4; j++)
                    face.add(point(BlockFaceGrid.snap(in.readDouble()), BlockFaceGrid.snap(in.readDouble()),
                            BlockFaceGrid.snap(in.readDouble())));
                for (int turn = 0; turn < 4; turn++) {
                    sweep.covered = 0;
                    int start = sweep.pieces;
                    BlockFaceGrid.cut(face, nx, ny, nz, sweep);
                    if (sweep.pieces > start+1) splits++;
                    check(Math.abs(area(face) - sweep.covered) < 1e-7, face);
                    face = face.stream().map(v -> v.turn(1)).toList();
                    int previous = nx;
                    nx = -nz;
                    nz = previous;
                }
            }
        }
        System.out.printf("%d rotated faces, %d split, %d pieces%n", length/stride*4, splits, sweep.pieces);
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 1) models(Path.of(args[0]));
        for (int turns = 0; turns < 4; turns++) {
            wall(3, 5, turns);
            wall(49, 32, turns);
        }
        slope();
        check(BlockFaceGrid.snap(-.9999999) == -1, "negative boundary");
        for (int normal : new int[]{-1,1}) {
            var cells = new HashSet<Cell>();
            BlockFaceGrid.cut(List.of(point(.8, 0, -.2), point(1.1, 0, -.2),
                    point(1.1, 0, .2), point(.8, 0, .2)), 0, normal, 0, (x,y,z,a,b,c,d) -> {
                check(y == (normal == 1 ? -1 : 0), y);
                cells.add(new Cell(x,y,z));
            });
            check(cells.size() == 4, cells);
        }
        System.out.println("Passed rotated walls, partial floor and ceiling, and sloping face");
    }
}
