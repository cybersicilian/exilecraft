package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.smeltery.block.entity.controller.HeatingStructureBlockEntity;

/**
 * #2860: a smeltery or foundry controller broken with molten metal and items in it drops itself carrying them (Exile
 * Core's keep-state table), with nothing else spilled, and placing it again restores the tank and the melting slots
 * without a structure around it.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class SmelteryKeepsStateGameTest {
    private SmelteryKeepsStateGameTest() {}

    @GameTest(template = "empty")
    public static void aBrokenSmelteryControllerKeepsItsMetal(GameTestHelper h) {
        carries(h, "smeltery_controller");
    }

    @GameTest(template = "empty")
    public static void aBrokenFoundryControllerKeepsItsMetal(GameTestHelper h) {
        carries(h, "foundry_controller");
    }

    private static void carries(GameTestHelper h, String controller) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("tconstruct", controller));
        Fluid iron = BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("tconstruct", "molten_iron"));
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, block);
        HeatingStructureBlockEntity be = h.getBlockEntity(at);
        be.getTank().setCapacity(4000);
        h.assertTrue(be.getTank().fill(new FluidStack(iron, 1000), IFluidHandler.FluidAction.EXECUTE) == 1000, "the tank takes 1000 mB");
        be.getMeltingInventory().resize(3, s -> h.fail("nothing drops on growing"));
        be.getMeltingInventory().setStackInSlot(1, new ItemStack(Items.RAW_IRON));
        be.setChanged();

        BlockPos abs = h.absolutePos(at);
        h.getLevel().destroyBlock(abs, true);
        List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2));
        h.assertTrue(drops.size() == 1, "one drop, the controller (got " + drops.size() + ")");
        ItemStack item = drops.get(0).getItem();
        h.assertTrue(item.is(block.asItem()), "the drop is the controller");
        CustomData data = item.get(DataComponents.BLOCK_ENTITY_DATA);
        h.assertTrue(data != null, "it carries its state");
        CompoundTag tag = data.copyTag();
        h.assertTrue(tag.contains("tank") && tag.contains("inventory"), "tank and slots ride the item");
        h.assertFalse(tag.contains("multiblock") || tag.contains("fuel"), "the old structure and fuel stay behind");
        drops.get(0).discard();

        BlockPos again = new BlockPos(3, 1, 1);
        h.setBlock(again, block);
        h.assertTrue(BlockItem.updateCustomBlockEntityTag(h.getLevel(), null, h.absolutePos(again), item), "placing loads it");
        HeatingStructureBlockEntity placed = h.getBlockEntity(again);
        h.assertTrue(placed.getStructure() == null, "no structure around it");
        FluidStack held = placed.getTank().getFluidInTank(0);
        h.assertTrue(held.is(iron) && held.getAmount() == 1000, "the 1000 mB of molten iron is back");
        h.assertTrue(placed.getTank().getCapacity() == 4000, "with its old capacity until a new smeltery forms");
        h.assertTrue(placed.getMeltingInventory().getSlots() == 3, "the three melting slots are back");
        h.assertTrue(placed.getMeltingInventory().getStackInSlot(1).is(Items.RAW_IRON), "with the raw iron in its slot");
        h.runAfterDelay(40, () -> {
            HeatingStructureBlockEntity later = h.getBlockEntity(again);
            h.assertTrue(later.getTank().getContained() == 1000, "a tick without a structure loses no metal");
            h.assertTrue(later.getMeltingInventory().getStackInSlot(1).is(Items.RAW_IRON), "nor the item");
            h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(again)).inflate(2)).isEmpty(), "and drops nothing");
            h.succeed();
        });
    }
}
