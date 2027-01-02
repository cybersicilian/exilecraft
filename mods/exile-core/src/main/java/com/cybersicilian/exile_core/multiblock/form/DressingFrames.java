package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.dressing.OreDressing;
import com.cybersicilian.exile_core.dressing.SifterMesh;
import com.cybersicilian.exile_core.work.HeldPieceBlockEntity;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Only the physical constraints vary. HandProcess owns the bed, dispatch, drives and recovery. */
final class DressingFrames {
    static final ResourceLocation MILL = ResourceLocation.parse("exile_core:arrastra");
    static final ResourceLocation BOX = ResourceLocation.parse("exile_core:rocker_box");
    private static final ResourceLocation SIFTER = ResourceLocation.parse("exile_core:gravel_riddle");
    private DressingFrames() {}

    static boolean available(ServerLevel level, ResourceLocation id, BlockPos at) {
        if (!id.equals(MILL) && !id.equals(BOX)) return true;
        if (!Worktop.items(level, at).isEmpty()) return false;
        return !id.equals(BOX) || level.getBlockEntity(at) instanceof HeldPieceBlockEntity box && box.piece().isEmpty();
    }

    static boolean ore(FormedMachine m) { return MILL.equals(m.definition()) || BOX.equals(m.definition()); }

    static boolean wet(FormedMachine m) {
        if (!BOX.equals(m.definition())) return true;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var at = m.controllerPos().relative(side);
            if (!m.level().isLoaded(at)) continue;
            var water = m.level().getFluidState(at);
            if (water.is(FluidTags.WATER) && !water.isSource()) return true;
        }
        return false;
    }

    /** Recheck the live recipe on every attempt, including after changing packs with a loaded bed. */
    static HandProcess select(FormedMachine m, ItemStack feed, int recovery) {
        if (feed.isEmpty() || !(m.level() instanceof ServerLevel level)) return null;
        var product = MILL.equals(m.definition()) ? OreDressing.handBroken(level, feed) : OreDressing.handWashed(level, feed);
        if (product.isEmpty()) return null;
        var residue = MILL.equals(m.definition()) ? List.of(new HandProcess.Catch(Items.GRAVEL, 1))
                : List.<HandProcess.Catch>of();
        return new HandProcess(feed.getItem(), 1, new HandProcess.Product(product.getItem(), product.getCount(), residue), recovery);
    }

    static int slots(FormedMachine m) { return MILL.equals(m.definition()) ? 2 : 1; }

    /** The chute takes the concentrate. The other fraction remains available at the bed outlet. */
    static List<ItemStack> table(FormedMachine m, ItemStack primary, boolean chute) {
        if (MILL.equals(m.definition())) {
            var gravel = new ItemStack(Items.GRAVEL);
            return chute ? List.of(gravel) : List.of(primary, gravel);
        }
        return chute ? List.of() : List.of(primary);
    }

    static int ticks(FormedMachine m, int base) {
        if (!SIFTER.equals(m.definition()) || !(m instanceof FormedMasterBlockEntity master)) return base;
        var mesh = SifterMesh.installed(master.originalAt(BlockPos.ZERO));
        return Math.max(1, Math.round(base * (float) mesh.ticks / SifterMesh.FIBRE.ticks));
    }
}
