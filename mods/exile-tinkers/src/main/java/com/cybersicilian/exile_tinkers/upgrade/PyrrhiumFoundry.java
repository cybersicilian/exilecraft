package com.cybersicilian.exile_tinkers.upgrade;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.Shell;
import com.cybersicilian.exile_core.heat.PyrrhiumCoil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.multiblock.HeatingStructureMultiblock;

/**
 * Tinkers foundry/smeltery/melter heat from a closed Pyrrhium coil ring (#448, #3297). A multiblock heater reads any
 * closed 8-coil ring in or touching its shell (walls, floor, or the layer directly beneath/around it) as well as any
 * full horizontal coil-ring layer built into its shell perimeter, using {@link PyrrhiumCoil#ringHeat} and
 * {@link Shell#heat}. A single-block heater (melter, alloyer) reads a closed coil ring beneath or beside it.
 *
 * <p>Result is cached for {@link #RECHECK_TICKS} per controller to avoid scanning multiblock shells every tick.
 */
public final class PyrrhiumFoundry {
    static final int RECHECK_TICKS = 20;
    private static final Map<BlockEntity, Check> CHECKED = new WeakHashMap<>();

    private record Check(long tick, Optional<HeatLevel> heat) {}

    private PyrrhiumFoundry() {}

    /** Best coil-ring heat rung reaching {@code owner}, or empty when no closed coil ring heats it. */
    public static Optional<HeatLevel> heat(BlockEntity owner) {
        if (owner == null) return Optional.empty();
        Level level = owner.getLevel();
        if (level == null) return Optional.empty();
        long now = level.getGameTime();
        Check last = CHECKED.get(owner);
        if (last != null && now - last.tick() < RECHECK_TICKS && now >= last.tick()) return last.heat();
        Optional<HeatLevel> found = scan(level, owner);
        CHECKED.put(owner, new Check(now, found));
        return found;
    }

    /** Clears the cached reading for {@code owner} (used by GameTests after breaking a coil). */
    public static void invalidate(BlockEntity owner) {
        if (owner != null) CHECKED.remove(owner);
    }

    /** Tinkers fuel temperature (°C) supplied by the coil ring, or 0 when no closed ring is present. */
    public static int temperature(BlockEntity owner) {
        return heat(owner).map(PyrrhiumFoundry::toTemperature).orElse(0);
    }

    /** Tinkers melting rate supplied by the coil ring, or 0 when no closed ring is present. */
    public static int rate(BlockEntity owner) {
        return heat(owner).map(PyrrhiumFoundry::toRate).orElse(0);
    }

    /** Maps a heat rung to Tinkers' melting temperature scale (Blazing Blood is 1500 °C). */
    public static int toTemperature(HeatLevel rung) {
        return switch (rung) {
            case FIRE -> 800;
            case HOT -> 1000;
            case BLAZING -> 1500;
            case STARFIRE -> 2000;
        };
    }

    /** Maps a heat rung to Tinkers' melting rate (lava is 10, Blazing Blood is 15). */
    public static int toRate(HeatLevel rung) {
        return switch (rung) {
            case FIRE -> 5;
            case HOT -> 10;
            case BLAZING -> 15;
            case STARFIRE -> 20;
        };
    }

    private static Optional<HeatLevel> scan(Level level, BlockEntity owner) {
        if (owner instanceof HeatingStructureBlockEntity heater) {
            HeatingStructureMultiblock.StructureData s = heater.getStructure();
            if (s == null) return Optional.empty();
            return scanStructure(level, s.getMinPos(), s.getMaxPos(), s.getMinInside(), s.getMaxInside());
        }
        return scanSingle(level, owner.getBlockPos());
    }

    /** Checks a single-block heater's underside and horizontal neighbours for a closed 8-coil ring. */
    private static Optional<HeatLevel> scanSingle(Level level, BlockPos pos) {
        Optional<HeatLevel> best = Optional.empty();
        BlockPos below = pos.below();
        best = better(best, PyrrhiumCoil.ringHeat(level, below));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            best = better(best, PyrrhiumCoil.ringHeat(level, below.relative(d)));
            best = better(best, PyrrhiumCoil.ringHeat(level, pos.relative(d)));
        }
        return best;
    }

    /**
     * Checks a multiblock heater's shell (grown by 1, outside interior) for either:
     * <ol>
     *   <li>Any coil belonging to a closed 3x3 ring of 8 coils ({@link PyrrhiumCoil#ringHeat}); or</li>
     *   <li>A full closed horizontal perimeter layer of coils around the structure's footprint ({@link Shell#heat}).</li>
     * </ol>
     */
    public static Optional<HeatLevel> scanStructure(Level level, BlockPos min, BlockPos max, BlockPos minInside, BlockPos maxInside) {
        Optional<HeatLevel> best = Optional.empty();
        for (BlockPos pos : BlockPos.betweenClosed(min.offset(-1, -1, -1), max.offset(1, 1, 1))) {
            if (within(pos, minInside, maxInside) || !level.isLoaded(pos)) continue;
            if (PyrrhiumCoil.coilRung(level.getBlockState(pos)).isEmpty()) continue;
            best = better(best, PyrrhiumCoil.ringHeat(level, pos));
            if (best.isPresent() && best.get() == HeatLevel.STARFIRE) return best;
        }
        // Also accept a complete horizontal perimeter ring of coils built into any wall/floor layer of the shell.
        for (int y = min.getY() - 1; y <= max.getY(); y++) {
            Optional<HeatLevel> layer = perimeterRing(level, min.getX(), max.getX(), min.getZ(), max.getZ(), y);
            best = better(best, layer);
            if (best.isPresent() && best.get() == HeatLevel.STARFIRE) return best;
        }
        return best;
    }

    private static Optional<HeatLevel> perimeterRing(Level level, int minX, int maxX, int minZ, int maxZ, int y) {
        List<HeatLevel> coils = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (x > minX && x < maxX && z > minZ && z < maxZ) continue;
                at.set(x, y, z);
                if (!level.isLoaded(at)) return Optional.empty();
                Optional<HeatLevel> rung = PyrrhiumCoil.coilRung(level.getBlockState(at));
                if (rung.isEmpty()) return Optional.empty();
                coils.add(rung.get());
            }
        }
        if (coils.size() < PyrrhiumCoil.RING) return Optional.empty();
        return Shell.heat(Optional.empty(), coils, PyrrhiumCoil.RING);
    }

    private static Optional<HeatLevel> better(Optional<HeatLevel> current, Optional<HeatLevel> candidate) {
        if (candidate.isEmpty()) return current;
        if (current.isEmpty() || candidate.get().reaches(current.get())) return candidate;
        return current;
    }

    private static boolean within(BlockPos p, BlockPos min, BlockPos max) {
        return p.getX() >= min.getX() && p.getX() <= max.getX()
                && p.getY() >= min.getY() && p.getY() <= max.getY()
                && p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
    }
}
