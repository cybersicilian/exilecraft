package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.power.wind.WindMill;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;

/** Reconstruct the persisted controller, originals and bound cells without a gameplay formation path. */
public final class WindSaveFixture {
    private WindSaveFixture() {}
    public static void restore(GameTestHelper h, BlockPos at) {
        var level=h.getLevel();
        var root=h.absolutePos(at);
        var spec=FormTable.INSTANCE.get(WindMill.ID).orElseThrow();
        var layout=new FormLayout(MultiblockTable.INSTANCE.get(WindMill.ID).orElseThrow().pattern(),0,spec);
        var originals=new LinkedHashMap<BlockPos,BlockState>();
        for (var cell:layout.cells()) {
            var off=new BlockPos(cell.dx(),cell.dy(),cell.dz());
            var pos=root.offset(off);
            var original=level.getBlockState(pos);
            if (original.isAir()) continue;
            originals.put(off,original);
            if (off.equals(BlockPos.ZERO)) continue;
            level.setBlock(pos,FormedBlock.formedFrom(FormRegistry.PART.get().defaultBlockState(),original,level,pos),FormService.QUIET);
            ((FormedPartBlockEntity)level.getBlockEntity(pos)).set(root,original,null);
        }
        var state=FormRegistry.MASTER.get().defaultBlockState().setValue(FormedMasterBlock.TICKING,true);
        level.setBlock(root,FormedBlock.formedFrom(state,originals.get(BlockPos.ZERO),level,root),FormService.QUIET);
        var master=(FormedMasterBlockEntity)level.getBlockEntity(root);
        master.form(WindMill.ID,0,spec.model(),originals,null);
        master.reconnect(FormBehaviours.of(WindMill.ID).orElseThrow());
    }
}
