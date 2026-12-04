package com.cybersicilian.exile_core.look.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Something worn on the player model in three dimensions (docs/characters.md, Boxes): boxes on its bones
 * ({@link Cube}, from {@code exile_shapes} tables), and for a garment the shell its texture paints on the body and a
 * layer a half pixel thick for what it paints on the overlay. Built once and drawn in the model's current pose.
 * tools/skins/preview.py draws the same mesh: keep the two alike. Pixels, y down, as in vanilla's models.
 */
public final class WornMesh {
    /** How far the outside of a garment's overlay stands off its inside; and of a skin's, on the head and below it. */
    private static final float THICK = 0.55f, SKIN_HEAD = 0.6f, SKIN_BODY = 0.28f;
    /** A texel fainter than this is a hole (the cutout shader's test). */
    private static final int CUTOUT_ALPHA = 26;
    private static final float TEXTURE = 64f;
    /** A hair box that starts above this rises over the crown of the head. */
    private static final float CROWN_Y = -7.5f;

    public enum Bone {
        HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG;

        ModelPart of(HumanoidModel<?> m) {
            return switch (this) {
                case HEAD -> m.head;
                case BODY -> m.body;
                case RIGHT_ARM -> m.rightArm;
                case LEFT_ARM -> m.leftArm;
                case RIGHT_LEG -> m.rightLeg;
                case LEFT_LEG -> m.leftLeg;
            };
        }
    }

    /** A box on a bone: where, how big, its texture corner, grown by so much each way, and turned about a pivot. */
    public record Cube(Bone bone, Vector3f at, int w, int h, int d, int u, int v, Vector3f grow, Vector3f pivot,
                       Vector3f turn, float sway) {}

    /**
     * Where a garment goes: how far its shell stands off the body, and the bones its shell and overlay cover. Each shell
     * stands clear of the layers under it: a skin's overlays (3D Skin Layers' 0.72 on the head, 0.3 below it), and the
     * shells of the places it is worn over.
     */
    public enum Fit {
        HEAD(0.78f, EnumSet.of(Bone.HEAD), EnumSet.of(Bone.HEAD)),
        CHEST(0.50f, EnumSet.of(Bone.BODY, Bone.RIGHT_ARM, Bone.LEFT_ARM), EnumSet.complementOf(EnumSet.of(Bone.HEAD))),
        LEGS(0.36f, EnumSet.of(Bone.BODY, Bone.RIGHT_LEG, Bone.LEFT_LEG), EnumSet.of(Bone.BODY, Bone.RIGHT_LEG, Bone.LEFT_LEG)),
        FEET(0.44f, EnumSet.of(Bone.RIGHT_LEG, Bone.LEFT_LEG), EnumSet.of(Bone.RIGHT_LEG, Bone.LEFT_LEG)),
        // the places beside the armour stand clear of what they are worn over: hands and neck over a coat, waist over
        // a coat and trousers, the face over a hat
        HANDS(0.62f, EnumSet.of(Bone.RIGHT_ARM, Bone.LEFT_ARM), EnumSet.of(Bone.RIGHT_ARM, Bone.LEFT_ARM)),
        NECK(0.64f, EnumSet.of(Bone.BODY), EnumSet.of(Bone.BODY)),
        WAIST(0.66f, EnumSet.of(Bone.BODY, Bone.RIGHT_LEG, Bone.LEFT_LEG), EnumSet.of(Bone.BODY, Bone.RIGHT_LEG, Bone.LEFT_LEG)),
        FACE(0.92f, EnumSet.of(Bone.HEAD), EnumSet.of(Bone.HEAD));

        private final float off;
        private final Set<Bone> shell, over;

        Fit(float off, Set<Bone> shell, Set<Bone> over) {
            this.off = off;
            this.shell = shell;
            this.over = over;
        }
    }

    private record Quad(float[] at, float[] uv, float nx, float ny, float nz) {}

    private record Part(Bone bone, Vector3f pivot, float sway, boolean crown, List<Quad> quads) {}

    private final List<Part> parts = new ArrayList<>();

    private WornMesh() {}

    /** Boxes alone. */
    public static WornMesh cubes(List<Cube> cubes) {
        WornMesh m = new WornMesh();
        cubes.forEach(m::add);
        return m;
    }

    /** A garment: its shell and overlay as {@code image} paints them, and its boxes. */
    public static WornMesh garment(Fit fit, NativeImage image, boolean slim, List<Cube> cubes) {
        WornMesh m = cubes(cubes);
        for (Bone b : Bone.values()) {
            float off = fit.off + (b == Bone.LEFT_LEG ? 0.01f : 0);   // the legs overlap: keep their faces in two planes
            List<Quad> quads = new ArrayList<>();
            if (fit.shell.contains(b)) box(Box.base(b, slim), off, image, quads);
            if (fit.over.contains(b)) thick(Box.overlay(b, slim), off, THICK, image, quads);
            if (!quads.isEmpty()) m.parts.add(new Part(b, new Vector3f(), 0, false, quads));
        }
        return m;
    }

