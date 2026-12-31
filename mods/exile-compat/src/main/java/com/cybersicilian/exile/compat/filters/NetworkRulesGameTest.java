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
    public static void filterReadouts(GameTestHelper h) {
        var iron = AEItemKey.of(Items.IRON_INGOT);
        var gold = AEItemKey.of(Items.GOLD_INGOT);
        var copper = AEItemKey.of(Items.COPPER_INGOT);
        for (var tier : List.of("create:filter", "create:package_filter")) {
            var sample = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(tier)));
            FilterMode.ITEMS.select(sample);
            sample.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(
                    new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT))));
            var rule = AEItemKey.of(sample);
            var stock = new KeyCounter();
            stock.add(iron, 3);
            stock.add(gold, 5);
            stock.add(copper, 19);
            stock.add(rule, 1);
            h.assertTrue(NetworkRules.reading(stock, rule).get(rule) == 8, "sum all matching stacks");
            h.assertTrue(NetworkRules.reading(stock, iron) == stock && stock.get(rule) == 1, "preserve stock");
            var bus = new BusSample();
            bus.set(sample);
            sample.set(AllDataComponents.FILTER_ITEMS_BLACKLIST, true);
            var tag = new net.minecraft.nbt.CompoundTag();
            bus.save(tag, h.getLevel().registryAccess());
            var reloaded = new BusSample();
            reloaded.load(tag, h.getLevel().registryAccess());
            var partition = reloaded.partition();
            h.assertTrue(partition.isListed(iron) && partition.isListed(gold)
                    && !partition.isListed(copper) && !partition.isListed(rule), "independent bus copy after reload");
            reloaded.set(sample);
            h.assertTrue(!reloaded.partition().isListed(iron) && reloaded.partition().isListed(copper), "refresh on edit");
            h.assertTrue(!reloaded.partition().isListed(AEItemKey.of(sample)), "a deny rule never selects itself");
            reloaded.set(ItemStack.EMPTY);
            h.assertTrue(!reloaded.active() && reloaded.partition() == null, "clear restores expression");
            stock.add(iron, Long.MAX_VALUE - 3);
            h.assertTrue(NetworkRules.total(stock, rule) == Long.MAX_VALUE, "readout never wraps");
        }
        h.succeed();
    }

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
