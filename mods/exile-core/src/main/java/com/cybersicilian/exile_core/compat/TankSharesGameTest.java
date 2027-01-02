package com.cybersicilian.exile_core.compat;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #2861: a Create tank two blocks tall holding one and a half blocks of water. Breaking either block drops a tank
 * carrying the half block that no longer fits, the other block keeps its full block, and placing the item gives the
 * half back. Broken three ways: {@code destroyBlock} (loot before the split), the controller itself, and a survival
 * player (the split runs before the loot, so the share is read at the break event). Registered by {@link CreateCompat}.
 */
@PrefixGameTestTemplate(false)
public final class TankSharesGameTest {
    private static final String BATCH = "exile_tank_shares";
    private static final BlockPos LOW = new BlockPos(1, 1, 1), HIGH = LOW.above(), AGAIN = new BlockPos(3, 1, 1);

    private TankSharesGameTest() {}

    private static Block tank() {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "fluid_tank"));
    }

    private static int perBlock() { return FluidTankBlockEntity.getCapacityMultiplier(); }

    /** Two stacked tanks, joined, filled with a block and a half of water; then {@code check}. */
    private static void filled(GameTestHelper h, Runnable check) {
        filled(h,tank(),check);
    }

    private static void filled(GameTestHelper h, Block stock, Runnable check) {
        h.setBlock(LOW, stock);
        h.setBlock(HIGH, stock);
        h.runAfterDelay(5, () -> {
            FluidTankBlockEntity low = h.getBlockEntity(LOW);
            FluidTankBlockEntity controller = low.getControllerBE();
            h.assertTrue(controller != null && controller.getHeight() == 2, "the two tanks join into one");
            int want = perBlock() + perBlock() / 2;
            int put = controller.getTankInventory().fill(new FluidStack(Fluids.WATER, want), IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(put == want, "the tank takes " + want + " mB (took " + put + ")");
            check.run();
        });
    }

    /** The one tank item dropped at {@code broken}, carrying half a block of water, and what stays in {@code kept}. */
    private static ItemStack checkSplit(GameTestHelper h, BlockPos broken, BlockPos kept) {
        BlockPos abs = h.absolutePos(broken);
        List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2));
        h.assertTrue(drops.size() == 1, "one drop, the tank (got " + drops.size() + ")");
        ItemStack item = drops.get(0).getItem().copy();
        drops.get(0).discard();
        h.assertTrue(item.is(h.getBlockState(kept).getBlock().asItem()), "the drop is a tank");
        CustomData data = item.get(DataComponents.BLOCK_ENTITY_DATA);
        h.assertTrue(data != null && data.copyTag().contains("TankContent"), "it carries its share");
        FluidStack carried = new FluidTank(Integer.MAX_VALUE)
                .readFromNBT(h.getLevel().registryAccess(), data.copyTag().getCompound("TankContent")).getFluid();
        h.assertTrue(carried.is(Fluids.WATER) && carried.getAmount() == perBlock() / 2,
                "the item holds the half block that no longer fits (holds " + carried.getAmount() + ")");
        FluidTankBlockEntity rest = h.getBlockEntity(kept);
        FluidTankBlockEntity restController = rest.getControllerBE();
        int stays = restController == null ? 0 : restController.getTankInventory().getFluidAmount();
        h.assertTrue(stays == perBlock(), "the other block keeps a full block (keeps " + stays + ")");
        return item;
    }

    /** Breaking the top block drops its share; placing the item gives it back. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void aBrokenTankBlockCarriesItsShare(GameTestHelper h) {
        filled(h, () -> {
            h.getLevel().destroyBlock(h.absolutePos(HIGH), true);
            ItemStack item = checkSplit(h, HIGH, LOW);
            h.setBlock(AGAIN, tank());
            h.assertTrue(BlockItem.updateCustomBlockEntityTag(h.getLevel(), null, h.absolutePos(AGAIN), item), "placing loads it");
            FluidTankBlockEntity placed = h.getBlockEntity(AGAIN);
            int back = placed.getTankInventory().getFluidAmount();
            h.assertTrue(back == perBlock() / 2, "the placed tank holds the half block (holds " + back + ")");
            h.succeed();
        });
    }

    /** Breaking the controller, which holds all the fluid, takes the same share; the top block keeps the rest. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void aBrokenTankControllerCarriesItsShare(GameTestHelper h) {
        filled(h, () -> {
            h.getLevel().destroyBlock(h.absolutePos(LOW), true);
            checkSplit(h, LOW, HIGH);
            h.succeed();
        });
    }

    /** A survival player's break splits the tank before the loot runs; the share read at the break still rides. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void aTankBrokenByAPlayerCarriesItsShare(GameTestHelper h) {
        filled(h, () -> {
            FakePlayer player = FakePlayerFactory.getMinecraft(h.getLevel());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            boolean broke = player.gameMode.destroyBlock(h.absolutePos(HIGH));
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            h.assertTrue(broke, "the player breaks the top block");
            checkSplit(h, HIGH, LOW);
            h.succeed();
        });
    }

    private static void encased(GameTestHelper h,String material,boolean breakController) {
        var id=ResourceLocation.parse("createcasing:"+material+"_fluid_tank");
        var stock=BuiltInRegistries.BLOCK.getOptional(id).orElseThrow();
        filled(h,stock,()->{
            var target=breakController?LOW:HIGH;
            h.getLevel().destroyBlock(h.absolutePos(target),true);
            var item=checkSplit(h,target,breakController?HIGH:LOW);
            h.setBlock(AGAIN,stock);
            h.assertTrue(BlockItem.updateCustomBlockEntityTag(h.getLevel(),null,h.absolutePos(AGAIN),item),
                    "restore "+id);
            FluidTankBlockEntity placed=h.getBlockEntity(AGAIN);
            h.assertTrue(placed.getTankInventory().getFluidAmount()==perBlock()/2,"wrong isolated share "+id);
            h.succeed();
        });
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch=BATCH)
    public static void zincTankShare(GameTestHelper h) { encased(h,"zinc",false); }
    @GameTest(template="empty",templateNamespace="exile_core",batch=BATCH)
    public static void brassTankShare(GameTestHelper h) { encased(h,"brass",true); }
    @GameTest(template="empty",templateNamespace="exile_core",batch=BATCH)
    public static void andesiteTankShare(GameTestHelper h) { encased(h,"andesite",false); }
}
