package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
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
public final class ManifoldCustodyGameTest {
    private ManifoldCustodyGameTest() {}

    @GameTest(template="empty", batch="manifold_custody")
    public static void passiveContainerAndUnsupportedOwners(GameTestHelper h) {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        for (String name : new String[]{"producer", "power_producer", "container", "consumer", "grid_interface"}) {
            var id = ResourceLocation.fromNamespaceAndPath("manifold", name);
            var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(), "Missing native registration " + id);
            world.setBlock(pos, state, 3);
            var owner = world.getBlockEntity(pos);
            h.assertTrue(owner != null, "Missing native owner " + id);
            if (name.equals("container")) {
                var items = world.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
                h.assertTrue(items != null && items.getSlots() == 27, "Missing container item edge");
                h.assertTrue(items.insertItem(0, new ItemStack(Items.COBBLESTONE, 1), false).isEmpty(), "Fixture insert failed");
                var before = items.getStackInSlot(0).copy();
                String reading = EquipmentInstruments.read(world, pos, Direction.UP, id, owner);
                h.assertTrue("Occupied slots 1/27".equals(reading), "Wrong native buffer observation");
                h.assertTrue(ItemStack.matches(before, items.getStackInSlot(0)), "Observation changed custody");
                h.assertTrue(EquipmentInstruments.read(world, pos, null, id, owner) == null, "Accepted absent side");
            } else {
                var before = owner.saveWithoutMetadata(world.registryAccess());
                h.assertTrue(EquipmentInstruments.read(world, pos, Direction.UP, id, owner) == null,
                        "Invented observation for " + id);
                h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Observation changed owner " + id);
            }
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            world.setBlock(pos, state, 3);
            h.assertTrue(EquipmentInstruments.read(world, pos, Direction.UP, id, owner) == null, "Accepted replaced owner " + id);
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        h.succeed();
    }
}
