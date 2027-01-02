package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.pottery.KilnHatchBlockEntity;
import com.cybersicilian.exile_core.smelting.BlastFurnaceBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Resolve the one retained work cell. Neither a warm body nor an event
 * from a previous fitting is sufficient evidence of a new operation. */
public final class ThermalMotion {
    private ThermalMotion() {}

    static boolean supports(PhysicalRoute r) {
        return r.kind()==PhysicalRoute.Kind.KILN || r.kind()==PhysicalRoute.Kind.BLOOMERY;
    }

    @Nullable static BlockEntity cell(FormedMasterBlockEntity m,ActivityState a) {
        if (a==null || !supports(a.route) || m.isRemoved() || m.getLevel()==null
                || !a.sample.contains("cell",Tag.TAG_LONG) || a.data!=m.data() || a.turn!=m.rotation()) return null;
        var pos=BlockPos.of(a.sample.getLong("cell"));
        boolean kiln=a.route.kind()==PhysicalRoute.Kind.KILN;
        if (!a.sample.getString("kind").equals(kiln?"kiln":"bloomery")
                || !PhysicalRoute.cell(pos).equals(a.route.at(kiln?"hatch":"tap"))) return null;
        var at=ActivityState.world(m,pos);
        if (!m.getLevel().hasChunkAt(at)) return null;
        var kept=m.getLevel().getBlockEntity(at);
        if (kept==null || kept.isRemoved()) return null;
        if (kiln && kept instanceof KilnHatchBlockEntity hatch && hatch.box()!=null) {
            int n=(int)a.route.limit("width");
            var box=hatch.box();
            if (n==box.sizeX() && n==box.sizeZ() && n==box.sizeY()) return kept;
        }
        if (!kiln && kept instanceof BlastFurnaceBlockEntity hearth && a.sample.getInt("height")==a.route.limit("levels"))
            return hearth;
        return null;
    }

    /** Fallback for the old column dressing on uninstrumented worlds. */
    public static boolean column(FormedMasterBlockEntity m,BlastFurnaceBlockEntity hearth) {
        return cell(m,ActivityState.of(m))==hearth;
    }

    static boolean matches(ActivityPulse e,ActivityState a,boolean incoming) {
        var at=incoming?e.to():e.from();
        return at!=null && at.asLong()==a.sample.getLong("cell");
    }

    static CarrierPose draw(WorkshopFrame frame,BlockEntity kept) {
        if (kept instanceof KilnHatchBlockEntity hatch) return KilnGuide.draw(frame,hatch);
        return BloomCharge.draw(frame,(BlastFurnaceBlockEntity)kept);
    }
}
