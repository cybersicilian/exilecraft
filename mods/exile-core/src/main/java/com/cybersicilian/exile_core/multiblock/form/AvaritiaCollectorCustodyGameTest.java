package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises native collector inventory removal; does not operate a formed frame. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AvaritiaCollectorCustodyGameTest {
    private AvaritiaCollectorCustodyGameTest() {}

    @GameTest(template="empty", batch="equipment_readout")
    public static void collectorRemovalReturnsInventory(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        var around = new AABB(pos).inflate(2);
        for (String name : new String[]{"neutron_collector", "dense_neutron_collector",
                "denser_neutron_collector", "densest_neutron_collector"}) {
            level.getEntitiesOfClass(ItemEntity.class, around).stream()
                    .filter(e -> e.getItem().is(Items.DIAMOND)).forEach(ItemEntity::discard);
            var id = ResourceLocation.fromNamespaceAndPath("avaritia", name);
            var block = BuiltInRegistries.BLOCK.get(id);
            h.assertTrue(!block.defaultBlockState().isAir(), "Missing " + name);
            level.setBlock(pos, block.defaultBlockState(), 3);
            var owner = level.getBlockEntity(pos);
            h.assertTrue(owner instanceof Container, "Missing collector container " + name);
            if (!(owner instanceof Container inventory)) return;
            h.assertTrue(inventory.getContainerSize() > 0, "Missing inventory " + name);
            inventory.setItem(0, new ItemStack(Items.DIAMOND, 7));
            h.assertTrue(inventory.getItem(0).getCount() == 7, "Seed failed " + name);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            int returned = level.getEntitiesOfClass(ItemEntity.class, around).stream()
                    .map(ItemEntity::getItem).filter(s -> s.is(Items.DIAMOND))
                    .mapToInt(ItemStack::getCount).sum();
            h.assertTrue(returned == 7, "Wrong returned inventory for " + name + ": " + returned);
            h.assertTrue(level.getBlockEntity(pos) == null, "Owner survived removal " + name);
        }
        h.succeed();
    }
}
