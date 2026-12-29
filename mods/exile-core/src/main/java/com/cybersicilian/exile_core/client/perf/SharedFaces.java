package com.cybersicilian.exile_core.client.perf;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.ref.WeakReference;
import java.lang.reflect.Modifier;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.UnaryOperator;
import net.minecraft.client.renderer.block.model.BakedQuad;

/** Coalesce finished plain faces that already share FerriteCore's vertex array.
 * A collision or a collected entry only forfeits reuse. No reader or frame hook. */
public final class SharedFaces implements UnaryOperator<Object> {
    private final AtomicReferenceArray<WeakReference<BakedQuad>> slots = new AtomicReferenceArray<>(8192);
    private final int[] lastMiss = new int[slots.length()];
    private final VarHandle flags, normal, facing, translucent;

    private SharedFaces(MethodHandles.Lookup caller) throws ReflectiveOperationException {
        var layout = layout(caller);
        flags = layout.flags;
        normal = layout.normal;
        facing = layout.facing;
        translucent = layout.translucent;
    }

    record Layout(VarHandle flags, VarHandle normal, VarHandle facing, VarHandle translucent) {}

    static Layout layout(MethodHandles.Lookup caller) throws ReflectiveOperationException {
        int count = 0;
        for (var field : BakedQuad.class.getDeclaredFields())
            if (!Modifier.isStatic(field.getModifiers())) count++;
        // Six NeoForge fields, three Sodium fields, one More Culling field.
        if (count != 10 || BakedQuad.class.getSuperclass() != Object.class)
            throw new NoSuchFieldException("unknown face layout");
        var type = BakedQuad.class;
        var lookup = MethodHandles.privateLookupIn(type, caller);
        // Byte flags widen to int and the three opacity codes box to cached Byte identities.
        boolean packed = type.getDeclaredField("flags").getType() == byte.class;
        var flags = lookup.findVarHandle(type, "flags", packed ? byte.class : int.class);
        var normal = lookup.findVarHandle(type, "normal", int.class);
        var facing = lookup.unreflectVarHandle(type.getDeclaredField("normalFace"));
        var translucent = lookup.findVarHandle(type, "moreculling$hasTranslucency", packed ? byte.class : Boolean.class);
        if (!facing.varType().getName().equals("net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing"))
            throw new NoSuchFieldException("normalFace");
        return new Layout(flags, normal, facing, translucent);
    }

    /** Resolve once inside the model builder's module. Keep other layouts untouched. */
    public static UnaryOperator<Object> bind(MethodHandles.Lookup caller) {
        try {
            return new SharedFaces(caller);
        } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
            // No module opens or forced access.
        }
        return UnaryOperator.identity();
    }

    @Override public Object apply(Object value) {
        if (value == null || value.getClass() != BakedQuad.class) return value;
        var face = (BakedQuad) value;
        int[] vertices = face.getVertices();
        if (vertices == null || vertices.length != 32 || face.getSprite() == null) return value;
        int hash = System.identityHashCode(vertices);
        int slot = (hash ^ (hash >>> 16)) & (slots.length() - 1);
        var ref = slots.get(slot);
        var other = ref == null ? null : ref.get();
        if (other != null && other.getVertices() == vertices && other.getSprite() == face.getSprite()
                && other.getDirection() == face.getDirection() && other.getTintIndex() == face.getTintIndex()
                && other.isShade() == face.isShade() && other.hasAmbientOcclusion() == face.hasAmbientOcclusion()
                && (int) flags.get(other) == (int) flags.get(face) && (int) normal.get(other) == (int) normal.get(face)
                && facing.get(other) == facing.get(face) && translucent.get(other) == translucent.get(face))
            return other;
        // A stream of unrelated geometry should not allocate one reference per face.
        // A racing miss only changes admission. It never establishes equality.
        if (other != null && other.getVertices() != vertices && lastMiss[slot] != hash) {
            lastMiss[slot] = hash;
            return face;
        }
        slots.lazySet(slot, new WeakReference<>(face));
        return face;
    }
}
