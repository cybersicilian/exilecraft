package com.cybersicilian.exile_core.power.bank;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.power.beam.BeamOptics;
import java.lang.reflect.Method;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;

/** A power-only beam. It stops at the first solid target and spends only the light accepted there. */
final class BeamOutlet {
    private static final Method DELIVER = delivery();

    private static Method delivery() {
        if (!ModList.get().isLoaded("oritech")) return null;
        try {
            return Class.forName("rearth.oritech.api.laser.BeamSinks")
                    .getMethod("deliver", BlockEntity.class, long.class, BlockPos.class);
        } catch (ReflectiveOperationException e) {
            ExileCore.LOGGER.warn("Optical reservoir requires the Oritech beam sink API", e);
            return null;
        }
    }

    static int fire(ServerLevel level, FormedMachine bank, int offer) {
        if (DELIVER == null || offer <= 0) return 0;
        var cells = bank.layout().cellsOf("outlet");
        if (cells.isEmpty()) return 0;
        var source = bank.worldPos(cells.getFirst());
        var direction = Direction.from2DDataValue(bank.rotation()).getOpposite();
        var path = new ArrayList<BlockPos>();
        var at = source;
        for (int distance = 0; distance < 32; distance++) {
            at = at.relative(direction);
            if (!level.isLoaded(at) || !level.shouldTickBlocksAt(at)) return 0;
            var state = level.getBlockState(at);
            if (state.is(BeamOptics.MIRRORS)) {
                direction = BeamOptics.face(state);
                if (direction == null || path.contains(at)) return 0;
            } else if (!state.isAir() && state.getFluidState().isEmpty() && !state.is(BeamOptics.WINDOWS)) {
                var target = level.getBlockEntity(at);
                if (target == null || target == bank || target.isRemoved()) return 0;
                int accepted = deliver(target, source, offer);
                if (accepted > 0 && level.getGameTime() % 4 == 0) {
                    for (var point : path) level.sendParticles(ParticleTypes.END_ROD,
                            point.getX() + .5, point.getY() + .5, point.getZ() + .5, 1, 0, 0, 0, 0);
                }
                return accepted;
            }
            path.add(at);
        }
        return 0;
    }

    private static int deliver(BlockEntity target, BlockPos source, int offer) {
        try {
            return (int) Math.clamp((long) DELIVER.invoke(null, target, (long) offer, source), 0, offer);
        } catch (ReflectiveOperationException e) {
            ExileCore.LOGGER.error("Optical reservoir failed to deliver at {}", target.getBlockPos(), e);
            return 0;
        }
    }
}
