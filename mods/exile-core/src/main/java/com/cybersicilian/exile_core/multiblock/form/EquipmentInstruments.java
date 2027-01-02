package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.compat.botania.BotaniaReadout;
import com.cybersicilian.exile_core.compat.create.AddonKineticReadout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;

/** Native observations on an authorized, currently targeted block. No polling or saved handles. */
final class EquipmentInstruments {
    private EquipmentInstruments() {}

    static boolean supports(String namespace) {
        return switch (namespace) {
            case "createcasing","draconicevolution","neovitae","avaritia","createbigcannons",
                    "goety","complicated_bees","light_bulb_addon_create_crafts_and__addions",
                    "oritech","celestech","ae2","extendedae","botania","immersiveengineering",
                    "exile_core","exile_frontier","chipped","createpropulsion","manifold",
                    "electrodynamics","tfmg","minetorio","tconstruct","createaddition","createdieselgenerators" -> true;
            default -> false;
        };
    }

    static String read(ServerLevel level, BlockPos pos, Direction side, ResourceLocation id, BlockEntity owner) {
        if (side==null || !level.hasChunkAt(pos)) return null;
        var state=level.getBlockState(pos);
        if (!id.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock())) || level.getBlockEntity(pos)!=owner
                || owner!=null && (owner.isRemoved() || owner.getLevel()!=level
                || !pos.equals(owner.getBlockPos()) || state!=owner.getBlockState())) return null;
        return switch (id.getNamespace()) {
            case "createcasing" -> CasingWorkingHeadReadout.read(level,pos,id,owner);
            case "chipped" -> CHPIDInstrument.read(level,pos,side);
            case "createpropulsion" -> id.getPath().equals("lidar") ? PropulsionLidarReadout.read(level,pos,side) : null;
            case "manifold" -> id.getPath().equals("container")
                    ? ManifoldCustodyReadout.read(level,pos,side) : ManifoldReadout.read(id,owner);
            case "exile_core" -> switch (id.getPath()) {
                case "reinforced_fluid_tank","laminated_fluid_tank" -> TierTankCapacityReadout.read(level,pos,owner);
                case "electric_heater","electrolysis_cell","geothermal_crucible","leyline_tap" ->
                        PowerDeviceReadout.read(level,pos,side);
                case "cupel_hearth","roasting_hearth","retort","leaching_tub","crucible" ->
                        LabReadout.read(id.getPath(),owner);
                default -> null;
            };
            case "exile_frontier" -> FrontierSiteReadout.read(level,pos,side);
            case "oritech","celestech" -> NativeRoutes.instrument(level,pos,side,id.toString());
            case "ae2","extendedae" -> AppliedReadout.read(id.toString(),owner);
            case "botania" -> ModList.get().isLoaded("botania") ? BotaniaReadout.instrument(level,pos,owner) : null;
            case "immersiveengineering" -> switch (id.getPath()) {
                case "windmill" -> IEWindmillReadout.read(level,pos,side);
                case "blast_furnace","advanced_blast_furnace" -> IEBlastReadout.read(level,pos,side);
                case "coke_oven" -> IECokeReadout.read(level,pos,side);
                case "excavator","bucket_wheel" -> IEExcavatorReadout.read(level,pos,side);
                case "sample_drill" -> EquipmentIE.read(level,pos,side);
                case "fluid_pump","metal_barrel","wooden_barrel" -> FluidSideReadout.read(level,pos,side);
                case "current_transformer" -> IEPInstrument.read(level,pos,side);
                default -> null;
            };
            case "electrodynamics" -> switch (id.getPath()) {
                case "batterybox","lithiumbatterybox","carbynebatterybox" -> BatteryReadout.read(level,pos,side);
                case "compressor","advancedcompressor","decompressor","advanceddecompressor" ->
                        ElectrodynamicsReadout.read(level,pos,side);
                default -> GeneratorSignal.read(level,pos,side);
            };
            case "draconicevolution" -> switch (id.getPath()) {
                case "crafting_core" -> FusionReadout.read(level,pos,side);
                case "energy_core" -> DraconicStorageReadout.read(owner);
                default -> null;
            };
            case "neovitae" -> BloodAltarReadout.read(level,pos,side);
            case "avaritia" -> CompressorFacing.read(level,pos,side);
            case "createbigcannons" -> switch(id.getPath()) {
                case "basin_foundry_lid","cannon_builder","cannon_drill","cannon_loader" ->
                        AddonKineticReadout.instrument(level,pos,owner);
                default -> null;
            };
            case "goety" -> AltarReadout.read(level,pos,side);
            case "complicated_bees" -> ApiaryReadout.read(level,pos,side);
            case "light_bulb_addon_create_crafts_and__addions" -> LineReadout.read(level,pos,side);
            case "tconstruct" -> CastingReadout.read(level,pos,side);
            case "minetorio" -> MineTorioReadout.read(level,pos,side);
            case "tfmg" -> id.getPath().equals("coke_oven") ? EquipmentTFMG.read(level,pos,side)
                    : ChemicalReadout.read(level,pos,side);
            case "createaddition" -> AddonKineticReadout.instrument(level,pos,owner);
            case "createdieselgenerators" -> {
                String guidance = DieselServiceReadout.read(id,owner);
                yield guidance != null ? guidance : AddonKineticReadout.instrument(level,pos,owner);
            }
            default -> null;
        };
    }
}
