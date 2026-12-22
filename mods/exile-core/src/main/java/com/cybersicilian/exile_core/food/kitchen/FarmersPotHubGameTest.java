package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.fd.FarmersPot;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The kitchen hub running Farmer's Delight's own cooking-pot recipes (#3132): an FD pot recipe picked at the Cook's
 * Table is carried into a heated {@code farmersdelight:cooking_pot} (ingredients into top, bowl into side), cooks on
 * FD's own clock while showing as a Jobs row with the pot's time left, and comes back to the table. Skipped cleanly
 * when Farmer's Delight is not loaded (run with {@code -PwithFarmersDelight}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FarmersPotHubGameTest {
    private static final BlockPos TABLE = new BlockPos(1, 2, 1), POT = new BlockPos(0, 2, 1), IN = new BlockPos(2, 2, 1);
    private static final ResourceLocation BEEF_STEW_RECIPE = ResourceLocation.fromNamespaceAndPath("farmersdelight", "cooking/beef_stew");
    private static final ResourceLocation BEEF_STEW_ITEM = ResourceLocation.fromNamespaceAndPath("farmersdelight", "beef_stew");

    private FarmersPotHubGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void kitchenHubRunsFarmersDelightPotRecipe(GameTestHelper helper) {
        if (!FarmersPot.loaded()) {
            helper.succeed();
            return;
        }
        helper.setBlock(TABLE, ExileFood.COOKS_TABLE.get().defaultBlockState());
        helper.setBlock(POT.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        helper.setBlock(POT, BuiltInRegistries.BLOCK.get(FarmersPot.BLOCK_ID).defaultBlockState());
        helper.setBlock(IN, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        WorkCrateBlockEntity in = (WorkCrateBlockEntity) helper.getBlockEntity(IN);
        in.setItem(0, new ItemStack(Items.BEEF, 1));
        in.setItem(1, new ItemStack(Items.CARROT, 1));
        in.setItem(2, new ItemStack(Items.POTATO, 1));
        in.setItem(3, new ItemStack(Items.BOWL, 1));

        CooksTableBlockEntity table = (CooksTableBlockEntity) helper.getBlockEntity(TABLE);
        Optional<FarmersPot.PotRecipe> stew = FarmersPot.lookup(helper.getLevel(), BEEF_STEW_RECIPE);
        helper.assertTrue(stew.isPresent(), "farmersdelight:cooking/beef_stew resolves through FarmersPot");

        Item stewItem = BuiltInRegistries.ITEM.get(BEEF_STEW_ITEM);
        MachinePanel.Recipe panelRecipes = new KitchenPanel(table).recipe();
        helper.assertTrue(panelRecipes.queue().stream().anyMatch(s -> s.is(stewItem)),
                "KitchenPanel Recipe band lists stocked FD pot recipe beef_stew");

        Worker cook = Worker.mob(helper.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 2, 3)),
                skill -> skill == Skill.COOKING ? 10 : 1, stack -> stack);
        WorkshopRecipes.Recipe order = stew.get().recipe();
        helper.assertTrue(table.start(cook, order), "Cook's Table starts the FD pot order");
        List<MachinePanel.Job> jobs = new KitchenPanel(table).jobs();
        helper.assertTrue(jobs.size() == 1 && jobs.getFirst().product().is(stewItem),
                "Jobs band shows one row for beef_stew");
        helper.assertTrue(jobs.getFirst().chips().stream().anyMatch(c -> c.kind() == ProcessJob.Kind.WORK && !c.figure().isEmpty()),
                "Jobs row shows the pot work chip with time left");

        BlockPos pot = helper.absolutePos(POT);
        int[] beforeCooling = {0};
        helper.startSequence()
                .thenWaitUntil(() -> {
                    FarmersPot.PotClock clock = FarmersPot.clock(helper.getLevel(), pot);
                    helper.assertTrue(clock.cookTime() >= 30, "waiting for the pot's own clock to advance");
                })
                .thenExecute(() -> {
                    IItemHandler slots = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pot, Direction.UP);
                    helper.assertTrue(slots != null, "pot exposes its inventory");
                    helper.assertTrue(slots.getStackInSlot(0).is(Items.BEEF)
                                    && slots.getStackInSlot(1).is(Items.CARROT)
                                    && slots.getStackInSlot(2).is(Items.POTATO),
                            "courier placed each ingredient in a pot ingredient slot");
                    helper.assertTrue(slots.getStackInSlot(7).is(Items.BOWL), "courier placed the bowl in the container slot");
                    helper.assertTrue(!FarmersPot.clock(helper.getLevel(), pot).outputReady(), "ingredients are not finished output");
                    assertClock(helper, table, pot);
                    beforeCooling[0] = FarmersPot.clock(helper.getLevel(), pot).cookTime();
                    helper.setBlock(POT.below(), Blocks.AIR);
                })
                .thenExecuteAfter(10, () -> {
                    FarmersPot.PotClock clock = FarmersPot.clock(helper.getLevel(), pot);
                    helper.assertTrue(!clock.heated() && clock.cookTime() < beforeCooling[0],
                            "without heat FD cools its cooking progress instead of cooking");
                    helper.assertTrue("cold".equals(table.dishes().getFirst().job.stopped()), "job reports the cold pot");
                    assertClock(helper, table, pot);
                    helper.setBlock(POT.below(), Blocks.MAGMA_BLOCK);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(table.ready().is(stewItem), "beef stew cooked and returned to the table");
                    helper.assertTrue(FarmersPot.isEmpty(helper.getLevel(), pot), "courier left the pot empty");
                })
                .thenSucceed();
    }

    private static void assertClock(GameTestHelper helper, CooksTableBlockEntity table, BlockPos pot) {
        Dish dish = table.dishes().getFirst();
        int actual = FarmersPot.clock(helper.getLevel(), pot).ticksLeft(dish.cookTotal());
        helper.assertTrue(Math.abs(dish.cookLeft() - actual) <= 2, "job follows the pot's own clock");
        MachinePanel.Chip chip = new KitchenPanel(table).jobs().getFirst().chips().stream()
                .filter(c -> c.kind() == ProcessJob.Kind.WORK).findFirst().orElseThrow();
        helper.assertTrue(chip.figure().equals(HubBoard.figure(dish.cookLeft())), "Jobs row shows the pot's time left");
    }
}
