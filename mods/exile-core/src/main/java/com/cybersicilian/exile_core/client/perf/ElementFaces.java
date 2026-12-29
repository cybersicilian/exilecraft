package com.cybersicilian.exile_core.client.perf;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.ref.WeakReference;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.ExtraFaceData;
import org.joml.Quaternionf;

/** Small cache for repeated stock element bakes. No model, sprite, list or face is kept alive. */
public final class ElementFaces {
    @FunctionalInterface
    public interface Bake {
        BakedQuad apply(BlockElement part, BlockElementFace face, TextureAtlasSprite sprite, Direction side, ModelState state);
    }

    private static final int SIZE = 16384;
    private final AtomicReferenceArray<Entry> slots = new AtomicReferenceArray<>(SIZE);
    private final int[] lastMiss = new int[SIZE];
    // Resolve handles once. Stable call sites let HotSpot inline the guarded reads.
    private static final VarHandle FLAGS, NORMAL, FACING, TRANSLUCENT, EULER;
    static {
        SharedFaces.Layout layout = null;
        VarHandle rotation = null;
        try {
            var caller = MethodHandles.lookup();
            if (fields(BlockElementRotation.class) == 5) {
                rotation = MethodHandles.privateLookupIn(BlockElementRotation.class, caller)
                        .findVarHandle(BlockElementRotation.class, "theSift$euler", Quaternionf.class);
                layout = SharedFaces.layout(caller);
            }
        } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
            // Different providers or inaccessible fields leave baking untouched.
        }
        FLAGS = layout == null ? null : layout.flags();
        NORMAL = layout == null ? null : layout.normal();
        FACING = layout == null ? null : layout.facing();
        TRANSLUCENT = layout == null ? null : layout.translucent();
        EULER = rotation;
    }

    private ElementFaces() {}

    public static boolean accepts(String name, TextureAtlasSprite sprite) {
        if (name == null) return false;
        if (name.startsWith("handcrafted:block/")) return true;
        if (!name.startsWith("everycomp:block/hc/") || sprite.getClass() != TextureAtlasSprite.class)
            return false;
        // The same numbered face can resolve to wood or fabric depending on the parent.
        var id = sprite.contents().name();
        if (!id.getNamespace().equals("handcrafted")) return false;
        var path = id.getPath();
        return path.startsWith("block/table/sheet/") || path.startsWith("block/fancy_bed/cushion/");
    }

    private static int fields(Class<?> type) {
        int n = 0;
        for (var f : type.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers())) ++n;
        return n;
    }

    public static ElementFaces bind() {
        return FLAGS == null ? null : new ElementFaces();
    }

    private static int bits(float value) { return Float.floatToRawIntBits(value); }

    // The hash only selects a slot. Equality checks every input used by FaceBakery.
    private static int hash(BlockElement p, float[] uv, TextureAtlasSprite sprite, Direction side) {
        int h = System.identityHashCode(sprite);
        h = 31 * h + bits(p.from.x);
        h = 31 * h + bits(p.from.y);
        h = 31 * h + bits(p.from.z);
        h = 31 * h + bits(p.to.x);
        h = 31 * h + bits(p.to.y);
        h = 31 * h + bits(p.to.z);
        h = 31 * h + bits(uv[0]);
        h = 31 * h + bits(uv[1]);
        h = (h ^ (h >>> 16)) * 0x9e3779b9 + side.ordinal();
        return h ^ (h >>> 16);
    }

    public BakedQuad bake(BlockElement p, BlockElementFace f, TextureAtlasSprite sprite, Direction side,
                          ModelState state, Bake original) {
        var r = p.rotation;
        var uv = f.uv();
        if (state != BlockModelRotation.X0_Y0 || p.getClass() != BlockElement.class
                || sprite.getClass() != TextureAtlasSprite.class || f.faceData() != ExtraFaceData.DEFAULT
                || uv.getClass() != BlockFaceUV.class || uv.uvs == null || uv.uvs.length != 4
                || (r != null && (EULER.get(r) != null || r.origin() == null || r.axis() == null)))
            return original.apply(p, f, sprite, side, state);
        int hash = hash(p, uv.uvs, sprite, side);
        int slot = hash & (SIZE - 1);
        var entry = slots.get(slot);
        if (entry != null) {
            var match = entry.match(p, f, sprite, side);
            if (match != null) return match;
        }
        // FaceBakery temporarily shrinks UVs in place. Work on private coordinates so
        // concurrent eligible bakes cannot observe each other's intermediate values.
        var local = new BlockElementFace(f.cullForDirection(), f.tintIndex(), f.texture(),
                new BlockFaceUV(uv.uvs.clone(), uv.rotation), ExtraFaceData.DEFAULT, f.parent());
        var quad = original.apply(p, local, sprite, side, state);
        // Demand a second miss before displacing a live entry. A racing write
        // to this hint can only change admission, never the equality check.
        if (entry != null && !entry.refersTo(null) && lastMiss[slot] != hash) {
            lastMiss[slot] = hash;
            return quad;
        }
        if (quad.getClass() == BakedQuad.class && quad.getVertices().length == 32 && quad.hasAmbientOcclusion()
                && quad.getSprite() == sprite && quad.getTintIndex() == f.tintIndex() && quad.isShade() == p.shade)
            slots.lazySet(slot, new Entry(p, local.uv(), side, quad));
        return quad;
    }

    private static final class Entry extends WeakReference<BakedQuad> {
        final int ax, ay, az, bx, by, bz, u0, v0, u1, v1, turn;
        final Direction side, actual;
        final Direction.Axis axis;
        final int x, y, z, angle;
        final boolean rescale;
        final int flags, normal;
        final Object facing, translucent;
        final int[] data;

        Entry(BlockElement p, BlockFaceUV uv, Direction d, BakedQuad q) {
            super(q);
            side = d;
            actual = q.getDirection();
            ax = bits(p.from.x); ay = bits(p.from.y); az = bits(p.from.z);
            bx = bits(p.to.x); by = bits(p.to.y); bz = bits(p.to.z);
            u0 = bits(uv.uvs[0]); v0 = bits(uv.uvs[1]); u1 = bits(uv.uvs[2]); v1 = bits(uv.uvs[3]);
            turn = uv.rotation;
            var r = p.rotation;
            axis = r == null ? null : r.axis();
            angle = r == null ? 0 : bits(r.angle());
            rescale = r != null && r.rescale();
            x = r == null ? 0 : bits(r.origin().x);
            y = r == null ? 0 : bits(r.origin().y);
            z = r == null ? 0 : bits(r.origin().z);
            flags = (int) FLAGS.get(q);
            normal = (int) NORMAL.get(q);
            facing = FACING.get(q);
            translucent = TRANSLUCENT.get(q);
            data = q.getVertices().clone();
        }

        BakedQuad match(BlockElement p, BlockElementFace f, TextureAtlasSprite sprite, Direction d) {
            if (side != d || turn != f.uv().rotation) return null;
            var q = get();
            if (q == null || q.getSprite() != sprite || q.getTintIndex() != f.tintIndex() || q.isShade() != p.shade)
                return null;
            var a = f.uv().uvs;
            if (ax != bits(p.from.x) || ay != bits(p.from.y) || az != bits(p.from.z)
                    || bx != bits(p.to.x) || by != bits(p.to.y) || bz != bits(p.to.z)
                    || u0 != bits(a[0]) || v0 != bits(a[1]) || u1 != bits(a[2]) || v1 != bits(a[3])) return null;
            var r = p.rotation;
            if (r == null ? axis != null : axis != r.axis() || angle != bits(r.angle()) || rescale != r.rescale()
                    || x != bits(r.origin().x) || y != bits(r.origin().y) || z != bits(r.origin().z)) return null;
            // FerriteCore can replace the array with an equal one. Only the words must match.
            return q.getDirection() == actual && q.hasAmbientOcclusion() && Arrays.equals(data, q.getVertices())
                    && flags == (int) FLAGS.get(q) && normal == (int) NORMAL.get(q)
                    && facing == FACING.get(q) && translucent == TRANSLUCENT.get(q) ? q : null;
        }
    }
}
