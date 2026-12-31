package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.Weave;
import com.cybersicilian.exile.rules.spellcraft.Weave.Ward;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Snapshot the face the bolt struck. Inspect only requested signs, without ticking, loading or draining. */
public final class WorkshopWards {
    private WorkshopWards() {}

    static Set<Ward> read(Weave weave, ServerLevel level, HitResult hit) {
        if (!(hit instanceof BlockHitResult block) || !level.isLoaded(block.getBlockPos())) return Set.of();
        var found = EnumSet.noneOf(Ward.class);
        for (var strand : weave.strands()) {
            for (var ward : strand.wards()) if (ward.onBlock() && ward != Ward.GROUND) found.add(ward);
        }
        found.removeIf(ward -> !matches(ward, level, block.getBlockPos(), block.getDirection()));
        return found;
    }

    public static boolean matches(Ward ward, ServerLevel level, BlockPos pos, Direction side) {
        if (!level.hasChunkAt(pos)) return false;
        return switch (ward) {
            case TURNING -> ModList.get().isLoaded("create") && Drive.turning(level.getBlockEntity(pos));
            case POWERED -> {
                var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
                yield energy != null && energy.getEnergyStored() > 0;
            }
            case RESONANT -> {
                var fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
                if (fluids == null) yield false;
                for (int i = 0; i < fluids.getTanks(); i++)
                    if (LiquidResonance.is(fluids.getFluidInTank(i))) yield true;
                yield false;
            }
            case RIPE -> {
                var state = level.getBlockState(pos);
                yield state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
            }
            default -> false;
        };
    }

    // Keep optional Create classes off the Ars-only class path.
    private static final class Drive {
        static boolean turning(BlockEntity entity) {
            return entity instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity drive
                    && Math.abs(drive.getSpeed()) > 0;
        }
    }
}
