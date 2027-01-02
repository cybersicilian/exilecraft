package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.gaswash.GasWashPlant;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Physical stock ports and an obstructed fixed pump site on the real formed plant. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WashInventoryGameTest {
    private WashInventoryGameTest() {}

    @GameTest(template = "empty", batch = "wash_inventory")
    public static void stockPortsAndObstructedAcidMount(GameTestHelper h) {
        var frame = FormGameTest.build(h, GasWashPlant.ID, FormGameTest.hammer());
        var c = frame.controller();
        var steel = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        h.setBlock(c.offset(-1, -2, 0), steel);
        h.setBlock(c.offset(0, -2, 0), steel);
        h.assertTrue(FormGameTest.strikeAt(h, c, frame.hammer()) == FormService.Outcome.FORMED, "formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        try {
            var inlet = GasWashPlant.INSTANCE.ports(m).face(GasWashPlant.DRUM);
            var outlet = GasWashPlant.INSTANCE.ports(m).face(GasWashPlant.CHUTE);
            h.assertTrue(inlet != null && outlet != null, "stock faces missing");
            var ore = new ItemStack(Items.RAW_IRON, 3);
            h.assertTrue(!GasWashPlant.metal(h.getLevel(), ore).isEmpty(), "fixture requires raw iron smelting recipe and ore tag");
            h.assertTrue(inlet.insertItem(0, ore, true).isEmpty() && GasWashPlant.stock(m).total() == 0,
                    "simulated insertion changed stock");
            h.assertTrue(inlet.insertItem(0, new ItemStack(Items.STONE), false).getCount() == 1,
                    "invalid feed accepted");
            h.assertTrue(inlet.insertItem(0, ore, false).isEmpty() && GasWashPlant.stock(m).total() == 3,
                    "real insertion did not persist");
            h.assertTrue(inlet.extractItem(0, 1, false).isEmpty(), "automation extracted feed");
            h.assertTrue(!outlet.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(),
                    "output accepted insertion");
            var site = Fittings.port(m, "acid").orElseThrow();
            h.getLevel().setBlockAndUpdate(site.at(), Blocks.STONE.defaultBlockState());
            h.assertTrue(!GasWashPlant.acidGrade(m) && Fittings.port(m, "acid").orElseThrow().at().equals(site.at()),
                    "obstruction moved or activated acid mount");
            h.getLevel().setBlockAndUpdate(site.at(), Blocks.AIR.defaultBlockState());
            h.succeed();
        } finally {
            FormGameTest.clear(h, frame);
        }
    }
}
