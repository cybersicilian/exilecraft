package com.cybersicilian.exile.compat.celestech;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Reused storage for CelesTech's sky sprites (#1362). CelesTech 0.1.10 rebuilds every star, planet and glow as fresh
 * objects each frame: about twelve {@code Vector3f}s, a corner table and two coordinate arrays per sprite placed, a
 * {@code float[25]} per quad and a growing list per texture, which made it the largest mod allocation site on the
 * render thread (about 4% of the game's garbage). The look is unchanged: {@link #corners} makes the same JOML calls in
 * the same order on scratch vectors, and every pooled quad has all 25 of its floats written before it is drawn.
 *
 * <p>The pool lives for one top-level {@code DibujoCielo.sprites} call, which builds the sprites and draws them before
 * it returns; the next call reuses it. Render thread only. A nested call, or one after a call that threw (its end was
 * never counted), leaves pooling off and CelesTech allocates as before.
 */
public final class SkySprites {
    private static final ArrayList<float[]> QUADS = new ArrayList<>();
    private static final ArrayList<ArrayList<float[]>> LISTS = new ArrayList<>();
    private static int quadsUsed;
    private static int listsUsed;
    private static int depth;
    private static boolean active;

    private static final Vector3fc ACROSS = new Vector3f(1.0F, 0.0F, 0.0F);
    private static final Vector3fc UP = new Vector3f(0.0F, 1.0F, 0.0F);
    private static final Vector3f DIRECTION = new Vector3f();
    private static final Vector3f RIGHT = new Vector3f();
    private static final Vector3f TOP = new Vector3f();
    private static final Vector3f SIDE = new Vector3f();
    private static final Vector3f RISE = new Vector3f();
    private static final Vector3f CENTRE = new Vector3f();
    private static final Vector3f TERM = new Vector3f();
    /** CelesTech's corner table: x and y on the sprite, then u and v. */
    private static final float[][] CORNERS = {{-1.0F, -1.0F, 0.0F, 0.0F}, {-1.0F, 1.0F, 0.0F, 1.0F},
            {1.0F, 1.0F, 1.0F, 1.0F}, {1.0F, -1.0F, 1.0F, 0.0F}};
    private static final float[] XYZ = new float[12];
    private static final float[] UV = {0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F};

    private SkySprites() {
    }

    /** At the head of {@code DibujoCielo.sprites}: a top-level call on the render thread starts the pool over. */
    public static void begin() {
        if (!RenderSystem.isOnRenderThread()) return;
        depth++;
        active = depth == 1;
        if (active) {
            quadsUsed = 0;
            listsUsed = 0;
        }
    }

    /** At its return. */
    public static void end() {
        if (!RenderSystem.isOnRenderThread()) return;
        depth--;
        active = false;
    }

    /** Whether the sprite being placed now may use the pool. */
    public static boolean pooling() {
        return active && RenderSystem.isOnRenderThread();
    }

    /** A quad's 25 floats, reused; the caller writes all of them. */
    public static float[] quad() {
        if (quadsUsed == QUADS.size()) QUADS.add(new float[25]);
        return QUADS.get(quadsUsed++);
    }

    /** An empty quad list for one texture of one layer, reused with its capacity (a {@code computeIfAbsent} function). */
    public static List<float[]> list(Object texture) {
        if (listsUsed == LISTS.size()) LISTS.add(new ArrayList<>());
        ArrayList<float[]> list = LISTS.get(listsUsed++);
        list.clear();
        return list;
    }

    /**
     * CelesTech's {@code Sprites.poner} corners into {@link #xyz()}, with {@link #uv()} beside them: a sprite of
     * half-width {@code size} and half-height {@code size * aspect}, 100 blocks out along {@code direction}, shifted by
     * {@code shiftX} and {@code shiftY} on its own axes and turned by {@code spin} radians.
     */
    public static void corners(Vec3 direction, float shiftX, float shiftY, float size, float aspect, float spin) {
        Vector3f d = DIRECTION.set((float) direction.x, (float) direction.y, (float) direction.z);
        Vector3fc up = Math.abs(direction.y) > 0.95 ? ACROSS : UP;
        Vector3f right = RIGHT.set(d).cross(up).normalize();
        Vector3f top = TOP.set(d).cross(right).normalize();
        float cos = Mth.cos(spin);
        float sin = Mth.sin(spin);
        Vector3f side = SIDE.set(right).mul(cos).add(TERM.set(top).mul(sin));
        Vector3f rise = RISE.set(top).mul(cos).sub(TERM.set(right).mul(sin));
        Vector3f centre = CENTRE.set(d).mul(100.0F).add(TERM.set(side).mul(shiftX)).add(TERM.set(rise).mul(shiftY));
        float width = size;
        float height = size * aspect;
        for (int i = 0; i < 4; i++) {
            float[] k = CORNERS[i];
            XYZ[i * 3] = centre.x + side.x * k[0] * width + rise.x * k[1] * height;
            XYZ[i * 3 + 1] = centre.y + side.y * k[0] * width + rise.y * k[1] * height;
            XYZ[i * 3 + 2] = centre.z + side.z * k[0] * width + rise.z * k[1] * height;
        }
    }

    /** The corners {@link #corners} last wrote; read at once, before the next sprite. */
    public static float[] xyz() {
        return XYZ;
    }

    /** The corners' texture coordinates (the same for every sprite; never written). */
    public static float[] uv() {
        return UV;
    }
}
