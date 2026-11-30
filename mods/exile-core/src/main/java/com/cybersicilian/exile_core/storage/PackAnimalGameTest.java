package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A tamed, chested donkey is nearby storage: its packs (not its saddle) are read, taken from and stacked into. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PackAnimalGameTest {
    private static final ResourceLocation COBBLE = ResourceLocation.withDefaultNamespace("cobblestone");
    private static final ResourceLocation SADDLE = ResourceLocation.withDefaultNamespace("saddle");

    private PackAnimalGameTest() {}

    /** The donkey stands past the template, so its ground is loaded first ({@link Arena}). */
    @GameTest(template = "empty")
    public static void donkeyPacksAreNearbyStorage(GameTestHelper helper) {
        Arena.whenLoaded(helper, new BlockPos(-3, 0, -3), new BlockPos(5, 6, 5), () -> {
            AbstractChestedHorse donkey = helper.spawn(EntityType.DONKEY, new BlockPos(1, 2, 1));
            donkey.setNoAi(true);
            donkey.setTamed(true);
            donkey.getSlot(499).set(new ItemStack(Items.CHEST));   // vanilla's chest slot: equips and resizes the inventory
            donkey.getInventory().setItem(AbstractChestedHorse.INV_SLOT_SADDLE, new ItemStack(Items.SADDLE));
            donkey.getInventory().setItem(1, new ItemStack(Items.COBBLESTONE, 20));

            BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
            Map<ResourceLocation, Long> near = StockpileService.INSTANCE.contentsNear(helper.getLevel(), at, 4);
            if (near.getOrDefault(COBBLE, 0L) != 20L) {
                helper.fail("Expected 20 cobblestone in the donkey's packs, nearby storage read " + near);
                return;
            }
            if (near.containsKey(SADDLE)) {
                helper.fail("The saddle slot was read as storage");
                return;
            }
            ItemStack got = StockpileService.INSTANCE.takeNear(helper.getLevel(), at, 4, s -> s.is(Items.COBBLESTONE), 5, false);
            if (got.getCount() != 5 || donkey.getInventory().getItem(1).getCount() != 15) {
                helper.fail("Taking 5 cobblestone left " + donkey.getInventory().getItem(1) + " and returned " + got);
                return;
            }
            // Packs carry blocks: the chest rule does not apply to them.
            ItemStack left = StockpileService.INSTANCE.putNear(helper.getLevel(), at, 4, new ItemStack(Items.COBBLESTONE, 5), false);
            if (!left.isEmpty() || donkey.getInventory().getItem(1).getCount() != 20) {
                helper.fail("Stacking 5 cobblestone back left " + left + " outside, packs hold " + donkey.getInventory().getItem(1));
                return;
            }
            donkey.setTamed(false);
            if (StockpileService.INSTANCE.contentsNear(helper.getLevel(), at, 4).containsKey(COBBLE)) {
                helper.fail("An untamed animal's packs were read");
                return;
            }
            helper.succeed();
        });
    }
}
