package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Restrict the native side already selected by the paid rail. No storage,
 * synthetic capabilities or second copy of the process lives in the rail. */
public final class NativeRoutes {
    private NativeRoutes() {}

    static boolean permits(String family, BlockEntity owner, Direction face, FrameSocket.Role role) {
        return switch (family) {
            case "celestech:cryogenizer" -> CryogenizerAccess.permits(owner, face, role);
            case "celestech:dwarf_reactor" -> DwarfReactorAccess.permits(owner, face, role);
            case "celestech:forge_core" -> ForgeCoreAccess.permits(owner, face, role);
            case "celestech:gas_centrifuge" -> GasCentrifugeAccess.permits(owner, face, role);
            case "celestech:launch_platform" -> LaunchPlatformAccess.permits(owner, face, role);
            case "celestech:magnetic_rolling_mill" -> MagneticRollingMillAccess.permits(owner, face, role);
            case "celestech:pem_electrolyzer" -> PemElectrolyzerAccess.permits(owner, face, role);
            case "celestech:plasma_arc_furnace" -> PlasmaArcFurnaceAccess.permits(owner, face, role);
            case "celestech:rocket_shipyard" -> RocketShipyardAccess.permits(owner, face, role);
            case "celestech:stellar_fabricator" -> StellarFabricatorAccess.permits(owner, face, role);
            case "celestech:supernova_chamber" -> SupernovaChamberAccess.permits(owner, face, role);
            case "oritech:assembler_block" -> AssemblerBlockAccess.permits(owner, face, role);
            case "oritech:centrifuge_block" -> CentrifugeBlockAccess.permits(owner, face, role);
            case "oritech:cooler_block" -> CoolerBlockAccess.permits(owner, face, role);
            case "oritech:deep_drill_block" -> DeepDrillBlockAccess.permits(owner, face, role);
            case "oritech:refinery_block" -> RefineryBlockAccess.permits(owner, face, role);
            case "oritech:tainted_refinery_block" -> TaintedRefineryBlockAccess.permits(owner, face, role);
            default -> true;
        };
    }

    static String inspect(String family, BlockEntity owner, Direction face) {
        return switch (family) {
            case "celestech:cryogenizer" -> CryogenizerAccess.inspect(owner, face);
            case "celestech:dwarf_reactor" -> DwarfReactorAccess.inspect(owner, face);
            case "celestech:forge_core" -> ForgeCoreAccess.inspect(owner, face);
            case "celestech:gas_centrifuge" -> GasCentrifugeAccess.inspect(owner, face);
            case "celestech:launch_platform" -> LaunchPlatformAccess.inspect(owner, face);
            case "celestech:magnetic_rolling_mill" -> MagneticRollingMillAccess.inspect(owner, face);
            case "celestech:pem_electrolyzer" -> PemElectrolyzerAccess.inspect(owner, face);
            case "celestech:plasma_arc_furnace" -> PlasmaArcFurnaceAccess.inspect(owner, face);
            case "celestech:rocket_shipyard" -> RocketShipyardAccess.inspect(owner, face);
            case "celestech:stellar_fabricator" -> StellarFabricatorAccess.inspect(owner, face);
            case "celestech:supernova_chamber" -> SupernovaChamberAccess.inspect(owner, face);
            case "oritech:assembler_block" -> AssemblerBlockAccess.inspect(owner, face);
            case "oritech:centrifuge_block" -> CentrifugeBlockAccess.inspect(owner, face);
            case "oritech:cooler_block" -> CoolerBlockAccess.inspect(owner, face);
            case "oritech:deep_drill_block" -> DrillService.inspect(owner, face);
            case "oritech:refinery_block" -> RefineryBlockAccess.inspect(owner, face);
            case "oritech:tainted_refinery_block" -> TaintedRefineryBlockAccess.inspect(owner, face);
            default -> null;
        };
    }