    /** A skin's overlays (hat, jacket, sleeves, trouser legs) standing off the body. */
    public static WornMesh overlays(NativeImage skin, boolean slim) {
        WornMesh m = new WornMesh();
        for (Bone b : Bone.values()) {
            List<Quad> quads = new ArrayList<>();
            thick(Box.overlay(b, slim), b == Bone.LEFT_LEG ? 0.01f : 0, b == Bone.HEAD ? SKIN_HEAD : SKIN_BODY, skin, quads);
            if (!quads.isEmpty()) m.parts.add(new Part(b, new Vector3f(), 0, false, quads));
        }
        return m;
    }

    /**
     * Draws it on {@code model} as it is posed. Boxes that sway do so by {@code age} (ticks) and more the faster the
     * wearer walks ({@code walk}, 0 to 1); {@code hatted} leaves out the boxes that rise over the crown.
     */
    public void draw(PoseStack pose, VertexConsumer out, HumanoidModel<?> model, float age, float walk, boolean hatted,
                     int light, int overlay) {
        for (Part p : parts) {
            ModelPart bone = p.bone.of(model);
            if (!bone.visible || hatted && p.crown) continue;
            pose.pushPose();
            bone.translateAndRotate(pose);
            if (p.sway != 0) {
                float a = p.sway * (Mth.sin(age * 0.08f) + 1.5f * walk * Mth.sin(age * 0.35f));
                pose.translate(p.pivot.x / 16, p.pivot.y / 16, p.pivot.z / 16);
                pose.mulPose(Axis.ZP.rotationDegrees(a));
                pose.translate(-p.pivot.x / 16, -p.pivot.y / 16, -p.pivot.z / 16);
            }
            PoseStack.Pose at = pose.last();
            for (Quad q : p.quads) {
                for (int i = 0; i < 4; i++) {
                    out.addVertex(at, q.at[i * 3] / 16, q.at[i * 3 + 1] / 16, q.at[i * 3 + 2] / 16).setColor(0xFFFFFFFF)
                            .setUv(q.uv[i * 2] / TEXTURE, q.uv[i * 2 + 1] / TEXTURE).setOverlay(overlay).setLight(light)
                            .setNormal(at, q.nx, q.ny, q.nz);
                }
            }
            pose.popPose();
        }
    }

    private void add(Cube c) {
        Box box = new Box(c.u, c.v, c.w, c.h, c.d, c.at);
        List<Quad> quads = new ArrayList<>();
        for (Face f : box.faces()) {
            float[] at = new float[12], uv = f.uv();
            for (int i = 0; i < 4; i++) {
                Vector3f p = turned(box.grown(f.corner(i), c.grow).add(c.at), c.pivot, c.turn);
                at[i * 3] = p.x;
                at[i * 3 + 1] = p.y;
                at[i * 3 + 2] = p.z;
            }
            Vector3f n = turned(new Vector3f(f.normal), new Vector3f(), c.turn);
            quads.add(new Quad(at, uv, n.x, n.y, n.z));
        }
        boolean crown = c.bone == Bone.HEAD && c.at.y < CROWN_Y;
        parts.add(new Part(c.bone, c.pivot, c.sway, crown, quads));
    }

    private static Vector3f turned(Vector3f p, Vector3f pivot, Vector3f degrees) {
        return p.sub(pivot).rotateX(degrees.x * Mth.DEG_TO_RAD).rotateY(degrees.y * Mth.DEG_TO_RAD)
                .rotateZ(degrees.z * Mth.DEG_TO_RAD).add(pivot);
    }

    /** The painted faces of a box, {@code off} pixels off it. */
    private static void box(Box box, float off, NativeImage image, List<Quad> out) {
        for (Face f : box.faces()) if (f.painted(image)) out.add(quad(box, f, off));
    }

    /** A box's painted texels, from {@code off} it to {@code thick} more, with a wall round every hole and edge. */
    private static void thick(Box box, float off, float thick, NativeImage image, List<Quad> out) {
        box(box, off + thick, image, out);
        record Edge(Vector3f a, Vector3f b, float u, float v, Vector3f middle) {}
        Map<Long, Edge> walls = new HashMap<>();
        for (Face f : box.faces()) {
            for (int j = 0; j < f.h; j++) {
                for (int i = 0; i < f.w; i++) {
                    if (!opaque(image, f.u + i, f.v + j)) continue;
                    Vector3f[] c = {f.at(i, j), f.at(i + 1, j), f.at(i + 1, j + 1), f.at(i, j + 1)};
                    Vector3f middle = new Vector3f(c[0]).add(c[2]).mul(0.5f);
                    for (int k = 0; k < 4; k++) {
                        Vector3f a = c[k], b = c[(k + 1) % 4];
                        long ka = key(a), kb = key(b), key = Math.min(ka, kb) << 32 | Math.max(ka, kb);
                        // an edge two painted texels share is inside the layer: it needs no wall
                        if (walls.remove(key) == null) walls.put(key, new Edge(a, b, f.u + i + 0.5f, f.v + j + 0.5f, middle));
                    }
                }
            }
        }
        for (Edge e : walls.values()) {
            Vector3f n = new Vector3f(e.a).add(e.b).mul(0.5f).sub(e.middle).normalize();
            Vector3f[] p = {box.out(e.a, off + thick), box.out(e.b, off + thick), box.out(e.b, off), box.out(e.a, off)};
            float[] at = new float[12], uv = new float[8];
            for (int i = 0; i < 4; i++) {
                at[i * 3] = p[i].x;
                at[i * 3 + 1] = p[i].y;
                at[i * 3 + 2] = p[i].z;
                uv[i * 2] = e.u;
                uv[i * 2 + 1] = e.v;
            }
            out.add(new Quad(at, uv, n.x, n.y, n.z));
        }
    }

