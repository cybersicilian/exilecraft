package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.compat.hbm.HbmConsoleReading;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/** Read-only diagnostic attachment immediately outside a running RBMK console.
 * The caller owns permission checks, occupation/replaceability and the rest of the frame footprint.
 */
public final class RbmkStation {
    private RbmkStation() {}

    /** Signal 15 requests attention. A missing reading carries no signal. Zero is no safety guarantee. */
    public record Report(String text, int signal) {}

    public static Report report(ServerLevel level, BlockPos root, Direction outward) {
        if (!attached(level, root, outward)) return null;
        return HbmConsoleReading.report(level, root, outward);
    }

    /** Compatibility with existing callers; null remains an unavailable reading. */
    public static String read(ServerLevel level, BlockPos root, Direction outward) {
        Report report = report(level, root, outward);
        return report==null ? null : report.text();
    }

    /** Tests the root's relationship to the native console, not permission or frame clearance. */
    public static boolean valid(ServerLevel level, BlockPos root, Direction outward) {
        return attached(level, root, outward);
    }

    private static boolean available(ServerLevel level, BlockPos root, Direction outward) {
        return level != null && root != null && outward != null && outward.getAxis().isHorizontal()
                && ModList.get().isLoaded("hbm") && level.isLoaded(root)
                && level.isLoaded(root.relative(outward.getOpposite()));
    }

    static boolean attached(ServerLevel level,BlockPos root,Direction outward) {
        if (!available(level,root,outward)) return false;
        BlockPos console=root.relative(outward.getOpposite());
        if (!level.shouldTickBlocksAt(console) || !level.getBlockState(root.above()).isAir()
                || !level.getBlockState(root).is(net.minecraft.world.level.block.Blocks.WAXED_CUT_COPPER_SLAB)
                || level.getBlockState(root).getValue(net.minecraft.world.level.block.SlabBlock.TYPE)
                         !=net.minecraft.world.level.block.state.properties.SlabType.BOTTOM
                || level.getBlockState(root).getValue(net.minecraft.world.level.block.SlabBlock.WATERLOGGED)) return false;
        return level.getBlockEntity(console) instanceof FormedMasterBlockEntity owner
                && !owner.isRemoved() && owner.knownLayout().isPresent()
                && owner.controllerPos().equals(console)
                && owner.definition().getNamespace().equals("hbm")
                && owner.definition().getPath().startsWith("rbmk_")
                && HbmConsoleReading.connected(level,root,outward);
    }

}
