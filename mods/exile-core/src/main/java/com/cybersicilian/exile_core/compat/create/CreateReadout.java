package com.cybersicilian.exile_core.compat.create;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.compat.DriveReadings;
import com.simibubi.create.content.contraptions.actors.psi.PortableStorageInterfaceBlockEntity;
import com.simibubi.create.content.contraptions.bearing.ClockworkBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.gantry.GantryCarriageBlockEntity;
import com.simibubi.create.content.contraptions.mounted.CartAssemblerBlockEntity;
import com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity;
import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.content.fluids.hosePulley.HosePulleyBlockEntity;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlock;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.kinetics.press.PressingBehaviour;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.logistics.depot.EjectorBlockEntity;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.redstoneRequester.RedstoneRequesterBlockEntity;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import com.simibubi.create.content.schematics.table.SchematicTableBlockEntity;
import com.simibubi.create.content.trains.station.StationBlockEntity;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Public, local telemetry from the block under the wrench. Never dereference a remote
 * controller, request a network, compute stress, simulate a transfer or open a recipe. */
public final class CreateReadout {
    private CreateReadout() {}

    public static String instrument(ServerLevel level, BlockPos pos, BlockEntity owner) {
        if (owner==null || owner.isRemoved() || owner.getLevel()!=level || !pos.equals(owner.getBlockPos())
                || !level.hasChunkAt(pos) || level.getBlockEntity(pos)!=owner
                || level.getBlockState(pos)!=owner.getBlockState()) return null;
        if (owner instanceof KineticBlockEntity k) {
            float speed=k.getSpeed();
            if (!Float.isFinite(speed)) return "Speed unavailable";
            boolean sufficient=k.isSpeedRequirementFulfilled();
            String shaft=shaft(speed,k.isOverStressed(),sufficient);
            String part=operation(k,sufficient ? speed : 0);
            String local=part==null ? shaft : shaft+" • "+part;
            // These are the last network totals published to this one member. A stopped
            // drive can still have a demand. Neither number is this machine's consumption.
            if (k.hasNetwork() && !k.networkDirty && k instanceof DriveReadings gauge)
                return local+budget(gauge.exile$stress(),gauge.exile$capacity());
            return local;
        }
        if (owner instanceof SteamEngineBlockEntity steam) {
            // Native getTank()/getShaft() look up other cells and can populate caches.
            // Show the required direction, without claiming that those parts are present.
            var outward=SteamEngineBlock.getFacing(steam.getBlockState());
            return "Tank side "+outward.getOpposite().getName()+" • Shaft 2 blocks "+outward.getName();
        }
        if (owner instanceof StationBlockEntity station)
            return station.isAssembling() ? "Train assembly mode" : "Station mode";
        if (owner instanceof CartAssemblerBlockEntity cart)
            return cart.getLastAssemblyException()!=null ? "Assembly failed" : "Cart assembly rail";
        if (owner instanceof SchematicTableBlockEntity table)
            return table.isUploading ? "Writing schematic" : "Schematic table idle";
        if (owner instanceof DepotBlockEntity depot)
            return depot.getHeldItem().isEmpty() ? "Depot clear" : "Depot occupied";
        if (owner instanceof ItemDrainBlockEntity drain)
            return drain.getHeldItemStack().isEmpty() ? "Drain clear" : "Drain occupied";
        if (owner instanceof FactoryPanelBlockEntity board)
            return board.restocker ? "Restocking mode" : "Factory orders";
        if (owner instanceof RedstoneRequesterBlockEntity order)
            return order.allowPartialRequests ? "Partial deliveries allowed" : "Complete orders only";
        if (owner instanceof SpoutBlockEntity spout)
            return spout.processingTicks>0 ? "Filling • "+spout.processingTicks+" ticks remaining" : "Spout idle";
        if (owner instanceof FluidTankBlockEntity tank)
            return tank.isController() ? shape("Tank",tank.getWidth(),tank.getHeight()) : member(pos,tank.getController());
        if (owner instanceof ItemVaultBlockEntity vault)
            return vault.isController() ? shape("Vault",vault.getWidth(),vault.getHeight()) : member(pos,vault.getController());
        if (owner instanceof CrushingWheelControllerBlockEntity pair) {
            if (!pair.getBlockState().getOptionalValue(CrushingWheelControllerBlock.VALID).orElse(false))
                return "Invalid wheel pair";
            return pair.crushingspeed==0 ? "Wheel pair stopped" : "Wheel pair turning";
        }
        if (owner instanceof PortableStorageInterfaceBlockEntity port)
            return port.isPowered() ? "Disabled by signal" : port.isTransferring() ? "Transfer window open" : "Waiting for docking";
        if (owner instanceof PackagerBlockEntity pack)
            return pack.animationTicks>0 ? (pack.animationInward ? "Unpacking" : "Dispatching")+" • "+pack.animationTicks+" ticks remaining" : "Tray idle";
        if (owner instanceof BlazeBurnerBlockEntity burner)
            return burner.isCreative() ? "Creative heat" : "Fuel • "+burner.getRemainingBurnTime()+" ticks remaining";
        if (owner instanceof SchematicannonBlockEntity printer)
            return (printer.positionNotLoaded ? "Target unloaded" : "Printer "+String.valueOf(printer.state).toLowerCase(Locale.ROOT))
                    +" • Blocks placed "+printer.blocksPlaced
                    +(printer.hasCreativeCrate ? " • Creative supply" : " • "+printer.remainingFuel+" shots left");
        return null;
    }

