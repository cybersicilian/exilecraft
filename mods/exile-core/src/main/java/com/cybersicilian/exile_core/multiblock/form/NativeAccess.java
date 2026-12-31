package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.LivePorts;
import java.util.function.Function;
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
record NativeAccess(ServerLevel level,NativeFrames.Layout design,BlockEntity owner,FormedPartBlockEntity part,
                    Direction face,Role role,FrameRates rates,long revision) {
    static NativeAccess link(FormedPartBlockEntity part,Direction face) {
        if (face==null || part.nativeDesign().isEmpty() || !part.fitted() || !(part.getLevel() instanceof ServerLevel level)
                || !level.hasChunkAt(part.masterPos())) return null;
        var design=NativeFrames.get(part.nativeDesign());
        if (design==null) return null;
        var owner=level.getBlockEntity(part.masterPos());
        if (owner==null) return null;
        var rack=part.rack();
        var role=rack.role(face);
        if (!role.rated() && role!=Role.PANEL) return null;
        var access=new NativeAccess(level,design,owner,part,face,role,rack.rates(face),rack.revision(face));
        return access.open()?access:null;
    }

    boolean open() {
        var at=part.getBlockPos();
        var root=owner.getBlockPos();
        return !part.isRemoved() && !owner.isRemoved() && part.getLevel()==level && owner.getLevel()==level
                && level.hasChunkAt(root) && level.hasChunkAt(at)
                && level.getBlockEntity(root)==owner && level.getBlockEntity(at)==part
                && NativeFrames.get(part.nativeDesign())==design && MachineFrame.staged(part.getBlockState())
                && part.fitted() && part.masterPos().equals(root) && part.rack().role(face)==role
                && part.rack().revision(face)==revision && part.rack().rates(face)==rates
                && design.allows(at.subtract(root),face,role) && design.owner(owner) && design.fits(level,root);
    }

    private <T> LivePorts.Access<T> access(BlockCapability<T,Direction> type) {
        return new LivePorts.Access<>() {
            @Override public <R> R use(R fallback, Function<T,R> read) {
                if (!open()) return fallback;
                var value=level.getCapability(type,owner.getBlockPos(),face);
                return value==null?fallback:read.apply(value);
            }
        };
    }

    static IItemHandler items(FormedPartBlockEntity part,Direction side) {
        var link=link(part,side);
        if (link==null || link.role!=Role.INPUT && link.role!=Role.OUTPUT) return null;
        return new LivePorts.Items(link.access(Capabilities.ItemHandler.BLOCK),()->link.role==Role.INPUT,
                ()->link.role==Role.OUTPUT,link.rates);
    }

    static IFluidHandler fluids(FormedPartBlockEntity part,Direction side) {
        var link=link(part,side);
        if (link==null || link.role!=Role.FLUID && link.role!=Role.DRAIN) return null;
        return new LivePorts.Fluids(link.access(Capabilities.FluidHandler.BLOCK),link.rates);
    }

    static IEnergyStorage energy(FormedPartBlockEntity part,Direction side) {
        var link=link(part,side);
        if (link==null || link.role!=Role.RECEIVER && link.role!=Role.GENERATOR) return null;
        return new LivePorts.Energy(link.access(Capabilities.EnergyStorage.BLOCK),link.rates);
    }

    /** Native menus still receive the real player and apply their own locks,
     * permissions, distance checks and menu type. Never synthesize a user. */
    static boolean panel(ServerPlayer player,FormedPartBlockEntity part,Direction side) {
        var link=link(part,side);
        if (link==null || link.role!=Role.PANEL || link.level!=player.serverLevel()) return false;
        var pos=link.owner.getBlockPos();
        if (!link.level.mayInteract(player,pos) || !player.canInteractWithBlock(pos,1)) return false;
        var hit=new BlockHitResult(pos.getCenter().relative(side,.5),side,pos,false);
        return link.owner.getBlockState().useWithoutItem(link.level,player,hit).consumesAction();
    }
}
