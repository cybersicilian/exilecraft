package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Resolve the native working cell once. The inner LivePorts binding continues to enforce
 * native admission and ownership. The outer binding can only narrow it. */
record FramePort(FormedConnection link, BlockState state, InterfacePlan plan,
                 FormedPartBlockEntity part, BlockPos target, FrameRates rates, Role role, Direction face, long revision,
                 @Nullable BlockEntity kept) {
    static FramePort resolve(Level level, BlockPos pos, Direction side, Role first, Role second) {
        var link=FormedConnection.at(level,pos);
        if (link==null || side==null || !(level.getBlockEntity(pos) instanceof FormedPartBlockEntity be)) return null;
        var state=be.getBlockState();
        if (!(state.getBlock() instanceof FrameSocket) || !be.fitted()) return null;
        var role=be.rack().role(side);
        if (role!=first && role!=second || !FrameSocket.allows(link.master(),pos,role,side)
                || !(be.original().getBlock() instanceof MachineFrame)) return null;
        var m=link.master();
        var plan=FramePlans.fitted(m);
        String key=switch (role) {
            case SHAFT -> "crank";
            case DYNAMO -> "receiver";
            default -> role.getSerializedName();
        };
        var cells=m.layout().cellsOf(plan.ports().get(key));
        if (cells.isEmpty()) return null;
        var cell=cells.getFirst();
        var target=m.worldPos(cell);
        BlockEntity retained=null;
        if (m.layout().kept().contains(cell)) {
            if (cells.size()!=1 || !level.isLoaded(target)) return null;
            var definition=MultiblockService.INSTANCE.definition(m.definition()).orElse(null);
            if (definition==null || !BlockMatcher.anyMatches(definition.pattern().keys().get(cell.key()),
                    MultiblockService.info(level.getBlockState(target)))) return null;
            retained=level.getBlockEntity(target);
            if (retained==null || retained.isRemoved() || retained instanceof FormedPartBlockEntity
                    || retained instanceof FormedMasterBlockEntity) return null;
        } else if (FormedParts.loadedMaster(level,target).orElse(null)!=m) return null;
        return new FramePort(link,state,plan,be,target,be.rack().rates(side),role,side,be.rack().revision(side),retained);
    }

    /** Re-resolve kept capabilities on every call. A Create tank can join
     * or split without replacing its BE. Stop on a changed owner or unload. */
    private <T> T capability(BlockCapability<T,Direction> kind) {
        if (kept==null || kept.isRemoved() || !link.level().isLoaded(target)
                || link.level().getBlockEntity(target)!=kept) return null;
        return KeptStores.access(link.master(),kind,target);
    }

    private <T> LivePorts.Access<T> keptAccess(BlockCapability<T,Direction> kind) {
        return new LivePorts.Access<>() {
            @Override public <R> R use(R fallback, Function<T,R> access) {
                var storage=capability(kind);
                return storage==null?fallback:access.apply(storage);
            }
        };
    }

    @Nullable IItemHandler items() {
        var m=link.master();
        if (kept==null) return FormedItemFaces.at(link.level(),target);
        if (capability(Capabilities.ItemHandler.BLOCK)==null) return null;
        var stations=HusbandryStations.bindings(m);
        var store=new LivePorts.Items(new LivePorts.Access<>() {
            @Override public <R> R use(R fallback,Function<IItemHandler,R> action) {
                if (!stations.equals(HusbandryStations.bindings(m))) return fallback;
                var storage=HusbandryStations.combined(m,capability(Capabilities.ItemHandler.BLOCK));
                return storage==null?fallback:action.apply(storage);
            }
        },
                () -> MachineSettings.feeds(m), () -> MachineSettings.ejects(m), m.governor());
        return new LivePorts.Items(new LivePorts.Bound<>(store,this::open),()->true,()->true,new LivePorts.Limits() {
            @Override public boolean permits(ItemStack stack) { return link.behaviour().acceptsFeed(m,stack); }
        });
    }

    @Nullable IFluidHandler fluids() {
        var m=link.master();
        if (kept==null) return FormedFluidFaces.at(link.level(),target);
        if (capability(Capabilities.FluidHandler.BLOCK)==null) return null;
        var store=new LivePorts.Fluids(keptAccess(Capabilities.FluidHandler.BLOCK),m.governor());
        return new LivePorts.Fluids(new LivePorts.Bound<>(store,this::open),new LivePorts.Limits() {
            @Override public boolean fills(FluidStack stack) {
                return MachineSettings.feeds(m) && link.behaviour().acceptsReagent(m,stack);
            }
            @Override public int outflow(IFluidHandler h) { return MachineSettings.ejects(m)?Integer.MAX_VALUE:0; }
        });
    }

    boolean open() {
        if (rates.delivering) return false;
        var target=switch (role) {
            case DYNAMO, OPTICAL -> com.cybersicilian.exile.rules.wiring.SignalProgram.Target.RECEIVER;
            case SHAFT -> com.cybersicilian.exile.rules.wiring.SignalProgram.Target.RUN;
            default -> com.cybersicilian.exile.rules.wiring.SignalProgram.Target.valueOf(role.name());
        };
        return link.open() && FrameSignals.permits(link.master(),target) && !part.isRemoved() && part.fitted() && part.rack().revision(face)==revision && part.rack().rates(face)==rates && part.getBlockState()==state
                && link.level().getBlockEntity(link.pos())==part
                && FramePlans.fitted(link.master())==plan;
    }
}
