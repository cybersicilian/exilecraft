package com.cybersicilian.exile_core.paint.client;

import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.PaintCarry;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import it.unimi.dsi.fastutil.ints.IntIterator;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;

/**
 * Ghost-coated blocks riding a Create contraption follow the reveal at once (#1597): a contraption's blocks are meshed
 * once, so when the reveal turns on or off each contraption carrying a Ghost re-meshes (Create's own
 * {@code invalidateClientContraptionStructure}: the cached mesh, and the Flywheel visual by its structure version).
 * Riding block entities need nothing: they are drawn each frame ({@code ContraptionBlockEntityPaintMixin}). Only loaded
 * with Create.
 */
final class PaintContraptions {
    private PaintContraptions() {}

    static void revealChanged(ClientLevel level) {
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof AbstractContraptionEntity entity)) continue;
            Contraption contraption = entity.getContraption();
            if (contraption instanceof PaintCarry.Carrier carrier && anyGhost(carrier)) contraption.invalidateClientContraptionStructure();
        }
    }

    private static boolean anyGhost(PaintCarry.Carrier carrier) {
        for (IntIterator it = carrier.exile$paint().values().iterator(); it.hasNext(); ) {
            if (Paint.ghost(it.nextInt())) return true;
        }
        return false;
    }
}