    static IItemHandler items(String family, IItemHandler original, boolean input, Direction face) {
        return switch (family) {
            case "celestech:launch_platform" -> new StagingSlots(original,input,StagingSlots.Layout.LAUNCH);
            case "celestech:rocket_shipyard" -> new StagingSlots(original,input,StagingSlots.Layout.SHIPYARD);
            case "celestech:stellar_fabricator" -> new StagingSlots(original,input,StagingSlots.Layout.FABRICATOR);
            case "celestech:supernova_chamber" -> new StagingSlots(original,input,StagingSlots.Layout.CHAMBER);
            case "celestech:dwarf_reactor" -> DwarfReactorAccess.items(original, input);
            case "celestech:forge_core" -> ForgeCoreAccess.items(original, input, face);
            case "oritech:assembler_block" -> AssemblerBlockAccess.items(original, input);
            case "oritech:centrifuge_block" -> CentrifugeBlockAccess.items(original, input);
            case "oritech:deep_drill_block" -> DeepDrillBlockAccess.items(original, input);
            case "oritech:refinery_block" -> RefineryBlockAccess.items(original, input);
            case "oritech:tainted_refinery_block" -> TaintedRefineryBlockAccess.items(original, input);
            default -> original;
        };
    }

    static IFluidHandler fluids(String family, IFluidHandler original, boolean input) {
        return switch (family) {
            case "celestech:cryogenizer" -> CryogenizerAccess.fluids(original, input);
            case "celestech:gas_centrifuge" -> GasCentrifugeAccess.fluids(original, input);
            case "celestech:launch_platform" -> LaunchPlatformAccess.fluids(original, input);
            case "celestech:pem_electrolyzer" -> PemElectrolyzerAccess.fluids(original, input);
            case "celestech:plasma_arc_furnace" -> PlasmaArcFurnaceAccess.fluids(original, input);
            case "celestech:rocket_shipyard" -> RocketShipyardAccess.fluids(original, input);
            case "celestech:supernova_chamber" -> SupernovaChamberAccess.fluids(original, input);
            case "oritech:centrifuge_block" -> CentrifugeBlockAccess.fluids(original, input);
            case "oritech:cooler_block" -> CoolerBlockAccess.fluids(original, input);
            case "oritech:refinery_block" -> RefineryBlockAccess.fluids(original, input);
            case "oritech:tainted_refinery_block" -> TaintedRefineryBlockAccess.fluids(original, input);
            default -> original;
        };
    }

    static boolean diagnose(ServerPlayer player, BlockPos pos, Direction side, NativeAccess access) {
        if (access == null || !access.open() || access.role() != FrameSocket.Role.PANEL
                || access.owner() == null || !access.root().equals(pos) || access.face() != side
                || access.level() != player.serverLevel()) return false;
        ServerLevel level=player.serverLevel();
        var mounting=access.part().getBlockPos();
        if (side==null || !level.hasChunkAt(pos) || !player.isAlive() || player.isSpectator()
                || !level.mayInteract(player,mounting) || !player.canInteractWithBlock(mounting,1)
                || !FrameSocket.clear(level,mounting,side)
                || !level.mayInteract(player,pos)) return false;
        String family=BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
        if (!ControllerRights.permits(player,pos,ControllerRights.Action.READ)) return false;
        String reading=instrument(level,pos,side,family);
        String hint=inspect(family,level.getBlockEntity(pos),side);
        String dock=DockInterlock.report(level,pos,family);
        if (reading==null && hint==null && dock==null) return false;
        if (dock!=null) player.sendSystemMessage(Component.literal(dock));
        if (reading!=null) player.displayClientMessage(Component.literal(reading),true);
        if (hint!=null) player.sendSystemMessage(Component.literal(hint));
        return true;
    }

