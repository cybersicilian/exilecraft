package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class EquipmentInstrumentsGameTest {
    private EquipmentInstrumentsGameTest() {}

    @GameTest(template="empty",batch="equipment_readout")
    public static void passiveDisplay(GameTestHelper h) {
        for (String machine:new String[]{"ae2:energy_cell","ae2:dense_energy_cell","ae2:charger",
                "ae2:inscriber","ae2:controller","ae2:quantum_ring","ae2:crafting_unit",
                "ae2:1k_crafting_storage","ae2:crafting_monitor","ae2:light_detector","ae2:pattern_provider",
                "extendedae:ex_pattern_provider","extendedae:ex_charger","extendedae:crystal_assembler",
                "extendedae:circuit_cutter","extendedae:crystal_fixer","extendedae:assembler_matrix_frame",
                "botania:mana_pool","botania:mana_pump","botania:petal_apothecary"}) {
            sample(h,machine);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="equipment_readout")
    public static void botaniaOwners(GameTestHelper h) {
        for (String machine:new String[]{"botania:mana_spreader", "botania:endoflame",
                "botania:gourmaryllis", "botania:hydroangeas", "botania:munchdew",
                "botania:thermalily", "botania:loonium"}) {
            sample(h,machine);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="equipment_readout")
    public static void appliedStateAndPassiveReads(GameTestHelper h) {
        var world=h.getLevel();
        var at=h.absolutePos(new BlockPos(3,2,3));
        for (String machine:new String[]{"ae2:energy_cell","extendedae:ex_charger"}) {
            var id=ResourceLocation.parse(machine);
            var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(),"Missing "+machine);
            world.setBlock(at,state,2);
            var owner=world.getBlockEntity(at);
            h.assertTrue(owner!=null,"Missing native owner "+machine);
            var before=owner.saveWithoutMetadata(world.registryAccess());
            String first=EquipmentInstruments.read(world,at,Direction.UP,id,owner);
            h.assertTrue(first!=null && !first.isBlank(),"Missing observation "+machine);
            for (int i=0;i<32;i++) {
                h.assertTrue(first.equals(EquipmentInstruments.read(world,at,Direction.UP,id,owner)),
                        "Repeated observation changed "+machine);
            }
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())),
                    "Repeated observations changed native data "+machine);
            // Deliberately desynchronize the owner's cached state from the world.
            owner.setBlockState(Blocks.STONE.defaultBlockState());
            h.assertTrue(EquipmentInstruments.read(world,at,Direction.UP,id,owner)==null,
                    "Accepted stale owner state "+machine);
            owner.setBlockState(state);
            h.assertTrue(first.equals(EquipmentInstruments.read(world,at,Direction.UP,id,owner)),
                    "Did not recover after state synchronization "+machine);
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())),
                    "State check changed native data "+machine);
            world.setBlock(at,Blocks.AIR.defaultBlockState(),2);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="equipment_readout")
    public static void sideConfiguration(GameTestHelper h) {
        var world=h.getLevel();
        var at=h.absolutePos(new BlockPos(3,2,3));
        for (String path:new String[]{"metal_barrel","wooden_barrel"}) {
            var id=ResourceLocation.fromNamespaceAndPath("immersiveengineering",path);
            var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(),"Missing "+path);
            world.setBlock(at,state,2);
            var owner=world.getBlockEntity(at);
            h.assertTrue(owner!=null,"Missing native barrel");
            var before=owner.saveWithoutMetadata(world.registryAccess());
            for (Direction side:Direction.values()) {
                String line=EquipmentInstruments.read(world,at,side,id,owner);
                h.assertTrue(line!=null && line.startsWith("Fluid side "+side.getName()),"Wrong side "+side);
            }
            h.assertTrue(owner.saveWithoutMetadata(world.registryAccess()).equals(before),"Changed barrel settings");
            world.setBlock(at,Blocks.AIR.defaultBlockState(),2);
        }
        h.succeed();
    }

    private static void sample(GameTestHelper h,String machine) {
        var world=h.getLevel();
        var at=h.absolutePos(new BlockPos(3,2,3));
        var id=ResourceLocation.parse(machine);
        var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        h.assertTrue(EquipmentInstruments.supports(id.getNamespace()) && !state.isAir(),"Missing "+machine);
        world.setBlock(at,state,2);
        var owner=world.getBlockEntity(at);
        h.assertTrue(owner!=null,"Missing native owner "+machine);
        var before=owner.saveWithoutMetadata(world.registryAccess());
        String a=EquipmentInstruments.read(world,at,Direction.UP,id,owner);
        String b=EquipmentInstruments.read(world,at,Direction.DOWN,id,owner);
        h.assertTrue(a!=null && !a.isBlank() && !a.contains("unavailable") && a.equals(b),"Missing observation "+machine);
        h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())),"Read modified "+machine);
        h.assertTrue(EquipmentInstruments.read(world,at,Direction.UP,ResourceLocation.parse("minecraft:air"),owner)==null,
                "Accepted wrong block "+machine);
        world.setBlock(at,Blocks.AIR.defaultBlockState(),2);
        world.setBlock(at,state,2);
        h.assertTrue(EquipmentInstruments.read(world,at,Direction.UP,id,owner)==null,"Reused old "+machine);
        world.setBlock(at,Blocks.AIR.defaultBlockState(),2);
    }

    @GameTest(template="empty",batch="equipment_readout")
    public static void finiteReadings(GameTestHelper h) {
        h.assertTrue(EquipmentTFMG.describe(false,-1,10,0,40)==null &&
                EquipmentTFMG.describe(false,3,2,0,40)==null &&
                EquipmentTFMG.describe(true,0,10,1,0)==null,"Bad tank report");
        h.assertTrue(ChemicalReadout.describeTower(false,1,0)==null
                && ChemicalReadout.describeTower(true,42,42).contains("Tank full")
                && ChemicalReadout.describeTower(true,11,10)==null,"Distillation volume boundary");
        String report=EquipmentTFMG.describe(true,4,10,40,40);
        h.assertTrue(report.contains("Recipe selected (progress unknown)") && report.contains("Tank full")
                && report.contains("4/10 mB") && report.contains("40/40 mB"),"Dropped tank boundary");
        h.assertTrue(ChemicalReadout.describeTower(true,1,10).contains("progress unknown")
                && !ChemicalReadout.describeTower(false,1,10).contains("progress unknown"),"Tower progress claim");
        h.succeed();
    }
}
