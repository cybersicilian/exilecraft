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
 * #2860: a smeltery or foundry controller broken with molten metal in it drops itself, once, carrying the metal
 * (Exile Core's keep-state table), and placing it again restores the tank without a structure around it. What sat in
 * its melting slots spills into the world, once: Tinkers drops a controller's slots when it is removed, so the item
 * never carries a second copy of them (the keep-state rule for contents that spill). The test first expected the slots
 * to ride the item too; on its first run (2026-12-14) that made two drops, the controller still holding the ore and
 * the ore.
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
        String got = drops.stream().map(d -> d.getItem().toString()).toList().toString();
        List<ItemEntity> controllers = drops.stream().filter(d -> d.getItem().is(block.asItem())).toList();
        h.assertTrue(controllers.size() == 1 && controllers.get(0).getItem().getCount() == 1,
                "the controller drops itself, once (got " + got + ")");
        int ore = drops.stream().filter(d -> d.getItem().is(Items.RAW_IRON)).mapToInt(d -> d.getItem().getCount()).sum();
        h.assertTrue(ore == 1 && drops.size() == 2, "the raw iron in its slot spills, once, and nothing else (got " + got + ")");
        ItemStack item = controllers.get(0).getItem();
        CustomData data = item.get(DataComponents.BLOCK_ENTITY_DATA);
        h.assertTrue(data != null, "it carries its state");
        CompoundTag tag = data.copyTag();
        h.assertTrue(tag.contains("tank"), "the tank rides the item");
        h.assertFalse(tag.contains("inventory"), "the slots that spilled do not ride it too: " + tag);
        h.assertFalse(tag.contains("multiblock") || tag.contains("fuel"), "the old structure and fuel stay behind");
        drops.forEach(ItemEntity::discard);

        BlockPos again = new BlockPos(3, 1, 1);
        h.setBlock(again, block);
        h.assertTrue(BlockItem.updateCustomBlockEntityTag(h.getLevel(), null, h.absolutePos(again), item), "placing loads it");
        HeatingStructureBlockEntity placed = h.getBlockEntity(again);
        h.assertTrue(placed.getStructure() == null, "no structure around it");
        FluidStack held = placed.getTank().getFluidInTank(0);
        h.assertTrue(held.is(iron) && held.getAmount() == 1000, "the 1000 mB of molten iron is back");
        h.assertTrue(placed.getTank().getCapacity() == 4000, "with its old capacity until a new smeltery forms");
        for (int slot = 0; slot < placed.getMeltingInventory().getSlots(); slot++) {
            h.assertTrue(placed.getMeltingInventory().getStackInSlot(slot).isEmpty(), "no second copy of the ore comes back");
        }
        h.runAfterDelay(40, () -> {
            HeatingStructureBlockEntity later = h.getBlockEntity(again);
            h.assertTrue(later.getTank().getContained() == 1000, "a tick without a structure loses no metal");
            h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(again)).inflate(2)).isEmpty(), "and drops nothing");
            h.succeed();
        });
    }
}
