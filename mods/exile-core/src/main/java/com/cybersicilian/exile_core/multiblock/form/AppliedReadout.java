package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Pinned local AE2 and ExtendedAE displays. Caller checks the loaded position and read rights.
 * No inventories, keys, frequencies, network enumeration, simulation or power conversions. */
final class AppliedReadout {
    private AppliedReadout() {}

    private static final ClassValue<ConcurrentHashMap<String,Optional<Method>>> ACCESS=new ClassValue<>() {
        @Override protected ConcurrentHashMap<String,Optional<Method>> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    private static Object local(BlockEntity owner,String name) throws ReflectiveOperationException {
        Method getter=ACCESS.get(owner.getClass()).computeIfAbsent(name,k->{
            try {
                Method m=owner.getClass().getMethod(k);
                var t=m.getReturnType();
                if (!Modifier.isStatic(m.getModifiers()) && (t==boolean.class || t==int.class
                        || t==long.class || t==float.class || t==double.class)) return Optional.of(m);
            } catch (NoSuchMethodException | SecurityException | LinkageError absent) {
                // An unavailable display must not disable the other independent instruments.
            }
            return Optional.empty();
        }).orElse(null);
        return getter==null ? null : getter.invoke(owner);
    }

    private interface Line {
        String show(BlockEntity owner) throws ReflectiveOperationException;
    }

    private static Line flag(String method,String yes,String no) {
        return owner->local(owner,method) instanceof Boolean v ? v ? yes : no : null;
    }
    private static Line property(String key,String label) {
        return owner->{
            var state=owner.getBlockState();
            var field=state.getBlock().getStateDefinition().getProperty(key);
            if (field==null) return null;
            Object value=state.getValue(field);
            if (value instanceof Boolean b) return label+(b ? " on" : " off");
            return label+" "+value.toString().toLowerCase(Locale.ROOT).replace('_',' ');
        };
    }

    private static String digits(Object v) {
        if (!(v instanceof Number n) || !Double.isFinite(n.doubleValue()) || n.doubleValue()<0) return null;
        if (n instanceof Long || n instanceof Integer) return n.toString();
        double d=n.doubleValue();
        if (d==0) return "0";
        if (d<0.01) return "<0.01";
        if (d>=1e12) return String.format(Locale.ROOT,"%.3g",d);
        return java.math.BigDecimal.valueOf(d).setScale(2,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    private static Line value(String method,String label,String unit) {
        return owner->{
            String v=digits(local(owner,method));
            return v==null?null:label+" "+v+unit;
        };
    }
    private static Line level(String now,String max,String label,String unit) {
        return owner->{
            Object a=local(owner,now), b=local(owner,max);
            String v=digits(a), limit=digits(b);
            if (v==null || limit==null || ((Number)b).doubleValue()<=0
                    || ((Number)a).doubleValue()>((Number)b).doubleValue()) return null;
            return label+" "+v+" / "+limit+unit;
        };
    }
    private record Display(String type,Line[] lines) {}
    private static Display entry(String type,Line... lines) { return new Display(type,lines); }

    static String read(String id,BlockEntity owner) {
        if (owner==null || owner.isRemoved()) return null;
        var display=definition(id);
        if (display==null || !display.type.equals(owner.getClass().getName())) return null;
        var text=new StringJoiner(" • ");
        for (Line item:display.lines) {
            try {
                String line=item.show(owner);
                if (line!=null) text.add(line);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                // Never infer an offline, fault or empty state from a missing dependency.
            }
        }
        return text.length()==0 ? null : text.toString();
    }

    private static Display definition(String id) {
        return switch (id) {
        case "ae2:16k_crafting_storage" -> entry("appeng.blockentity.crafting.CraftingBlockEntity",
                flag("isFormed","CPU formed","CPU unformed"), value("getStorageBytes","Part storage"," B"), value("getAcceleratorThreads","Part threads",""));
        case "ae2:1k_crafting_storage" -> entry("appeng.blockentity.crafting.CraftingBlockEntity",
                flag("isFormed","CPU formed","CPU unformed"), value("getStorageBytes","Part storage"," B"), value("getAcceleratorThreads","Part threads",""));
        case "ae2:256k_crafting_storage" -> entry("appeng.blockentity.crafting.CraftingBlockEntity",
                flag("isFormed","CPU formed","CPU unformed"), value("getStorageBytes","Part storage"," B"), value("getAcceleratorThreads","Part threads",""));
        case "ae2:4k_crafting_storage" -> entry("appeng.blockentity.crafting.CraftingBlockEntity",
                flag("isFormed","CPU formed","CPU unformed"), value("getStorageBytes","Part storage"," B"), value("getAcceleratorThreads","Part threads",""));
        case "ae2:64k_crafting_storage" -> entry("appeng.blockentity.crafting.CraftingBlockEntity",
                flag("isFormed","CPU formed","CPU unformed"), value("getStorageBytes","Part storage"," B"), value("getAcceleratorThreads","Part threads",""));
        case "ae2:charger" -> entry("appeng.blockentity.misc.ChargerBlockEntity",
                flag("isWorking","Charging","Charger idle"));
        case "ae2:chest" -> entry("appeng.blockentity.storage.MEChestBlockEntity",
                flag("isPowered","Chest powered","Chest offline"));
        case "ae2:condenser" -> entry("appeng.blockentity.misc.CondenserBlockEntity",
                value("getStoredPower","Stored matter",""), value("getRequiredPower","Output cost",""));
        case "ae2:controller" -> entry("appeng.blockentity.networking.ControllerBlockEntity",
                property("state","ME controller"));
        case "ae2:crafting_accelerator" -> entry("appeng.blockentity.crafting.CraftingBlockEntity",
                flag("isFormed","CPU formed","CPU unformed"), value("getStorageBytes","Part storage"," B"), value("getAcceleratorThreads","Part threads",""));
        case "ae2:crafting_monitor" -> entry("appeng.blockentity.crafting.CraftingMonitorBlockEntity",
                flag("isFormed","CPU formed","CPU unformed"), value("getStorageBytes","Part storage"," B"), value("getAcceleratorThreads","Part threads",""));
        case "ae2:crafting_unit" -> entry("appeng.blockentity.crafting.CraftingBlockEntity",
                flag("isFormed","CPU formed","CPU unformed"), value("getStorageBytes","Part storage"," B"), value("getAcceleratorThreads","Part threads",""));
        case "ae2:crystal_resonance_generator" -> entry("appeng.blockentity.networking.CrystalResonanceGeneratorBlockEntity",
                flag("isSuppressed","Resonance suppressed","Resonance enabled"));
        case "ae2:dense_energy_cell" -> entry("appeng.blockentity.networking.EnergyCellBlockEntity",
                level("getAECurrentPower","getAEMaxPower","Stored energy"," AE"));
        case "ae2:drive" -> entry("appeng.blockentity.storage.DriveBlockEntity",
                flag("isPowered","Drive online","Drive offline"), value("getCellCount","Cell bays",""));
        case "ae2:energy_acceptor" -> entry("appeng.blockentity.networking.EnergyAcceptorBlockEntity",
                level("getAECurrentPower","getAEMaxPower","Local buffer"," AE"));
        case "ae2:energy_cell" -> entry("appeng.blockentity.networking.EnergyCellBlockEntity",
                level("getAECurrentPower","getAEMaxPower","Stored energy"," AE"));
        case "ae2:growth_accelerator" -> entry("appeng.blockentity.misc.GrowthAcceleratorBlockEntity",
                level("getAECurrentPower","getAEMaxPower","Local buffer"," AE"));
        case "ae2:inscriber" -> entry("appeng.blockentity.misc.InscriberBlockEntity",
                level("getProcessingTime","getMaxProcessingTime","Press cycle",""), flag("isSmash","Ram down","Ram raised"));
        case "ae2:io_port" -> entry("appeng.blockentity.storage.IOPortBlockEntity",
                flag("isActive","Port online","Port offline"));
        case "ae2:light_detector" -> entry("appeng.blockentity.misc.LightDetectorBlockEntity",
                flag("isExposedToLight","Light detected","No light detected"));
        case "ae2:molecular_assembler" -> entry("appeng.blockentity.crafting.MolecularAssemblerBlockEntity",
                flag("isPowered","Assembler powered","Assembler offline"), value("getCraftingProgress","Progress",""));
        case "ae2:pattern_provider" -> entry("appeng.blockentity.crafting.PatternProviderBlockEntity",
                property("push_direction","Output side"));
        case "ae2:quantum_link" -> entry("appeng.blockentity.qnb.QuantumBridgeBlockEntity",
                flag("isFormed","Ring formed","Ring unformed"));
        case "ae2:quantum_ring" -> entry("appeng.blockentity.qnb.QuantumBridgeBlockEntity",
                flag("isFormed","Ring formed","Ring unformed"));
        case "ae2:spatial_anchor" -> entry("appeng.blockentity.spatial.SpatialAnchorBlockEntity",
                flag("isActive","Anchor online","Anchor offline"));
        case "ae2:spatial_io_port" -> entry("appeng.blockentity.spatial.SpatialIOPortBlockEntity",
                flag("isActive","Spatial port online","Spatial port offline"));
        case "ae2:spatial_pylon" -> entry("appeng.blockentity.spatial.SpatialPylonBlockEntity",
                property("powered_on","Pylon power"));
        case "ae2:vibration_chamber" -> entry("appeng.blockentity.misc.VibrationChamberBlockEntity",
                value("getRemainingFuelTicks","Fuel remaining"," fuel ticks"));
        case "ae2:wireless_access_point" -> entry("appeng.blockentity.networking.WirelessAccessPointBlockEntity",
                flag("isActive","Access point online","Access point offline"), value("getRange","Signal range"," blocks"));
        case "extendedae:assembler_matrix_crafter" -> entry("com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixCrafter",
                flag("isFormed","Matrix formed","Matrix unformed"), flag("isActive","Matrix online","Matrix offline"));
        case "extendedae:assembler_matrix_frame" -> entry("com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixFrame",
                flag("isFormed","Matrix formed","Matrix unformed"), flag("isActive","Matrix online","Matrix offline"));
        case "extendedae:assembler_matrix_glass" -> entry("com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixGlass",
                flag("isFormed","Matrix formed","Matrix unformed"), flag("isActive","Matrix online","Matrix offline"));
        case "extendedae:assembler_matrix_pattern" -> entry("com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixPattern",
                flag("isFormed","Matrix formed","Matrix unformed"), flag("isActive","Matrix online","Matrix offline"));
        case "extendedae:assembler_matrix_speed" -> entry("com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixSpeed",
                flag("isFormed","Matrix formed","Matrix unformed"), flag("isActive","Matrix online","Matrix offline"));
        case "extendedae:assembler_matrix_wall" -> entry("com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixWall",
                flag("isFormed","Matrix formed","Matrix unformed"), flag("isActive","Matrix online","Matrix offline"));
        case "extendedae:caner" -> entry("com.glodblock.github.extendedae.common.tileentities.TileCaner",
                flag("isDone","Container complete","Container incomplete"));
        case "extendedae:circuit_cutter" -> entry("com.glodblock.github.extendedae.common.tileentities.TileCircuitCutter",
                flag("isWorking","Processing","Process idle"), value("getProgress","Progress",""));
        case "extendedae:crystal_assembler" -> entry("com.glodblock.github.extendedae.common.tileentities.TileCrystalAssembler",
                flag("isWorking","Processing","Process idle"), value("getProgress","Progress",""));
        case "extendedae:crystal_fixer" -> entry("com.glodblock.github.extendedae.common.tileentities.TileCrystalFixer",
                value("getProgress","Crystal repair progress",""));
        case "extendedae:ex_charger" -> entry("com.glodblock.github.extendedae.common.tileentities.TileExCharger",
                flag("isWorking","Charging","Charger idle"));
        case "extendedae:ex_drive" -> entry("com.glodblock.github.extendedae.common.tileentities.TileExDrive",
                flag("isPowered","Drive online","Drive offline"), value("getCellCount","Cell bays",""));
        case "extendedae:ex_inscriber" -> entry("com.glodblock.github.extendedae.common.tileentities.TileExInscriber",
                level("getAECurrentPower","getAEMaxPower","Local buffer"," AE"));
        case "extendedae:ex_io_port" -> entry("com.glodblock.github.extendedae.common.tileentities.TileExIOPort",
                flag("isActive","Port online","Port offline"));
        case "extendedae:ex_molecular_assembler" -> entry("com.glodblock.github.extendedae.common.tileentities.TileExMolecularAssembler",
                flag("isPowered","Assembler powered","Assembler offline"));
        case "extendedae:ex_pattern_provider" -> entry("com.glodblock.github.extendedae.common.tileentities.TileExPatternProvider",
                property("push_direction","Output side"));
        case "extendedae:vacuum_interface" -> entry("com.glodblock.github.extendedae.common.tileentities.TileVacuumInterface",
                flag("isDisplayArea","Area visible","Area hidden"));
        case "extendedae:wireless_connect" -> entry("com.glodblock.github.extendedae.common.tileentities.TileWirelessConnector",
                property("connected","Radio connection"));
        case "extendedae:wireless_hub" -> entry("com.glodblock.github.extendedae.common.tileentities.TileWirelessHub",
                property("connected","Radio connection"));
        default -> null;
        };
    }
}
