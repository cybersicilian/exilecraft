package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.compat.KineticSpeed;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** A player may arm an extra condition on one paid external fitting. The
 * controller and every native route still belong to the originating mod.
 * No proxy inventory, drain, launch request or write to the process. */
final class DockInterlock {
    static final int COOLING=6, FUEL=7, SORT=11, MONITOR=12;
    private DockInterlock() {}

    static int bank(String family) {
        return switch (family) {
            case "celestech:supernova_chamber","oritech:cooler_block","celestech:cryogenizer",
                 "celestech:gas_centrifuge","celestech:pem_electrolyzer","celestech:plasma_arc_furnace" -> COOLING;
            case "celestech:rocket_shipyard","celestech:launch_platform" -> FUEL;
            case "celestech:forge_core","celestech:magnetic_rolling_mill",
                 "celestech:stellar_fabricator","oritech:deep_drill_block" -> SORT;
            case "celestech:dwarf_reactor" -> MONITOR;
            default -> 0;
        };
    }
    static boolean accepts(String family,FrameTool tool) {
        return switch (bank(family)) {
            case SORT -> tool.series.equals("recovery_assembly");
            case COOLING,MONITOR -> tool.series.equals("heat_exchanger");
            case FUEL -> tool.series.equals("pressure_vessel");
            default -> false;
        };
    }
    static boolean canArm(int bank,Role role) {
        return bank==FUEL && role==Role.INPUT || bank==COOLING && role==Role.RECEIVER
                || bank==SORT && role==Role.OUTPUT;
    }

    // This binding must remain inspectable even when the guarded transfer is closed.
    static boolean toggle(ServerPlayer player,NativeAccess link) {
        if (link==null || !player.isShiftKeyDown() || !player.mayBuild() || !link.open()
                || !player.serverLevel().equals(link.level()) || !link.level().mayInteract(player,link.root())) return false;
        int bank=bank(link.design().drawing().block());
        if (!canArm(bank,link.role())) return false;
        var rack=link.part().rack();
        boolean active=rack.toggleGuard(link.face());
        var reading=active?read(link.level(),link.root(),bank):null;
        player.displayClientMessage(Component.literal(!active?"○ Standard transfer"
                :(reading.ready()?"✓ ":"× ")+reading.label()),true);
        return true;
    }
    static boolean permits(NativeAccess link) {
        if (!link.part().rack().guarded(link.face())) return true;
        int bank=bank(link.design().drawing().block());
        return canArm(bank,link.role()) && read(link.level(),link.root(),bank).ready();
    }

    static String report(ServerLevel level,BlockPos root,String family) {
        int bank=bank(family);
        if (bank==0) return null;
        var result=read(level,root,bank);
        String note=switch(bank) {
            case COOLING -> ". Sneak-use an empty hand on a receiver to require circulation.";
            case FUEL -> ". Sneak-use an empty hand on an input to require fuel reserves.";
            case SORT -> ". Sneak-use an empty hand on an output to require a running belt and dispatch signal.";
            default -> ". External water loop only. Check reactor cooling at its own console.";
        };
        return (result.ready()?"✓ ":"× ")+result.label()+note;
    }

    private record Reading(boolean ready,String label) {}
    private static Reading fault(String why) { return new Reading(false,why); }

    private static Reading read(ServerLevel level,BlockPos owner,int bank) {
        var selected=RackGrid.firstService(level,owner,bank==MONITOR?COOLING:bank);
        if (selected==null) return fault(switch(bank) {
            case SORT -> "Connect an enabled Recovery Assembly";
            case FUEL -> "Connect an enabled Pressure Vessel";
            default -> "Connect an enabled Heat Exchanger";
        });
        var normal=RackGrid.side(selected.face());
        if (!normal.getAxis().isHorizontal()) return fault("Mount on a horizontal face");
        var at=RackGrid.pos(selected.face().at()).relative(normal,2);
        var right=normal.getClockWise();
        if (bank==SORT) {
            var control=at.relative(right);
            if (!live(level,at) || !live(level,control)) return fault("Dispatch station unloaded");
            if (!id(level,at).equals("create:belt")) return fault("Place a working Create Belt two blocks out");
            if (!Conveyor.ready(level,at)) return fault("A moving transport belt is required");
            var logic=level.getBlockState(control);
            if (!logic.is(net.minecraft.world.level.block.Blocks.COMPARATOR)
                    || logic.getValue(BlockStateProperties.HORIZONTAL_FACING)!=right)
                return fault("Point a comparator into the belt from its right side");
            if (!logic.getValue(BlockStateProperties.POWERED)) return fault("Waiting for dispatch signal");
            return new Reading(true,"Belt running · dispatch signal on");
        }
        var left=at.relative(right.getOpposite());
        var out=at.relative(right);
        if (!live(level,at) || !live(level,left) || !live(level,out)) return fault("Service equipment unloaded");
        var feed=tank(level,left,right);
        var back=tank(level,out,right.getOpposite());
        if (feed==null || back==null) return fault("Flank the service position two blocks out with two Create Fluid Tanks");
        if (bank==FUEL) return fuel(level,at,feed,back);
        return cooling(level,at,right,feed,back);
    }