    static String budget(float stress,float capacity) {
        if (!Float.isFinite(stress) || !Float.isFinite(capacity) || stress<0 || capacity<0) return "";
        return " • Line demand "+EnergyUnits.stress(stress)+" • Capacity "+EnergyUnits.stress(capacity);
    }

    static String shaft(float speed, boolean overloaded, boolean sufficient) {
        if (overloaded) return "Overstressed • Drive stopped";
        if (speed==0) return "0 RPM • Drive stopped";
        String rate=decimal(speed)+" RPM";
        return sufficient ? rate : "Below minimum speed • "+rate;
    }

    private static String operation(KineticBlockEntity k,float speed) {
        if (k instanceof MechanicalBearingBlockEntity b)
            return bearing(b.isRunning(),b.getLastAssemblyException()!=null);
        if (k instanceof ClockworkBearingBlockEntity b)
            return bearing(b.isRunning(),b.getLastAssemblyException()!=null);
        if (k instanceof WaterWheelBlockEntity wheel)
            return wheel.flowScore==0 ? "No net flow" : "Flow score "+wheel.flowScore;
        if (k instanceof BeltBlockEntity b) {
            if (b.index<0 || b.index>=b.beltLength) return "Belt incomplete";
            String segment="Segment "+(b.index+1)+" / "+b.beltLength;
            if (!BeltBlock.canTransportObjects(b.getBlockState())) return segment+" • Drive only";
            return segment+(speed==0 ? "" : " • Travel "+b.getMovementFacing().getName());
        }
        if (k instanceof LinearActuatorBlockEntity a) {
            if (a.getLastAssemblyException()!=null) return "Assembly failed";
            return (a.running ? "Attached" : "At rest")+" • Offset "+decimal(a.offset)+" blocks";
        }
        if (k instanceof HosePulleyBlockEntity hose)
            return "Hose drop "+decimal(hose.getInterpolatedOffset(1))+" blocks";
        if (k instanceof GantryCarriageBlockEntity g && g.getLastAssemblyException()!=null) return "Assembly failed";
        if (k instanceof MechanicalCrafterBlockEntity c) return "Output "+c.getTargetDirection().getName();
        if (k instanceof EncasedFanBlockEntity fan && speed!=0 && fan.getAirFlowDirection()!=null)
            return "Airflow "+fan.getAirFlowDirection().getName();
        if (k instanceof MechanicalMixerBlockEntity mixer)
            return !mixer.running ? "Mixer idle" : (speed==0 ? "Mixer paused" : "Mixing")
                    +" • Head cycle "+mixer.runningTicks;
        if (k instanceof MechanicalPressBlockEntity press) {
            var work=press.getPressingBehaviour();
            if (work==null || !work.running) return "Ram idle";
            return (speed==0 ? "Ram paused" : "Press stroke")+" • Cycle "+work.runningTicks+" / "+PressingBehaviour.CYCLE;
        }
        if (k instanceof EjectorBlockEntity ejector)
            return "Ejector "+String.valueOf(ejector.getState()).toLowerCase(Locale.ROOT);
        if (k instanceof MillstoneBlockEntity mill)
            return mill.timer>0 ? "Remaining work "+mill.timer : "Mill idle";
        if (k instanceof HandCrankBlockEntity hand) return hand.inUse>0 ? "Hand drive engaged" : "Handle released";
        if (k instanceof ChainConveyorBlockEntity chain) return chain.connections.size()+" chain links";
        return null;
    }

    private static String bearing(boolean assembled,boolean failed) {
        return failed ? "Assembly failed" : assembled ? "Bearing assembled" : "Bearing unassembled";
    }

    private static String member(BlockPos here,BlockPos root) {
        if (root==null) return "Controller unavailable";
        BlockPos delta=root.subtract(here);
        return "Controller offset X Y Z • "+delta.toShortString();
    }

    private static String shape(String name,int width,int length) {
        return width>0 && length>0 ? name+" "+width+" × "+width+" × "+length+" • "+(long)width*width*length+" blocks"
                : "Dimensions unavailable";
    }

    private static String decimal(float n) {
        return n==(int)n ? Integer.toString((int)n) : String.format(Locale.ROOT,"%.2f",n);
    }
}
