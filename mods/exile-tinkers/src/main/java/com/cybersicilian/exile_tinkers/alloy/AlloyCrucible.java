package com.cybersicilian.exile_tinkers.alloy;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.multiblock.HeatingStructureMultiblock;

/**
 * Alloying needs the Keeper's Crucible (#930). No unlock and no flag (Ian: skills and bosses are the only hard locks
 * for content, never a mechanic): a Tinkers smeltery alloys while a block in {@code #exile_tinkers:alloy_crucibles}
 * is part of its walls or set against them (any block of its shell, or the layer around it, inside excluded); an
 * alloyer alloys while one sits beside it. Melting, casting and fuel are untouched. The smeltery's shell is
 * rescanned once a second; the alloyer's six neighbours are read each time.
 */
public final class AlloyCrucible {
    public static final TagKey<Block> CRUCIBLES = TagKey.create(Registries.BLOCK, ExileTinkers.id("alloy_crucibles"));
    static final int RECHECK_TICKS = 20;
    private static final Map<BlockEntity, Check> CHECKED = new WeakHashMap<>();

    private record Check(long tick, boolean found) {
    }

    private AlloyCrucible() {
    }

    /** True when the alloying block entity (a smeltery controller or an alloyer) has a crucible. */
    public static boolean present(BlockEntity owner) {
        Level level = owner.getLevel();
        if (level == null) {
            return false;
        }
        if (!(owner instanceof HeatingStructureBlockEntity smeltery)) {
            return beside(level, owner.getBlockPos());
        }
        HeatingStructureMultiblock.StructureData structure = smeltery.getStructure();
        if (structure == null) {
            return false;
        }
        long now = level.getGameTime();
        Check last = CHECKED.get(owner);
        if (last != null && now - last.tick() < RECHECK_TICKS && now >= last.tick()) {
            return last.found();
        }
        boolean found = inShell(level, structure.getMinPos(), structure.getMaxPos(), structure.getMinInside(),
                structure.getMaxInside());
        CHECKED.put(owner, new Check(now, found));
        return found;
    }

    /** True when one of the six blocks beside {@code pos} is a crucible. */
    public static boolean beside(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            if (level.getBlockState(pos.relative(d)).is(CRUCIBLES)) {
                return true;
            }
        }
        return false;
    }

    /**
     * True when a crucible stands in the box {@code min..max} grown by one block on every side, outside the interior
     * {@code minInside..maxInside}: in the structure's walls or floor, or against them.
     */
    public static boolean inShell(Level level, BlockPos min, BlockPos max, BlockPos minInside, BlockPos maxInside) {
        for (BlockPos pos : BlockPos.betweenClosed(min.offset(-1, -1, -1), max.offset(1, 1, 1))) {
            if (within(pos, minInside, maxInside) || !level.isLoaded(pos)) {
                continue;
            }
            if (level.getBlockState(pos).is(CRUCIBLES)) {
                return true;
            }
        }
        return false;
    }

    private static boolean within(BlockPos p, BlockPos min, BlockPos max) {
        return p.getX() >= min.getX() && p.getX() <= max.getX() && p.getY() >= min.getY() && p.getY() <= max.getY()
                && p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
    }
}
