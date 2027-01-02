package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.LivePorts;
import java.lang.ref.WeakReference;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** A fitted face extends a native side. Re-query the original sided API for
 * every call so a native filter, tank change or machine lock still applies. */
record NativeAccess(ServerLevel level,NativeFrames.Layout design,BlockPos root,BlockEntity owner,FormedPartBlockEntity part,
                    Direction face,Role role,FrameRates rates,long revision,BlockEntity controller) {
    /**
     * A service station may have a carpet or slab as its origin. It has no block entity.
     * Retain the actual stove/console identity across calls, including capability leases.
     * Environmental wall probes have no independent controller and recheck the enclosure.
     */
    private static BlockPos control(NativeFrames.Layout plan,BlockPos at) {
        return plan.service() && StationPanel.exteriorMarker(plan.drawing().block())
                ? at.relative(ServicePosts.outward(plan).getOpposite()) : at;
    }

    record Target(NativeFrames.Layout design,BlockPos root,WeakReference<BlockEntity> ref,boolean present) {
        boolean matches(NativeAccess live) {
            if (live==null || live.design()!=design || !root.equals(live.root())) return false;
            var expected=ref.get();
            return (!present || expected!=null) && expected==live.controller();
        }
    }

    Target target() {
        return new Target(design,root,new WeakReference<>(controller),controller!=null);
    }

    private boolean sameController() {
        var at=control(design,root);
        if (at.equals(root)) return controller==owner;
        return controller!=null && !controller.isRemoved() && controller.getLevel()==level
                && at.equals(controller.getBlockPos()) && level.hasChunkAt(at)
                && level.getBlockEntity(at)==controller;
    }

    static NativeAccess link(FormedPartBlockEntity part,Direction face) {
        if (face==null || part.nativeDesign().isEmpty() || !part.fitted() || !(part.getLevel() instanceof ServerLevel level)
                || !level.hasChunkAt(part.masterPos())) return null;
        var design=NativeFrames.get(part.nativeDesign());
        if (design==null) return null;
        var owner=level.getBlockEntity(part.masterPos());
        if (owner==null && !design.service()) return null;
        var rack=part.rack();
        var role=rack.role(face);
        if (!role.rated() && role!=Role.PANEL && !(role==Role.SIGNAL && (design.service() || owner instanceof FrameTelemetry.SignalConsumer))) return null;
        var root=part.masterPos().immutable();
        var target=control(design,root);
        if (!level.hasChunkAt(target)) return null;
        var controller=target.equals(root) ? owner : level.getBlockEntity(target);
        var access=new NativeAccess(level,design,root,owner,part,face,role,rack.rates(face),rack.revision(face),controller);
        return access.open()?access:null;
    }

    boolean open() { return attached() && permitted(); }

    private boolean attached() {
        var at=part.getBlockPos();
        return !part.isRemoved() && part.getLevel()==level
                && (owner==null ? design.service() : !owner.isRemoved() && owner.getLevel()==level && root.equals(owner.getBlockPos()))
                && level.hasChunkAt(root) && level.hasChunkAt(at)
                && level.getBlockEntity(root)==owner && sameController() && level.getBlockEntity(at)==part
                && NativeFrames.get(part.nativeDesign())==design && MachineFrame.staged(part.getBlockState())
                && part.fitted() && part.masterPos().equals(root) && part.rack().role(face)==role
                && part.rack().revision(face)==revision && part.rack().rates(face)==rates
                && design.allows(at.subtract(root),face,role) && design.anchor(level,root) && design.fits(level,root);
    }

    private boolean permitted() {
        return (design.service() || !role.rated() || NativeRoutes.permits(design.drawing().block(),owner,face,role))
                && (!design.service() || ServicePosts.permittedFlow(level,
                    design.drawing().site().port(root,ServicePosts.outward(design)),role));
    }

    private <T> LivePorts.Access<T> access(BlockCapability<T,Direction> type, java.util.function.UnaryOperator<T> narrow) {
        return new LivePorts.Access<>() {
            // Expire this handle when it sees a broken attachment. A filter, drive
            // or dispatch hold can resume without replacing the physical fitting.
            private boolean detached;

            private boolean usable() {
                if (detached) return false;
                if (attached()) return permitted();
                detached=true;
                var at=part.getBlockPos();
                if (level.hasChunkAt(at) && level.getBlockEntity(at)==part)
                    level.invalidateCapabilities(at);
                return false;
            }

            @Override public <R> R use(R fallback, Function<T,R> read) {
                if (!usable()) return fallback;
                var root=part.masterPos();
                var side=face;
                if (design.service()) {
                    var contact=ServicePosts.link(level,root,design);
                    if (contact==null) return fallback;
                    side=contact.side();
                    root=contact.port();
                }
                var value=level.getCapability(type,root,side);
                var route=value==null ? null : narrow.apply(value);
                return !usable() || route==null || !DockInterlock.permits(NativeAccess.this) ? fallback : read.apply(route);
            }
        };
    }

    static IItemHandler items(FormedPartBlockEntity part,Direction side) {
        var link=link(part,side);
        if (link==null || link.role!=Role.INPUT && link.role!=Role.OUTPUT) return null;
        return itemPort(link,true);
    }

    static IItemHandler itemPort(NativeAccess link,boolean allowPair) {
        return new LivePorts.Items(link.access(Capabilities.ItemHandler.BLOCK,h->{
            var local=NativeRoutes.items(link.design.drawing().block(),h,link.role==Role.INPUT,link.face);
            if (local!=null && allowPair && AssemblerCells.sharing(link)) return new AssemblerCells(link,local);
            return DispatchObserver.wrap(link,local);
        }),()->link.role==Role.INPUT,()->link.role==Role.OUTPUT,link.rates);
    }

    static IFluidHandler fluids(FormedPartBlockEntity part,Direction side) {
        var link=link(part,side);
        if (link==null || link.role!=Role.FLUID && link.role!=Role.DRAIN) return null;
        if (link.design.service()) {
            if (link.role!=Role.FLUID || !StationPanel.gardening(link.design.drawing().block())) return null;
            return new LivePorts.Fluids(new LivePorts.Bound<>(part.supply,link::open),link.rates);
        }
        return new LivePorts.Fluids(link.access(Capabilities.FluidHandler.BLOCK,h->NativeRoutes.fluids(link.design.drawing().block(),h,link.role==Role.FLUID)),link.rates);
    }

    static IEnergyStorage energy(FormedPartBlockEntity part,Direction side) {
        var link=link(part,side);
        if (link==null || link.role!=Role.RECEIVER && link.role!=Role.GENERATOR) return null;
        if (link.design.service()) {
            if (link.role!=Role.RECEIVER) return null;
            return new LivePorts.Energy(new LivePorts.Bound<>(part.supply,link::open),link.rates);
        }
        return new LivePorts.Energy(link.access(Capabilities.EnergyStorage.BLOCK,h->h),link.rates);
    }

    /** Native menus still receive the real player and apply their own locks,
     * permissions, distance checks and menu type. Never synthesize a user. */
    static boolean panel(ServerPlayer player,FormedPartBlockEntity part,Direction side) {
        var link=link(part,side);
        if (link==null || link.role!=Role.PANEL || link.level!=player.serverLevel() || !player.isAlive()
                || player.isSpectator() || !player.canInteractWithBlock(part.getBlockPos(),1)
                || !link.level.mayInteract(player,part.getBlockPos())) return false;
        if (player.isShiftKeyDown() && NativeCabinet.open(player,link)) return true;
        if (link.design.service()) return ServicePosts.show(player,link);
        var pos=link.owner.getBlockPos();
        if (!link.level.mayInteract(player,pos)) return false;
        if (player.isShiftKeyDown()) return NativeRoutes.diagnose(player,pos,side,link);
        if (!player.canInteractWithBlock(pos,1)) return NativeRoutes.diagnose(player,pos,side,link);
        if (!ControllerRights.permits(player,pos,ControllerRights.Action.OPERATE)) return false;
        var hit=new BlockHitResult(pos.getCenter().relative(side,.5),side,pos,false);
        return link.owner.getBlockState().useWithoutItem(link.level,player,hit).consumesAction();
    }
}
