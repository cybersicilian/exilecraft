package com.cybersicilian.exile_core.client.perf;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.IdentityHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Only Macaw's three private static chair inputs can enter the table.
 * A subclass constructor first calculates the Modern shape and then its own.
 * Leave both virtual calls and every direction-map write in place. */
public final class ChairRotations {
    private static final String CHAIR = "com.mcwfurnitures.kikoz.objects.chairs.";
    private static final IdentityHashMap<VoxelShape, AtomicReferenceArray<VoxelShape>> SHAPES =
            new IdentityHashMap<>(3);

    private ChairRotations() {}

    public static VoxelShape rotate(Object chair, VoxelShape declared, Direction direction, VoxelShape source,
                                    Operation<VoxelShape> original) {
        String name = chair.getClass().getName();
        if (source == null || source.getClass() != ArrayVoxelShape.class || direction == null
                || !(name.equals(CHAIR + "ModernChair") || name.equals(CHAIR + "ClassicChair")
                || name.equals(CHAIR + "StripedChair"))) return original.call(direction, source);

        AtomicReferenceArray<VoxelShape> entries;
        synchronized (SHAPES) {
            entries = SHAPES.get(source);
            if (entries == null && declared == source && SHAPES.size() < 3) {
                entries = new AtomicReferenceArray<>(Direction.values().length);
                SHAPES.put(source, entries);
            }
        }
        if (entries == null) return original.call(direction, source);
        int index = direction.ordinal();
        var known = entries.get(index);
        if (known != null) return known;
        var computed = original.call(direction, source);
        if (computed != null) entries.compareAndSet(index, null, computed);
        return computed;
    }
}