    // One side-specific reader for physical controls and the look-at slip. No simulation or writes.
    static String instrument(ServerLevel level,BlockPos pos,Direction side,String family) {
        if (side==null || !level.hasChunkAt(pos) ||
                !BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString().equals(family)) return null;
        return switch (family) {
            case "celestech:foundry_core","celestech:gravitational_collapser","celestech:giant_crucible",
                "celestech:neutron_stabilizer","celestech:penrose_engine","celestech:security_console",
                "oritech:unstable_container" -> ControllerReadings.measure(level,pos,family);
            case "celestech:cryogenizer", "celestech:dwarf_reactor", "celestech:forge_core", "celestech:gas_centrifuge" -> EquipmentCE01.read(level,pos,side);
            case "celestech:launch_platform", "celestech:magnetic_rolling_mill", "celestech:pem_electrolyzer", "celestech:plasma_arc_furnace" -> EquipmentCE02.read(level,pos,side);
            case "celestech:rocket_shipyard", "celestech:stellar_fabricator", "celestech:supernova_chamber" -> EquipmentCE03.read(level,pos,side);
            case "celestech:air_intake", "celestech:charger", "celestech:dark_matter_collector" -> EquipmentCE04.read(level,pos,side);
            case "celestech:drone_hangar", "celestech:energy_bank", "celestech:fluid_tank_1", "celestech:fluid_tank_2" -> EquipmentCE05.read(level,pos,side);
            case "celestech:fluid_tank_3", "celestech:fluid_tank_4", "celestech:fluid_tank_5" -> EquipmentCE06.read(level,pos,side);
            case "celestech:gas_tank_1", "celestech:gas_tank_2", "celestech:gas_tank_3", "celestech:gas_tank_4" -> EquipmentCE07.read(level,pos,side);
            case "celestech:gas_tank_5" -> EquipmentCE08.read(level,pos,side);
            case "celestech:implant_table", "celestech:implant_table_2", "celestech:implant_table_3", "celestech:implant_table_4", "celestech:implant_table_5" -> EquipmentCE09.read(level,pos,side);
            case "celestech:matter_compactor", "celestech:matter_injector", "celestech:nebula_condenser" -> EquipmentCE10.read(level,pos,side);
            case "celestech:resonant_pulverizer" -> EquipmentCE11.read(level,pos,side);
            case "celestech:solar_panel", "celestech:star_radar", "celestech:stellar_cannon", "celestech:structure_loader" -> EquipmentCE12.read(level,pos,side);
            case "celestech:surgery_chair", "celestech:thermoelectric_generator", "celestech:tracking_antenna" -> EquipmentCE13.read(level,pos,side);
            case "celestech:water_pump" -> EquipmentCE14.read(level,pos,side);
            case "oritech:accelerator_controller", "oritech:assembler_block", "oritech:centrifuge_block", "oritech:cooler_block" -> EquipmentOR01.read(level,pos,side);
            case "oritech:deep_drill_block", "oritech:reactor_controller", "oritech:refinery_block", "oritech:tainted_refinery_block" -> EquipmentOR02.read(level,pos,side);
            case "oritech:accelerator_motor", "oritech:accelerator_ring", "oritech:accelerator_sensor", "oritech:advanced_augment_station" -> EquipmentOR03.read(level,pos,side);
            case "oritech:arcane_augment_station", "oritech:atomic_forge_block", "oritech:augment_application_block", "oritech:big_solar_panel_block" -> EquipmentOR04.read(level,pos,side);
            case "oritech:bio_generator_block", "oritech:black_hole_block", "oritech:destroyer_block", "oritech:drone_port_block" -> EquipmentOR05.read(level,pos,side);
            case "oritech:enchantment_catalyst_block", "oritech:foundry_block", "oritech:fragment_forge_block", "oritech:fuel_generator_block" -> EquipmentOR06.read(level,pos,side);
            case "oritech:hangar_door", "oritech:item_filter_block", "oritech:large_storage_block", "oritech:laser_arm_block" -> EquipmentOR07.read(level,pos,side);
            case "oritech:laser_mirror", "oritech:laser_receiver", "oritech:lava_generator_block", "oritech:particle_collector_block" -> EquipmentOR08.read(level,pos,side);
            case "oritech:pipe_booster_block" -> ControllerReadings.boost(level,pos,side);
            case "oritech:power_pole_block", "oritech:powered_furnace_block", "oritech:pulverizer_block", "oritech:pump_block" -> EquipmentOR09.read(level,pos,side);
            case "oritech:refinery_module_block", "oritech:shrinker_block", "oritech:simple_augment_station", "oritech:steam_engine_block" -> EquipmentOR10.read(level,pos,side);
            case "oritech:tech_door", "oritech:treefeller_block" -> EquipmentOR11.read(level,pos,side);
            case "oritech:charger_block", "oritech:creative_storage_block", "oritech:creative_tank_block", "oritech:enchanter_block" -> EquipmentOR12.read(level,pos,side);
            case "oritech:fertilizer_block", "oritech:placer_block" -> EquipmentOR13.read(level,pos,side);
            case "oritech:small_storage_block", "oritech:small_tank_block", "oritech:spawner_controller_block" -> EquipmentOR14.read(level,pos,side);
            default -> null;
        };
    }
}