    private static long key(Vector3f p) { return ((long) p.x << 16) + ((long) p.y << 8) + (long) p.z; }

    private static Quad quad(Box box, Face f, float off) {
        float[] at = new float[12];
        for (int i = 0; i < 4; i++) {
            Vector3f p = box.out(f.corner(i), off);
            at[i * 3] = p.x;
            at[i * 3 + 1] = p.y;
            at[i * 3 + 2] = p.z;
        }
        return new Quad(at, f.uv(), f.normal.x, f.normal.y, f.normal.z);
    }

    private static boolean opaque(NativeImage image, int x, int y) {
        return (image.getPixelRGBA(x, y) >>> 24) >= CUTOUT_ALPHA;   // ABGR
    }

    /** One face of a box: its texture rectangle, and its corner and steps along u and v in the box's own pixels. */
    private record Face(int u, int v, int w, int h, Vector3f origin, Vector3f du, Vector3f dv, Vector3f normal) {
        Vector3f at(int i, int j) { return new Vector3f(origin).add(new Vector3f(du).mul(i)).add(new Vector3f(dv).mul(j)); }

        Vector3f corner(int i) { return at(i == 1 || i == 2 ? w : 0, i >= 2 ? h : 0); }

        float[] uv() { return new float[] {u, v, u + w, v, u + w, v + h, u, v + h}; }

        boolean painted(NativeImage image) {
            for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) if (opaque(image, u + i, v + j)) return true;
            return false;
        }
    }

    /** A box of the model: its texture corner, its size and its least corner on its bone. */
    private record Box(int u, int v, int w, int h, int d, Vector3f at) {
        static Box base(Bone b, boolean slim) {
            int arm = slim ? 3 : 4;
            return switch (b) {
                case HEAD -> new Box(0, 0, 8, 8, 8, new Vector3f(-4, -8, -4));
                case BODY -> new Box(16, 16, 8, 12, 4, new Vector3f(-4, 0, -2));
                case RIGHT_ARM -> new Box(40, 16, arm, 12, 4, new Vector3f(1 - arm, -2, -2));
                case LEFT_ARM -> new Box(32, 48, arm, 12, 4, new Vector3f(-1, -2, -2));
                case RIGHT_LEG -> new Box(0, 16, 4, 12, 4, new Vector3f(-2, 0, -2));
                case LEFT_LEG -> new Box(16, 48, 4, 12, 4, new Vector3f(-2, 0, -2));
            };
        }

        static Box overlay(Bone b, boolean slim) {
            Box x = base(b, slim);
            return switch (b) {
                case HEAD -> x.textured(32, 0);
                case BODY -> x.textured(16, 32);
                case RIGHT_ARM -> x.textured(40, 32);
                case LEFT_ARM -> x.textured(48, 48);
                case RIGHT_LEG -> x.textured(0, 32);
                case LEFT_LEG -> x.textured(0, 48);
            };
        }

        Box textured(int u, int v) { return new Box(u, v, w, h, d, at); }

        List<Face> faces() {
            int y = v + d;
            return List.of(
                    new Face(u, y, d, h, new Vector3f(0, 0, d), new Vector3f(0, 0, -1), new Vector3f(0, 1, 0), new Vector3f(-1, 0, 0)),
                    new Face(u + d, y, w, h, new Vector3f(), new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, -1)),
                    new Face(u + d + w, y, d, h, new Vector3f(w, 0, 0), new Vector3f(0, 0, 1), new Vector3f(0, 1, 0), new Vector3f(1, 0, 0)),
                    new Face(u + 2 * d + w, y, w, h, new Vector3f(w, 0, d), new Vector3f(-1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1)),
                    new Face(u + d, v, w, d, new Vector3f(0, 0, d), new Vector3f(1, 0, 0), new Vector3f(0, 0, -1), new Vector3f(0, -1, 0)),
                    new Face(u + d + w, v, w, d, new Vector3f(0, h, d), new Vector3f(1, 0, 0), new Vector3f(0, 0, -1), new Vector3f(0, 1, 0)));
        }

        /** A point of the box in its own pixels, grown out from its middle by {@code g} at each side. */
        Vector3f grown(Vector3f p, Vector3f g) {
            return new Vector3f(p.x + (2 * p.x / w - 1) * g.x, p.y + (2 * p.y / h - 1) * g.y, p.z + (2 * p.z / d - 1) * g.z);
        }

        /** The same on its bone, grown by {@code off} every way. */
        Vector3f out(Vector3f p, float off) { return grown(p, new Vector3f(off, off, off)).add(at); }
    }
}
