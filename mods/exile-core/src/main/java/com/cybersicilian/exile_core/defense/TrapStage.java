package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.cybersicilian.exile_core.world.structure.PieceStage;
import com.cybersicilian.exile_core.world.structure.PieceView;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * Structure traps (#1197): every dispenser a structure template places, from any mod (YUNG's temples, Terramity's
 * ruins, our own), becomes a dart trap facing the same way, after the pack's rewrites ({@code PieceStages.TRAPS}). The
 * dispenser's items or loot table go with it as the trap's hidden store, and the redstone the template wired to the
 * dispenser (a plate, a tripwire) sets the trap off. The dispenser is cut (Create does its job), so this is the only
 * way a template's trap still works. A dispenser facing up or down stays as it is: the trap faces level, out of a wall.
 * Pieces built in code (no template) are not touched.
 */
final class TrapStage implements PieceStage {
    static final TrapStage STAGE = new TrapStage();
    private static final AtomicBoolean FAILED = new AtomicBoolean();

    private TrapStage() {}

    private static boolean swaps(BlockState s) {
        return s.is(Blocks.DISPENSER) && s.getValue(DispenserBlock.FACING).getAxis().isHorizontal();
    }

    @Override
    public boolean wants(List<StructureBlockInfo> infos) {
        for (StructureBlockInfo info : infos) {
            if (info.state().is(Blocks.DISPENSER)) return true;
        }
        return false;
    }

    @Override
    public void apply(PieceView p) {
        try {
            BlockState trap = DefenseRegistry.DART_TRAP.get().defaultBlockState();
            for (int i = 0; i < p.size(); i++) {
                BlockState s = p.world(i);
                if (!swaps(s)) continue;
                Direction face = s.getValue(DispenserBlock.FACING);
                p.set(i, trap.setValue(FacingEntityBlock.FACING, face), true);   // keeps the dispenser's Items and LootTable
            }
        } catch (RuntimeException ex) {
            p.discard();
            if (FAILED.compareAndSet(false, true)) ExileCore.LOGGER.error("Structure traps failed; dispensers place as built", ex);
        }
    }
}
