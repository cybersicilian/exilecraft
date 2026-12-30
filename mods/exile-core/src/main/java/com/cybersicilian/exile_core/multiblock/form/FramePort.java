package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Resolve the native working cell once. The inner LivePorts binding continues to enforce
 * native admission and ownership. The outer binding can only narrow it. */
record FramePort(FormedConnection link, BlockState state, InterfacePlan plan,
                 FormedPartBlockEntity part, BlockPos target, FrameRates rates, Role role, Direction face, long revision) {
    static FramePort resolve(Level level, BlockPos pos, Direction side, Role first, Role second) {
        var link=FormedConnection.at(level,pos);
        if (link==null || side==null || !(level.getBlockEntity(pos) instanceof FormedPartBlockEntity be)) return null;
        var state=be.getBlockState();
        if (!(state.getBlock() instanceof FrameSocket) || !be.fitted()) return null;
        var role=be.rack().role(side);
        if (role!=first && role!=second || !FrameSocket.allows(link.master(),pos,role,side)
                || !(be.original().getBlock() instanceof MachineFrame)) return null;
        var m=link.master();
        var plan=FramePlans.get(m.definition(),m.spec());
        var cells=m.layout().cellsOf(plan.ports().get(role.getSerializedName()));
        if (cells.isEmpty()) return null;
        var target=m.worldPos(cells.getFirst());
        if (FormedParts.loadedMaster(level,target).orElse(null)!=m) return null;
        return new FramePort(link,state,plan,be,target,be.rack().rates(side),role,side,be.rack().revision(side));
    }

    boolean open() {
        return link.open() && !part.isRemoved() && part.fitted() && part.rack().revision(face)==revision && part.rack().rates(face)==rates && part.getBlockState()==state
                && link.level().getBlockEntity(link.pos())==part
                && FramePlans.get(link.master().definition(),link.master().spec())==plan;
    }
}
