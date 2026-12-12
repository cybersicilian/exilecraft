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
import org.joml.Matrix4f;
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
    /** A box that passes less than this far into a firmer one is left whole; a parting runs out this far. */
    private static final float MIN_CUT = 0.1f, OUT = 64;
    /**
     * A box that strides (a Mantlefolk's arms: Ian, 2026-12-07, "a funny shlurping walking animation"): radians of its
     * step a tick, degrees it reaches fore and aft at a full walk, and how much shorter it bunches as it lifts.
     */
    private static final float GAIT = 0.55f, REACH = 24, SLURP = 0.32f;
    /** A box's stride when it takes no steps. */
    public static final float STILL = Float.NaN;

    public enum Bone {
        HEAD(0, -4, 0, 4, 4, 4), BODY(0, 6, 0, 4, 6, 2), RIGHT_ARM(-1, 4, 0, 2, 6, 2), LEFT_ARM(1, 4, 0, 2, 6, 2),
        RIGHT_LEG(0, 6, 0, 2, 6, 2), LEFT_LEG(0, 6, 0, 2, 6, 2);

        /** Its middle and half size, in its own pixels (the vanilla model's): what a parting runs out from. */
        private final float[] mid, half;

        Bone(float x, float y, float z, float hx, float hy, float hz) {
            mid = new float[] {x, y, z};
            half = new float[] {hx, hy, hz};
        }

        /**
         * Whether boxes on this bone and {@code o} are cut round each other: the same bone, or the head and body, which
         * share the neck as their pivot and so one frame at rest (long hair parts round a collar, a wing or a cloak).
         */
        boolean meets(Bone o) {
            return this == o || (this == HEAD || this == BODY) && (o == HEAD || o == BODY);
        }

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

    /**
     * A box on a bone: where, how big, its texture corner, grown by so much each way, and turned about a pivot; how far
     * it sways idly about the pivot, and, for a box that walks as a leg would, where in the step it is ({@code stride},
     * in turns, 0 to 1; {@link #STILL} for none).
     */
    public record Cube(Bone bone, Vector3f at, int w, int h, int d, int u, int v, Vector3f grow, Vector3f pivot,
                       Vector3f turn, float sway, float stride) {}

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

    /**
     * A face: its corners in blocks and its texture corners in 0..1, both divided once when the mesh is built rather than
     * per vertex per frame (FPS pass, #1880). Built from texels and texture pixels. {@code wall} marks the rim quads
     * {@link #thick} builds round overlay edges, which callers skip past 16 blocks.
     */
    private record Quad(float[] at, float[] uv, float nx, float ny, float nz, boolean wall) {
        Quad(float[] at, float[] uv, float nx, float ny, float nz) {
            this(at, uv, nx, ny, nz, false);
        }

        Quad {
            float[] a = new float[at.length], t = new float[uv.length];
            for (int i = 0; i < at.length; i++) a[i] = at[i] / 16;
            for (int i = 0; i < uv.length; i++) t[i] = uv[i] / TEXTURE;
            at = a;
            uv = t;
        }
    }

    /** Scratch for {@link #draw}, on the render thread only: a corner and the face's normal as posed. */
    private static final Vector3f CORNER = new Vector3f(), NORMAL = new Vector3f();

    /** {@code root}: where the box meets its bone, in pixels, which it grows out from ({@link #draw}'s {@code grow}). */
    private record Part(Bone bone, Vector3f pivot, float sway, float stride, boolean crown, Vector3f root, List<Quad> quads) {
        Part(Bone bone, List<Quad> quads) { this(bone, new Vector3f(), 0, STILL, false, new Vector3f(), quads); }

        boolean moves() { return sway != 0 || !Float.isNaN(stride); }

        boolean staticOnBone() { return !moves() && !crown && root.lengthSquared() == 0; }
    }

    private final List<Part> parts = new ArrayList<>();

    private WornMesh() {}

    /** Merges static, non-crown parts that share a bone so each bone transforms once per draw (#1880). */
    private WornMesh compact() {
        if (parts.size() < 2) return this;
        Map<Bone, List<Quad>> merged = new java.util.EnumMap<>(Bone.class);
        List<Part> kept = new ArrayList<>(parts.size());
        for (Part p : parts) {
            if (p.staticOnBone()) {
                merged.computeIfAbsent(p.bone, b -> new ArrayList<>()).addAll(p.quads);
            } else {
                kept.add(p);
            }
        }
        parts.clear();
        merged.forEach((b, quads) -> parts.add(new Part(b, quads)));
        parts.addAll(kept);
        return this;
    }

    /** Boxes alone. */
    public static WornMesh cubes(List<Cube> cubes) { return cubes(cubes, List.of()); }

    /**
     * Boxes, each cut round the boxes {@code around} it on its bone: those of firmer parts worn with it, so that hair
     * parts round a horn instead of passing through it (docs/characters.md, Boxes). tools/skins/carve.py cuts the same.
     */
    public static WornMesh cubes(List<Cube> cubes, List<Cube> around) {
        WornMesh m = new WornMesh();
        for (Cube c : cubes) m.add(c, around);
        return m.compact();
    }

    /** A garment: its shell and overlay as {@code image} paints them, and its boxes. */
    public static WornMesh garment(Fit fit, NativeImage image, boolean slim, List<Cube> cubes) {
        return garment(fit, image, slim, cubes, List.of());
    }

    /** The same, its boxes cut round {@code around} (the firmer parts of the look it is worn on). */
    public static WornMesh garment(Fit fit, NativeImage image, boolean slim, List<Cube> cubes, List<Cube> around) {
        WornMesh m = cubes(cubes, around);
        for (Bone b : Bone.values()) {
            float off = fit.off + (b == Bone.LEFT_LEG ? 0.01f : 0);   // the legs overlap: keep their faces in two planes
            List<Quad> quads = new ArrayList<>();
            if (fit.shell.contains(b)) box(Box.base(b, slim), off, image, quads);
            if (fit.over.contains(b)) thick(Box.overlay(b, slim), off, THICK, image, quads);
            if (!quads.isEmpty()) m.parts.add(new Part(b, quads));
        }
        return m.compact();
    }

    /** A skin's overlays (hat, jacket, sleeves, trouser legs) standing off the body. */
    public static WornMesh overlays(NativeImage skin, boolean slim) {
        WornMesh m = new WornMesh();
        for (Bone b : Bone.values()) {
            List<Quad> quads = new ArrayList<>();
            thick(Box.overlay(b, slim), b == Bone.LEFT_LEG ? 0.01f : 0, b == Bone.HEAD ? SKIN_HEAD : SKIN_BODY, skin, quads);
            if (!quads.isEmpty()) m.parts.add(new Part(b, quads));
        }
        return m;
    }

    /**
     * Draws it on {@code model} as it is posed. Boxes that sway do so by {@code age} (ticks) and more the faster the
     * wearer walks ({@code walk}, 0 to 1); boxes that stride step with the walk ({@link #stride}); {@code hatted} leaves
     * out the boxes that rise over the crown.
     */
    public void draw(PoseStack pose, VertexConsumer out, HumanoidModel<?> model, float age, float walk, boolean hatted,
                     int light, int overlay) {
        draw(pose, out, model, age, walk, hatted, light, overlay, 0xFFFFFFFF, 1, true);
    }

    /** The same, skipping {@link #thick} wall quads when {@code walls} is false (distance LOD past 16 blocks, #1880). */
    public void draw(PoseStack pose, VertexConsumer out, HumanoidModel<?> model, float age, float walk, boolean hatted,
                     int light, int overlay, boolean walls) {
        draw(pose, out, model, age, walk, hatted, light, overlay, 0xFFFFFFFF, 1, walls);
    }

    /**
     * The same in {@code colour} (ARGB, multiplied into the texture: a glow pass draws it dim at full light), each box
     * {@code grow} times its size about where it meets its bone, so a horn that grows stays rooted in the head (#1744).
     */
    public void draw(PoseStack pose, VertexConsumer out, HumanoidModel<?> model, float age, float walk, boolean hatted,
                     int light, int overlay, int colour, float grow) {
        draw(pose, out, model, age, walk, hatted, light, overlay, colour, grow, true);
    }

    public void draw(PoseStack pose, VertexConsumer out, HumanoidModel<?> model, float age, float walk, boolean hatted,
                     int light, int overlay, int colour, float grow, boolean walls) {
        for (Part p : parts) {
            ModelPart bone = p.bone.of(model);
            if (!bone.visible || hatted && p.crown) continue;
            pose.pushPose();
            bone.translateAndRotate(pose);
            if (p.moves()) {
                pose.translate(p.pivot.x / 16, p.pivot.y / 16, p.pivot.z / 16);
                if (p.sway != 0) pose.mulPose(Axis.ZP.rotationDegrees(p.sway * (Mth.sin(age * 0.08f) + 1.5f * walk * Mth.sin(age * 0.35f))));
                if (walk > 0 && !Float.isNaN(p.stride)) stride(pose, age, walk, p.stride);
                pose.translate(-p.pivot.x / 16, -p.pivot.y / 16, -p.pivot.z / 16);
            }
            if (grow != 1) {
                pose.translate(p.root.x / 16, p.root.y / 16, p.root.z / 16);
                pose.scale(grow, grow, grow);
                pose.translate(-p.root.x / 16, -p.root.y / 16, -p.root.z / 16);
            }
            emit(pose, out, p, light, overlay, colour, walls);
            pose.popPose();
        }
    }

    /**
     * Only its boxes on {@code bone}, at rest, in the pose as it stands, which is taken to be that bone's own frame: a
     * head drawn with no body under it (a grave's skull, #2840).
     */
    public void drawBone(PoseStack pose, VertexConsumer out, Bone bone, int light, int overlay) {
        for (Part p : parts) if (p.bone == bone) emit(pose, out, p, light, overlay, 0xFFFFFFFF, true);
    }

    private static void emit(PoseStack pose, VertexConsumer out, Part p, int light, int overlay, int colour, boolean walls) {
        // as vanilla's ModelPart.Cube.compile: the normal once a face, each corner through one scratch vector, and the
        // whole vertex in one call, which the buffer writes on its fast path
        PoseStack.Pose at = pose.last();
        Matrix4f m = at.pose();
        for (Quad q : p.quads) {
            if (!walls && q.wall) continue;
            Vector3f n = at.transformNormal(q.nx, q.ny, q.nz, NORMAL);
            float nx = n.x, ny = n.y, nz = n.z;
            for (int i = 0; i < 4; i++) {
                Vector3f c = m.transformPosition(q.at[i * 3], q.at[i * 3 + 1], q.at[i * 3 + 2], CORNER);
                out.addVertex(c.x, c.y, c.z, colour, q.uv[i * 2], q.uv[i * 2 + 1], overlay, light, nx, ny, nz);
            }
        }
    }

    /**
     * A step about the pivot, {@code phase} turns into it: the box reaches fore and aft, at full length while it is
     * planted and pushing back, and bunched up and fat as it is lifted and swung forward, so a skirt of arms out of step
     * with each other ripples round and slurps along. Never longer than at rest, so the tips stay out of the ground.
     */
    private static void stride(PoseStack pose, float age, float walk, float phase) {
        float t = age * GAIT + phase * Mth.TWO_PI;
        pose.mulPose(Axis.XP.rotationDegrees(walk * REACH * Mth.sin(t)));
        float tall = 1 - walk * SLURP * (1 - Mth.cos(t)) / 2, fat = 1 / Mth.sqrt(tall);
        pose.scale(fat, tall, fat);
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
        parts.add(new Part(c.bone, c.pivot, c.sway, c.stride, crown, root(c), quads));
    }

    private void add(Cube c, List<Cube> around) {
        List<float[]> holes = new ArrayList<>();
        for (Cube a : around) {
            float[] h = c.bone.meets(a.bone) ? hole(c, a) : null;
            if (h != null) holes.add(h);
        }
        if (holes.isEmpty()) {
            add(c);
            return;
        }
        List<float[]> pieces = List.of(whole(c));
        for (float[] h : holes) {
            List<float[]> next = new ArrayList<>();
            for (float[] p : pieces) cut(p, h, next);
            pieces = next;
        }
        Box box = new Box(c.u, c.v, c.w, c.h, c.d, c.at);
        List<Quad> quads = new ArrayList<>();
        for (float[] p : pieces) for (Face f : box.faces()) quads.add(piece(c, f, p));
        parts.add(new Part(c.bone, c.pivot, c.sway, c.stride, c.bone == Bone.HEAD && c.at.y < CROWN_Y, root(c), quads));
    }

    /** The point of its bone's own box nearest the middle of {@code c}: where it is rooted. */
    private static Vector3f root(Cube c) {
        float[] b = bounds(c);
        float[] at = new float[3];
        for (int k = 0; k < 3; k++) {
            at[k] = Mth.clamp((b[k] + b[k + 3]) / 2, c.bone.mid[k] - c.bone.half[k], c.bone.mid[k] + c.bone.half[k]);
        }
        return new Vector3f(at[0], at[1], at[2]);
    }

    /** A box in its own frame, grown, before its turn: least corner, then greatest. */
    private static float[] whole(Cube c) {
        return new float[] {-c.grow.x, -c.grow.y, -c.grow.z, c.w + c.grow.x, c.h + c.grow.y, c.d + c.grow.z};
    }

    /** A box's corners on its bone. */
    private static float[] bounds(Cube a) {
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        float[] of = whole(a);
        for (int i = 0; i < 8; i++) {
            Vector3f p = turned(new Vector3f(of[(i & 1) == 0 ? 0 : 3], of[(i & 2) == 0 ? 1 : 4], of[(i & 4) == 0 ? 2 : 5])
                    .add(a.at), a.pivot, a.turn);
            float[] xyz = {p.x, p.y, p.z};
            for (int k = 0; k < 3; k++) {
                b[k] = Math.min(b[k], xyz[k]);
                b[k + 3] = Math.max(b[k + 3], xyz[k]);
            }
        }
        return b;
    }

    /**
     * Where firmer box {@code a}'s parting lies in box {@code c}'s own frame, within it; null when they don't meet. The
     * parting is {@code a}'s bounds run out away from the middle of {@code c}'s bone along the side it stands from, so a
     * firmer part is never buried in a softer one: an ear stands in a parting of the hair, a horn rises out of a gap, and
     * hair hanging past a collar is cut below its top.
     */
    private static float[] hole(Cube c, Cube a) {
        float[] of = bounds(a), in = whole(c);
        int k0 = 0;
        float most = -1;
        for (int k = 0; k < 3; k++) {
            float off = Math.abs(((of[k] + of[k + 3]) / 2 - c.bone.mid[k]) / c.bone.half[k]);
            if (off > most) {
                most = off;
                k0 = k;
            }
        }
        if ((of[k0] + of[k0 + 3]) / 2 > c.bone.mid[k0]) of[k0 + 3] = OUT;
        else of[k0] = -OUT;
        float[] h = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int i = 0; i < 8; i++) {
            Vector3f p = new Vector3f(of[(i & 1) == 0 ? 0 : 3], of[(i & 2) == 0 ? 1 : 4], of[(i & 4) == 0 ? 2 : 5]);
            Vector3f q = unturned(p, c.pivot, c.turn).sub(c.at);
            float[] xyz = {q.x, q.y, q.z};
            for (int k = 0; k < 3; k++) {
                h[k] = Math.min(h[k], xyz[k]);
                h[k + 3] = Math.max(h[k + 3], xyz[k]);
            }
        }
        for (int k = 0; k < 3; k++) {
            h[k] = Math.max(h[k], in[k]);
            h[k + 3] = Math.min(h[k + 3], in[k + 3]);
            if (h[k + 3] - h[k] < MIN_CUT) return null;
        }
        return h;
    }

    /** A box less a hole: up to six boxes, slabs along x, then y, then z. */
    private static void cut(float[] p, float[] h, List<float[]> out) {
        float[] lo = new float[3], hi = new float[3];
        for (int k = 0; k < 3; k++) {
            lo[k] = Math.max(p[k], h[k]);
            hi[k] = Math.min(p[k + 3], h[k + 3]);
            if (hi[k] - lo[k] < MIN_CUT) {
                out.add(p);
                return;
            }
        }
        float[] rest = p.clone();
        for (int k = 0; k < 3; k++) {
            if (lo[k] > rest[k]) {
                float[] s = rest.clone();
                s[k + 3] = lo[k];
                out.add(s);
                rest[k] = lo[k];
            }
            if (hi[k] < rest[k + 3]) {
                float[] s = rest.clone();
                s[k] = hi[k];
                out.add(s);
                rest[k + 3] = hi[k];
            }
        }
    }

    /** Face {@code f} of piece {@code p} of box {@code c}, on its bone, painted with the texels of the box's own face. */
    private static Quad piece(Cube c, Face f, float[] p) {
        float[] at = new float[12], uv = new float[8];
        float[] n = {f.normal.x, f.normal.y, f.normal.z}, du = {f.du.x, f.du.y, f.du.z}, dv = {f.dv.x, f.dv.y, f.dv.z};
        float[] size = {c.w, c.h, c.d}, g = {c.grow.x, c.grow.y, c.grow.z}, o = {f.origin.x, f.origin.y, f.origin.z};
        for (int i = 0; i < 4; i++) {
            float a = i == 1 || i == 2 ? 1 : 0, b = i >= 2 ? 1 : 0, tu = 0, tv = 0;
            float[] q = new float[3];
            for (int k = 0; k < 3; k++) {
                float lo = p[k], hi = p[k + 3];
                if (n[k] != 0) q[k] = n[k] > 0 ? hi : lo;
                else if (du[k] != 0) q[k] = (du[k] > 0 ? lo : hi) + du[k] * a * (hi - lo);
                else q[k] = (dv[k] > 0 ? lo : hi) + dv[k] * b * (hi - lo);
                float own = (q[k] + g[k]) / (1 + 2 * g[k] / size[k]);   // back from grown to the box's own pixels
                tu += (own - o[k]) * du[k];
                tv += (own - o[k]) * dv[k];
            }
            Vector3f on = turned(new Vector3f(q[0], q[1], q[2]).add(c.at), c.pivot, c.turn);
            at[i * 3] = on.x;
            at[i * 3 + 1] = on.y;
            at[i * 3 + 2] = on.z;
            uv[i * 2] = f.u + tu;
            uv[i * 2 + 1] = f.v + tv;
        }
        Vector3f normal = turned(new Vector3f(f.normal), new Vector3f(), c.turn);
        return new Quad(at, uv, normal.x, normal.y, normal.z);
    }

    private static Vector3f unturned(Vector3f p, Vector3f pivot, Vector3f degrees) {
        return p.sub(pivot).rotateZ(-degrees.z * Mth.DEG_TO_RAD).rotateY(-degrees.y * Mth.DEG_TO_RAD)
                .rotateX(-degrees.x * Mth.DEG_TO_RAD).add(pivot);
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
            out.add(new Quad(at, uv, n.x, n.y, n.z, true));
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
