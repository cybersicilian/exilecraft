package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_core.world.WaterPlan;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * A bridge starts only where both its ends stand on dry ground (#3192). A bridge mod (Abridged) measures its crossing
 * from the noise, which shows only the sea's water; the drainage plan's rivers and lakes are painted in after every
 * structure stands, and may be wider than the gap the bridge measured or lie across its end, so a short stone bridge
 * was left ending halfway over a river. A structure tagged {@code #exile_wilderness:spans_water} is refused when the
 * plan ({@link WaterPlan}) puts water under either end of its pieces' box: the middle of the end and a few blocks in,
 * where its abutment stands. No plan yet reads as dry, as {@link DryLand} reads it.
 */
public final class BridgeEnds {
    public static final TagKey<Structure> SPANS_WATER =
            TagKey.create(Registries.STRUCTURE, ExileWilderness.id("spans_water"));
    /** How far in from each end of the box the plan is read: the abutment and the first of the deck. */
    static final int ABUTMENT = 3;

    private BridgeEnds() {
    }

    /** True when this bridge's start would leave an end standing in the plan's water. */
    static boolean refuses(Structure structure, Structure.GenerationContext ctx, Structure.GenerationStub stub) {
        if (!(ctx.chunkGenerator().getBiomeSource() instanceof RingBiomeSource)
                || !ctx.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(structure).is(SPANS_WATER)) {
            return false;
        }
        BoundingBox box = stub.getPiecesBuilder().getBoundingBox();
        boolean alongX = box.getXSpan() >= box.getZSpan();
        int midX = (box.minX() + box.maxX()) >> 1;
        int midZ = (box.minZ() + box.maxZ()) >> 1;
        for (int in = 0; in <= ABUTMENT; in++) {
            boolean wet = alongX
                    ? wet(box.minX() + in, midZ) || wet(box.maxX() - in, midZ)
                    : wet(midX, box.minZ() + in) || wet(midX, box.maxZ() - in);
            if (wet) {
                return true;
            }
        }
        return false;
    }

    private static boolean wet(int x, int z) {
        WaterPlan.Kind k = WaterPlan.at(x, z);
        return k == WaterPlan.Kind.STREAM || k == WaterPlan.Kind.RIVER || k == WaterPlan.Kind.LAKE;
    }
}
