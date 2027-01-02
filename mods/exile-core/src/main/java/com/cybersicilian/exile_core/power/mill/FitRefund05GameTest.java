package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRefund05GameTest {
    private FitRefund05GameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="fit_refund_05")
    public static void basinMemberRefundsOnceAndClearsStock(GameTestHelper h) {
        h.assertTrue(FormGameTest.placeable(MillstoneBasin.ID), "missing basin provider");
        var frame = FormGameTest.build(h, MillstoneBasin.ID, FormGameTest.hammer());
        var member = frame.placed().entrySet().stream()
                .filter(e -> !e.getKey().equals(frame.controller()) && e.getValue().is(Blocks.STRIPPED_SPRUCE_LOG))
                .findFirst().orElseThrow().getKey();
        h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "basin did not form");
        h.assertBlockPresent(FormRegistry.PART.get(), member);
        var master = (FormedMasterBlockEntity) h.getBlockEntity(frame.controller());
        h.assertTrue(master != null && master.definition().equals(MillstoneBasin.ID), "wrong master");
        var port = MillstoneBasin.INSTANCE.ports(master).face("hopper");
        h.assertTrue(port != null && port.insertItem(0, new ItemStack(Items.COBBLESTONE, 1), false).isEmpty(), "feed rejected");
        h.assertTrue(MillstoneBasin.stock(master).total() == 1, "feed was not stocked");
        var level = h.getLevel();
        var area = new AABB(h.absolutePos(frame.controller())).inflate(16);
        h.assertTrue(count(level.getEntitiesOfClass(ItemEntity.class, area), Items.STRIPPED_SPRUCE_LOG) == 0, "preexisting refund");
        h.assertTrue(level.destroyBlock(h.absolutePos(member), true), "member was not broken");
        h.assertBlockNotPresent(FormRegistry.MASTER.get(), frame.controller());
        h.assertTrue(count(level.getEntitiesOfClass(ItemEntity.class, area), Items.STRIPPED_SPRUCE_LOG) == 1, "expected exactly one member item");
        h.assertTrue(count(level.getEntitiesOfClass(ItemEntity.class, area), Items.COBBLESTONE) == 1, "stock was not returned exactly once");
        h.assertTrue(MillstoneBasin.stock(master).total() == 0 && master.data().getByte("grist_kind") == 0, "stock state survived recovery");
        h.assertFalse(level.destroyBlock(h.absolutePos(member), true), "duplicate break found a member");
        h.assertTrue(count(level.getEntitiesOfClass(ItemEntity.class, area), Items.STRIPPED_SPRUCE_LOG) == 1, "duplicate member refund");
        h.assertTrue(count(level.getEntitiesOfClass(ItemEntity.class, area), Items.COBBLESTONE) == 1, "duplicate stock refund");
        h.succeed();
    }

    private static int count(java.util.List<ItemEntity> entities, net.minecraft.world.item.Item item) {
        return entities.stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }
}
