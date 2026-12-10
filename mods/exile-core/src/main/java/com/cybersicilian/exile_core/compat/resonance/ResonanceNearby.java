package com.cybersicilian.exile_core.compat.resonance;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * The Resonance stored near a place (#3033): the Liquid Resonance held by every vessel within a radius, read through
 * its fluid face. That counts Experience Lanterns, Resonance Coils and plain tanks of it, and every vessel whose own
 * unit has a Liquid Resonance face ({@link ResonanceFluidHandler}: mana pools, Source jars, Neo Vitae altars), all in
 * R (1 R = 1 mB, {@link com.cybersicilian.exile.rules.units.ResonanceUnit}). Only loaded chunks are read. Exile
 * Genomics' {@code resonance:<level>} mutation condition asks it; anything else that wants "a place steeped in
 * Resonance" can too.
 */
public final class ResonanceNearby {
    private ResonanceNearby() {}

    /** Whole R held by the vessels whose centre is within {@code radius} blocks of {@code pos}'s centre. */
    public static long held(ServerLevel level, BlockPos pos, double radius) {
        Vec3 at = pos.getCenter();
        double r2 = radius * radius;
        List<BlockPos> near = new ArrayList<>();
        int minX = SectionPos.blockToSectionCoord(at.x - radius), maxX = SectionPos.blockToSectionCoord(at.x + radius);
        int minZ = SectionPos.blockToSectionCoord(at.z - radius), maxZ = SectionPos.blockToSectionCoord(at.z + radius);
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be.getBlockPos().getCenter().distanceToSqr(at) <= r2) near.add(be.getBlockPos());
                }
            }
        }
        long total = 0;
        for (BlockPos p : near) {
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, p, null);
            if (tank == null) tank = level.getCapability(Capabilities.FluidHandler.BLOCK, p, Direction.UP);
            if (tank == null) continue;
            for (int i = 0; i < tank.getTanks(); i++) {
                FluidStack f = tank.getFluidInTank(i);
                if (LiquidResonance.is(f)) total += f.getAmount();
            }
        }
        return total;
    }
}
