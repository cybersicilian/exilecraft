package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.TreeFalls;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.*;

@Pseudo
@Mixin(targets = "com.dtteam.dynamictrees.api.network.BranchDestructionData", remap = false)
abstract class TreeCutMixin implements TreeFalls.Trunk {
    @Shadow @Final public BlockPos cutPos;
    @Shadow @Final @Mutable public Direction toolDir;

    public BlockPos exile$cut() { return cutPos; }
    public Direction exile$tool() { return toolDir; }
    public void exile$tool(Direction value) { toolDir = value; }
}