    private static boolean live(ServerLevel level,BlockPos pos) {
        return level.hasChunkAt(pos) && level.shouldTickBlocksAt(pos) && !level.isOutsideBuildHeight(pos);
    }
    private static String id(ServerLevel level,BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
    }
    private static boolean currentEntity(ServerLevel level,BlockPos pos) {
        if (!live(level,pos)) return false;
        var state=level.getBlockState(pos);
        var entity=level.getBlockEntity(pos);
        return entity!=null && !entity.isRemoved() && entity.getLevel()==level
                && pos.equals(entity.getBlockPos()) && entity.getBlockState()==state;
    }
    private static IFluidHandler tank(ServerLevel level,BlockPos pos,Direction face) {
        if (!currentEntity(level,pos) || !ServiceTanks.accepts(level.getBlockState(pos))) return null;
        var store=level.getCapability(Capabilities.FluidHandler.BLOCK,pos,face);
        return store!=null && store.getTanks()==1 ? store : null;
    }

    private static Reading fuel(ServerLevel level,BlockPos pos,IFluidHandler left,IFluidHandler right) {
        // A solid separator prevents the two native tanks joining into one.
        if (!id(level,pos).equals("create:brass_casing")) return fault("Separate the propellant tanks with a Brass Casing");
        int hydrogen=stock(left,"celestech:liquid_hydrogen"),oxygen=stock(right,"celestech:liquid_oxygen");
        return new Reading(hydrogen>0 && oxygen>0, "Liquid hydrogen "+hydrogen+" mB · liquid oxygen "+oxygen+" mB");
    }
    private static int stock(IFluidHandler tank,String expected) {
        var stack=tank.getFluidInTank(0);
        return !stack.isEmpty() && BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString().equals(expected)
                ?stack.getAmount():0;
    }

    private static Reading cooling(ServerLevel level,BlockPos at,Direction toward,IFluidHandler left,IFluidHandler right) {
        // All water and shaft work stay in Create. Its two flow records are
        // evidence of circulation, never a fabricated instantaneous flow rate.
        if (!id(level,at).equals("create:mechanical_pump")
                || level.getBlockState(at).getOptionalValue(BlockStateProperties.FACING).orElse(null)!=toward)
            return fault("Aim the Mechanical Pump from supply to return");
        if (KineticSpeed.at(level,at)<=0) return fault("Drive the cooling pump");
        var source=left.getFluidInTank(0);
        if (source.isEmpty() || source.getFluid()!=Fluids.WATER) return fault("Fill the supply with water");
        if (right.fill(source.copyWithAmount(1),IFluidHandler.FluidAction.SIMULATE)!=1)
            return fault("Clear the cooling return");
        if (!CreateFlow.circulating(level,at,toward)) return fault("Waiting for both water connections");
        return new Reading(true,"Water loop · supply "+source.getAmount()+" mB · return "
                +right.getFluidInTank(0).getAmount()+" mB");
    }
    // Resolve optional Create classes only for an actual powered Create pump.
    private static final class CreateFlow {
        static boolean circulating(ServerLevel level,BlockPos at,Direction out) {
            if (!currentEntity(level,at)) return false;
            var transport=com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour.get(
                    level,at,com.simibubi.create.content.fluids.FluidTransportBehaviour.TYPE);
            if (transport==null) return false;
            var a=transport.getFlow(out.getOpposite());
            var b=transport.getFlow(out);
            return a!=null && b!=null && a.complete && b.complete && a.inbound && !b.inbound
                    && a.fluid!=null && b.fluid!=null && !a.fluid.isEmpty() && !b.fluid.isEmpty()
                    && a.fluid.getFluid()==Fluids.WATER && FluidStack.isSameFluidSameComponents(a.fluid,b.fluid);
        }
    }

    // No inventory, controller lookup or chunk request. The belt and the dispatch circuit
    // are two real conditions, never a claim of free space at another machine.
    private static final class Conveyor {
        static boolean ready(ServerLevel level,BlockPos pos) {
            if (!(level.getBlockEntity(pos) instanceof com.simibubi.create.content.kinetics.belt.BeltBlockEntity b)
                    || b.isRemoved() || b.getLevel()!=level || !pos.equals(b.getBlockPos())
                    || b.getBlockState()!=level.getBlockState(pos) || b.beltLength<2 || b.index<0 || b.index>=b.beltLength
                    || !com.simibubi.create.content.kinetics.belt.BeltBlock.canTransportObjects(b.getBlockState())) return false;
            float rpm=b.getSpeed();
            return b.hasNetwork() && !b.networkDirty && Float.isFinite(rpm) && rpm!=0 && !b.isOverStressed();
        }
    }
}
