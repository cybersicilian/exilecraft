package com.cybersicilian.exile_core.compat.resonance;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Liquid Resonance harvested from the world (Ian, 2026-12-05: liquid XP is a harvestable and producible good, and the
 * one infinite source allowed before Act 7; docs/progression/DESIGN-CALLS.md "Liquid Resonance is harvested", #2387).
 * The pack has no XP orbs (rule 8, {@code event/VanillaXpRemoval}), so Create: Enchantment Industry's Experience
 * Lantern has none to pull. Instead, the XP an orb would have carried (a kill, a mined ore, a smelt, breeding,
 * fishing) is poured straight into the nearest lantern within {@link #RADIUS} blocks as Liquid Resonance, 1 mB a
 * point, CEI's own rate. What the nearest cannot hold goes to the next; what none can hold is lost, as before.
 */
public final class ExperienceLanterns {
    public static final ResourceLocation LANTERN =
            ResourceLocation.fromNamespaceAndPath(LiquidResonance.MOD, "experience_lantern");
    /** How far a lantern reaches, in blocks from its centre (CEI's own pull radius is a config; this is ours). */
    public static final double RADIUS = 8.0;

    private ExperienceLanterns() {}

    /** Pours {@code xp} points at {@code at} into nearby lanterns; returns the mB taken. */
    public static int harvest(ServerLevel level, Vec3 at, int xp) {
        if (xp <= 0 || LiquidResonance.fluid() == Fluids.EMPTY) return 0;
        Block lantern = BuiltInRegistries.BLOCK.getOptional(LANTERN).orElse(null);
        if (lantern == null) return 0;
        int left = xp;
        for (BlockPos pos : nearby(level, at, lantern)) {
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
            if (tank == null) tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            if (tank == null) continue;
            left -= tank.fill(LiquidResonance.stack(left), FluidAction.EXECUTE);
            if (left <= 0) break;
        }
        return xp - Math.max(left, 0);
    }

    /** Lanterns within {@link #RADIUS} of {@code at}, nearest first; only chunks already loaded are searched. */
    static List<BlockPos> nearby(ServerLevel level, Vec3 at, Block lantern) {
        List<BlockPos> found = new ArrayList<>();
        double r2 = RADIUS * RADIUS;
        int minX = SectionPos.blockToSectionCoord(at.x - RADIUS), maxX = SectionPos.blockToSectionCoord(at.x + RADIUS);
        int minZ = SectionPos.blockToSectionCoord(at.z - RADIUS), maxZ = SectionPos.blockToSectionCoord(at.z + RADIUS);
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!be.getBlockState().is(lantern)) continue;
                    if (be.getBlockPos().getCenter().distanceToSqr(at) <= r2) found.add(be.getBlockPos());
                }
            }
        }
        found.sort(Comparator.comparingDouble(p -> p.getCenter().distanceToSqr(at)));
        return found;
    }
}
