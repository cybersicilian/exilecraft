package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the installed observation path without activating a ritual. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SiteAltarReadoutGameTest {
    private SiteAltarReadoutGameTest() {}

    @GameTest(template="empty", batch="equipment_readout")
    public static void darkAltarVariants(GameTestHelper h) {
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        for (String name:new String[]{"dark_altar", "dark_altar_blackstone", "dark_altar_crypt_stone",
                "dark_altar_deepslate", "dark_altar_end_stone", "dark_altar_highrock", "dark_altar_marble",
                "dark_altar_nether_brick", "dark_altar_ominous_stone", "dark_altar_prismarine", "dark_altar_stone"}) {
            var id=ResourceLocation.fromNamespaceAndPath("goety",name);
            var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir() && state.hasProperty(BlockStateProperties.LIT),"Missing lit altar "+id);
            for (boolean lit:new boolean[]{false,true}) {
                world.setBlock(pos,state.setValue(BlockStateProperties.LIT,lit),2);
                var owner=world.getBlockEntity(pos);
                h.assertTrue(owner!=null,"Missing altar entity "+id);
                var before=owner.saveWithoutMetadata(world.registryAccess());
                String observed=EquipmentInstruments.read(world,pos,Direction.UP,id,owner);
                h.assertTrue(("Dark altar • "+(lit?"Lit":"Unlit")).equals(observed),"Incorrect altar observation "+id);
                h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())),"Observation changed altar "+id);
            }
            world.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        }
        h.succeed();
    }

    @GameTest(template="empty", batch="equipment_readout")
    public static void heldRitualDevicesHaveNoReadout(GameTestHelper h) {
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        for (String path:new String[]{"imperfect_ritual_stone", "master_ritual_stone",
                "inverted_master_ritual_stone", "incense_altar", "sanguine_crafter"}) {
            var id=ResourceLocation.fromNamespaceAndPath("neovitae",path);
            var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(),"Missing held device "+id);
            world.setBlock(pos,state,2);
            var owner=world.getBlockEntity(pos);
            h.assertTrue(owner!=null,"Missing held owner "+id);
            var before=owner.saveWithoutMetadata(world.registryAccess());
            h.assertTrue(EquipmentInstruments.read(world,pos,Direction.UP,id,owner)==null,
                    "Unexpected held device readout "+id);
            h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())),"Changed held device "+id);
            world.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        }
        h.succeed();
    }

    @GameTest(template="empty", batch="equipment_readout")
    public static void bloodAltarReplacement(GameTestHelper h) {
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        var id=ResourceLocation.parse("neovitae:ara_vitae");
        var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        h.assertTrue(!state.isAir(),"Missing Ara Vitae");
        world.setBlock(pos,state,2);
        var owner=world.getBlockEntity(pos);
        h.assertTrue(owner!=null,"Missing Ara Vitae entity");
        var before=owner.saveWithoutMetadata(world.registryAccess());
        String first=EquipmentInstruments.read(world,pos,Direction.UP,id,owner);
        String second=EquipmentInstruments.read(world,pos,Direction.DOWN,id,owner);
        h.assertTrue(java.util.Objects.equals(first,second),"Side changed altar observation");
        h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())),"Observation changed Ara Vitae");
        h.assertTrue(EquipmentInstruments.read(world,pos,Direction.UP,ResourceLocation.parse("minecraft:air"),owner)==null,
                "Accepted wrong identity");
        world.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        world.setBlock(pos,state,2);
        h.assertTrue(EquipmentInstruments.read(world,pos,Direction.UP,id,owner)==null,"Accepted replaced altar entity");
        world.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        h.succeed();
    }
}
