package com.cybersicilian.exile.compat.filters;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import com.simibubi.create.AllDataComponents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class CrateFilterGameTest {
    private CrateFilterGameTest() {}

    @GameTest(template = "room7", templateNamespace = "exile_core")
    public static void lidRules(GameTestHelper h) {
        var level = h.getLevel();
        var pos = new BlockPos(2, 2, 2);
        var at = h.absolutePos(pos);
        h.setBlock(pos, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.OUT));
        var box = (WorkCrateBlockEntity) h.getBlockEntity(pos);
        var clay = new ItemStack(Items.CLAY_BALL);
        var coal = new ItemStack(Items.COAL);
        h.assertTrue(ExileServices.itemSelectors().compile(level, clay).isEmpty(), "ordinary sample stays literal");
        for (String tier : List.of("create:filter", "create:package_filter")) {
            var filter = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(tier)));
            FilterMode.ITEMS.select(filter);
            filter.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(clay)));
            WorkCrateBlock.setSample(level, at, filter);
            var rule = WorkCrates.selector(level, at).orElseThrow();
            h.assertTrue(rule.test(clay) && !rule.test(coal), "lid rule");
            h.assertTrue(box.canTakeItemThroughFace(0, clay, Direction.DOWN)
                    && !box.canTakeItemThroughFace(0, coal, Direction.DOWN), "sided transfer");
            h.assertTrue(WorkCrates.order(level, at.north()).isEmpty(), "never order the programmed filter");
            h.assertTrue(ItemStack.isSameItemSameComponents(WorkCrates.sample(level, at), filter), "lid retains tier");
        }
        h.succeed();
    }
}
