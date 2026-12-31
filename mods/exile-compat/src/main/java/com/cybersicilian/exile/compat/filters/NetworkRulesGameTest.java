package com.cybersicilian.exile.compat.filters;

import appeng.api.config.FuzzyMode;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.util.prioritylist.FuzzyPriorityList;
import appeng.util.prioritylist.PrecisePriorityList;
import com.cybersicilian.exile.compat.ExileCompat;
import com.simibubi.create.AllDataComponents;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class NetworkRulesGameTest {
    private NetworkRulesGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID)
    public static void mixedPartitions(GameTestHelper h) {
        ItemStack list = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:filter")));
        list.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(new ItemStack(Items.IRON_INGOT))));
        var rule = AEItemKey.of(list);
        var keys = new KeyCounter();
        keys.add(rule, 8);
        keys.add(AEItemKey.of(Items.GOLD_INGOT), 4);
        var exact = new PrecisePriorityList(keys);
        var fuzzy = new FuzzyPriorityList(keys, FuzzyMode.IGNORE_ALL);
        for (var partition : List.<appeng.util.prioritylist.IPartitionList>of(exact, fuzzy)) {
            h.assertTrue(partition.isListed(AEItemKey.of(Items.IRON_INGOT)), "match by list");
            h.assertTrue(partition.isListed(AEItemKey.of(Items.GOLD_INGOT)), "retain literal");
            h.assertTrue(!partition.isListed(AEItemKey.of(Items.COPPER_INGOT)), "unlisted");
            h.assertTrue(!partition.isListed(rule), "a rule does not select itself");
        }
        h.assertTrue(NetworkRules.limit(NetworkRules.entries(keys), AEItemKey.of(Items.IRON_INGOT)) == 8,
                "preserve precise bus amount");
        h.assertTrue(ItemStack.isSameItemSameComponents(list, rule.getReadOnlyStack()), "preserve the saved key");
        h.succeed();
    }
}
