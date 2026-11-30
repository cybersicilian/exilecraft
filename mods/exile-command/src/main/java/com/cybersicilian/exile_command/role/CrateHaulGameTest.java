package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Haulers and Work Crates (docs/station-work.md, #691): a hauler carries what an out crate holds into the town's
 * stores, and tops up an in crate to a stack of its lid sample from them. The hauler is a farmer (farmers haul) with
 * no home, so the stores it uses are the ones round the town's centre.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CrateHaulGameTest {
    private static final BlockPos CENTER = new BlockPos(6, 1, 6), STORES = new BlockPos(6, 1, 4), CRATE = new BlockPos(9, 1, 9);

    private CrateHaulGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    /** A stone field, a town round its centre, a barrel of stores and a farmer to haul. */
    private static BarrelBlockEntity town(GameTestHelper h, String name, ItemStack stock) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
        SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), h.absolutePos(CENTER), name);
        h.setBlock(STORES, Blocks.BARREL);
        BarrelBlockEntity barrel = (BarrelBlockEntity) h.getBlockEntity(STORES);
        if (!stock.isEmpty()) barrel.setItem(0, stock);
        h.spawn(townsperson(), new BlockPos(3, 1, 3)).setOutfit("farmer");
        return barrel;
    }

    private static WorkCrateBlockEntity crate(GameTestHelper h, WorkMark mark) {
        h.setBlock(CRATE, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, mark));
        return (WorkCrateBlockEntity) h.getBlockEntity(CRATE);
    }

    private static int count(net.minecraft.world.Container c, Item item) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(item)) n += c.getItem(i).getCount();
        return n;
    }

    @GameTest(template = "field", timeoutTicks = 600)
    public static void aHaulerEmptiesAnOutCrateIntoTheStores(GameTestHelper h) {
        BarrelBlockEntity stores = town(h, "Bowlby", ItemStack.EMPTY);
        WorkCrateBlockEntity out = crate(h, WorkMark.OUT);
        out.worker().setStackInSlot(0, new ItemStack(Items.BOWL, 4));
        h.succeedWhen(() -> {
            h.assertTrue(count(stores, Items.BOWL) == 4, "the fired bowls should be in the stores, has " + count(stores, Items.BOWL));
            h.assertTrue(out.isEmpty(), "the out crate should be empty");
        });
    }

    @GameTest(template = "field", timeoutTicks = 600)
    public static void aHaulerStocksAnInCrateWithItsSample(GameTestHelper h) {
        BarrelBlockEntity stores = town(h, "Claypit", new ItemStack(Items.CLAY_BALL, 16));
        WorkCrateBlockEntity in = crate(h, WorkMark.IN);
        WorkCrateBlock.setSample(h.getLevel(), h.absolutePos(CRATE), new ItemStack(Items.CLAY_BALL));
        h.succeedWhen(() -> {
            h.assertTrue(count(in, Items.CLAY_BALL) == 16, "the in crate should hold the stores' 16 clay, has " + count(in, Items.CLAY_BALL));
            h.assertTrue(count(stores, Items.CLAY_BALL) == 0, "the stores should be out of clay");
        });
    }
}
