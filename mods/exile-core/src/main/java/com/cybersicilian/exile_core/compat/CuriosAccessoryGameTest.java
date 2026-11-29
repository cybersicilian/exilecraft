package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.accessory.AccessoryRegistry;
import com.cybersicilian.exile_core.accessory.Fused;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

/**
 * A combined accessory's parts worn in the hidden slot, written back, and taken off with it (Curios loaded).
 * Registered only by ExileCompat when Curios is loaded: no {@code @GameTestHolder}, which would load it without Curios (#508).
 */
@PrefixGameTestTemplate(false)
public final class CuriosAccessoryGameTest {
    private CuriosAccessoryGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void combinedPartsAreWornAndWrittenBack(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ICuriosItemHandler curios = CuriosApi.getCuriosInventory(player).orElse(null);
        helper.assertTrue(curios != null, "the player has a Curios inventory");
        ICurioStacksHandler pool = curios.getStacksHandler(AccessoryPool.POOL).orElse(null);
        ICurioStacksHandler parts = curios.getStacksHandler(AccessoryPool.FUSED).orElse(null);
        helper.assertTrue(pool != null && pool.getSlots() > 0, "the player has the pool");
        helper.assertTrue(parts != null && parts.getSlots() == 0, "the player has the parts slot, empty");
        helper.assertFalse(parts.isVisible(), "no screen shows the parts slot");

        ItemStack host = new ItemStack(Items.LEATHER_BOOTS);
        host.set(AccessoryRegistry.FUSED.get(), new Fused(AccessoryRegistry.FUSED.getId(),
                List.of(new ItemStack(Items.FEATHER), new ItemStack(Items.STRING))));
        pool.getStacks().setStackInSlot(0, host);
        CuriosFusedMirrors.sync(player);
        parts = curios.getStacksHandler(AccessoryPool.FUSED).orElseThrow();
        helper.assertTrue(parts.getSlots() == 2, "both parts are worn");
        ItemStack worn = parts.getStacks().getStackInSlot(0);
        helper.assertTrue(worn.is(Items.FEATHER) && worn.has(AccessoryRegistry.MIRROR.get()), "the feather is worn as a mirror");
        helper.assertFalse(CuriosPool.fits(worn), "a mirror never fits the pool");
        helper.assertFalse(AccessoryPool.fits(new ItemStack(Items.LEATHER_BOOTS)), "untagged boots don't fit the pool");

        ItemStack changed = worn.copy();
        changed.set(DataComponents.CUSTOM_NAME, Component.literal("worn"));
        parts.getStacks().setStackInSlot(0, changed);
        CuriosFusedMirrors.sync(player);
        ItemStack part = pool.getStacks().getStackInSlot(0).get(AccessoryRegistry.FUSED.get()).parts().get(0);
        helper.assertTrue(part.has(DataComponents.CUSTOM_NAME) && !part.has(AccessoryRegistry.MIRROR.get()),
                "a change to a worn part is written back to the combined accessory, without the mirror link");

        parts.getStacks().setStackInSlot(1, ItemStack.EMPTY);
        CuriosFusedMirrors.sync(player);
        helper.assertTrue(pool.getStacks().getStackInSlot(0).get(AccessoryRegistry.FUSED.get()).parts().size() == 1,
                "a part used up leaves the combined accessory");

        pool.getStacks().setStackInSlot(0, ItemStack.EMPTY);
        CuriosFusedMirrors.sync(player);
        helper.assertTrue(curios.getStacksHandler(AccessoryPool.FUSED).orElseThrow().getSlots() == 0,
                "taking the combined accessory off takes its parts off");
        helper.assertTrue(player.getInventory().items.stream().noneMatch(s -> s.has(AccessoryRegistry.MIRROR.get())),
                "no mirror reached the inventory");
        helper.succeed();
    }
}
