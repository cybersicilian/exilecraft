package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitDetach24GameTest {
    private FitDetach24GameTest() {}

    @GameTest(template = "empty", batch = "exile_machine_frame")
    public static void catalyticPlantMemberLossClosesCachedFeed(GameTestHelper h) {
        var f = FormGameTest.build(h, ResourceLocation.parse("exile_core:catalytic_plant"), FormGameTest.hammer());
        var c = f.controller();
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "plant formation");
        var level = h.getLevel();
        var original = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var reg = level.registryAccess();
        // The existing family fixture seeds the sample because FakePlayer seating is rejected.
        original.data().put("sample", new ItemStack(Items.LAPIS_LAZULI).save(reg));
        var feed = original.worldPos(original.layout().cellsOf("feed").getFirst());
        var cached = level.getCapability(Capabilities.ItemHandler.BLOCK, feed, Direction.UP);
        var offer = new ItemStack(Items.COBBLESTONE, 1);
        h.assertTrue(FormedParts.loadedMaster(level, feed).orElse(null) == original
                && cached != null && cached.insertItem(0, offer, true).isEmpty(), "original feed binding");
        var gap = f.placed().keySet().stream()
                .filter(p -> !p.equals(c) && !h.absolutePos(p).equals(feed)).findFirst().orElseThrow();
        var member = f.placed().get(gap);
        h.setBlock(gap, Blocks.AIR);
        h.assertTrue(level.getBlockEntity(h.absolutePos(c)) != original
                && cached.insertItem(0, offer, false).getCount() == 1
                && cached.getSlots() == 0, "removed member left cached feed open");
        h.setBlock(gap, member);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "plant reformation");
        var restored = (FormedMasterBlockEntity) h.getBlockEntity(c);
        restored.data().put("sample", new ItemStack(Items.LAPIS_LAZULI).save(reg));
        var fresh = level.getCapability(Capabilities.ItemHandler.BLOCK, feed, Direction.UP);
        h.assertTrue(restored != original && FormedParts.loadedMaster(level, feed).orElse(null) == restored
                && cached.insertItem(0, offer, false).getCount() == 1 && cached.getSlots() == 0
                && fresh != null && fresh.insertItem(0, offer, false).isEmpty()
                && fresh.getStackInSlot(0).getCount() == 1, "restoration must require fresh feed binding");
        FormGameTest.clear(h, f);
        h.succeed();
    }
}
