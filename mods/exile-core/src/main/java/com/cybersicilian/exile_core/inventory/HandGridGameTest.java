package com.cybersicilian.exile_core.inventory;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HandGridGameTest {
    private HandGridGameTest() {}

    @GameTest(template = "empty", batch = "hand_work")
    public static void splitAndTakePublishOnlyTheFinishedPattern(GameTestHelper h) {
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "split_grid"));
        var menu = new ExileInventoryMenu(1, player.getInventory(), List.of());
        HandGrid grid = menu.handGrid();
        h.assertTrue(menu.handCells().size() == 9 && menu.handResult().isActive()
                && menu.handCells().stream().allMatch(slot -> slot.isActive() && slot.mayPlace(new ItemStack(Items.OAK_PLANKS))),
                "all nine cells work without a perk");
        int top = ExileInventoryMenu.CRAFT, bottom = top + HandGrid.SIZE;
        int before = menu.getStateId();
        menu.setCarried(new ItemStack(Items.OAK_PLANKS, 5));
        menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(0, 0), ClickType.QUICK_CRAFT, player);
        for (int cell : new int[]{top, bottom}) {
            menu.clicked(cell, AbstractContainerMenu.getQuickcraftMask(1, 0), ClickType.QUICK_CRAFT, player);
        }
        menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(2, 0), ClickType.QUICK_CRAFT, player);
        h.assertTrue(menu.getSlot(top).getItem().getCount() == 2 && menu.getSlot(bottom).getItem().getCount() == 2
                && menu.getCarried().getCount() == 1, "split two pairs and keep the odd plank");
        h.assertTrue(menu.getStateId() == before + 1 && menu.handResult().getItem().is(Items.STICK),
                "only the final two-plank pattern should be sent");
        h.assertTrue(!menu.handResult().mayPickup(player), "the split must not bypass the work timer");
        menu.clicked(top, 1, ClickType.PICKUP, player);
        h.assertTrue(menu.getStateId() == before + 1 && menu.getCarried().isEmpty(), "same output needs no packet");
        int ticks = grid.ticksNeeded();
        for (int i = 1; i < ticks; i++) grid.tick();
        h.assertTrue(!grid.ready(), "wait for the last tick");
        grid.tick();
        h.assertTrue(grid.ready(), "work complete without training");
        menu.clicked(ExileInventoryMenu.RESULT, 0, ClickType.PICKUP, player);
        h.assertTrue(menu.getCarried().is(Items.STICK) && menu.getSlot(top).getItem().getCount() == 2
                && menu.getSlot(bottom).getItem().getCount() == 1, "take exactly one craft");
        h.assertTrue(menu.getStateId() == before + 2 && menu.handResult().getItem().is(Items.STICK)
                && !grid.ready(), "send one fresh result and restart work");
        h.succeed();
    }
}
