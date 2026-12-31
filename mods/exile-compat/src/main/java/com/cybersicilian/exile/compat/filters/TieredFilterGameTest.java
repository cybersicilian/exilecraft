package com.cybersicilian.exile.compat.filters;

import com.cybersicilian.exile.compat.ExileCompat;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.filter.AttributeFilterMenu;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.filter.FilterMenu;
import com.simibubi.create.content.logistics.filter.PackageFilterMenu;
import com.simibubi.create.content.logistics.item.filter.attribute.ItemAttribute.ItemAttributeEntry;
import com.simibubi.create.content.logistics.item.filter.attribute.attributes.InTagAttribute;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class TieredFilterGameTest {
    private TieredFilterGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID)
    public static void filterTiers(GameTestHelper h) {
        var basic = item("filter");
        var routing = item("package_filter");
        h.assertTrue(FilterMode.of(basic) == FilterMode.ITEMS && FilterMode.of(routing) == FilterMode.ADDRESS,
                "existing stacks keep their modes");
        for (var advanced : List.of(FilterMode.ADDRESS, FilterMode.MIMIC)) {
            h.assertTrue(!advanced.select(basic) && FilterMode.forButton(basic, advanced.button) == null,
                    "basic tier refused " + advanced);
        }
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var iron = new ItemStack(Items.IRON_INGOT);
        var log = new ItemStack(Items.OAK_LOG);
        for (ItemStack stack : List.of(basic, routing)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var provider = (FilterItem) stack.getItem();
            stack.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(iron)));
            stack.set(AllDataComponents.FILTER_ITEMS_BLACKLIST, true);
            FilterMode.TRAITS.select(stack);
            h.assertTrue(!ItemRules.configured(stack), "saved list cannot activate blank traits");
            stack.set(AllDataComponents.ATTRIBUTE_FILTER_MATCHED_ATTRIBUTES,
                    List.of(new ItemAttributeEntry(new InTagAttribute(ItemTags.LOGS), false)));
            h.assertTrue(provider.canCopyFromItem(stack) && !provider.canCopyToItem(stack), "copy active traits");
            var traits = provider.createMenu(1, player.getInventory(), player);
            h.assertTrue(traits instanceof AttributeFilterMenu, "trait editor");
            traits.removed(player);
            var rule = ItemRules.compile(stack);
            h.assertTrue(rule.item().is(provider) && rule.isFilterItem(), "retains tier on removal");
            var saved = rule.serializeNBT(h.getLevel().registryAccess());
            var copy = ItemStack.parseOptional(h.getLevel().registryAccess(), saved);
            h.assertTrue(FilterMode.of(copy) == FilterMode.TRAITS && ItemRules.matches(copy, log)
                    && !ItemRules.matches(copy, new ItemStack(Items.STICK)), "active traits after reload");
            FilterMode.ITEMS.select(stack);
            var items = provider.createMenu(2, player.getInventory(), player);
            h.assertTrue(items instanceof FilterMenu, "list editor");
            items.removed(player);
            h.assertTrue(!ItemRules.matches(stack, iron) && ItemRules.matches(stack, new ItemStack(Items.STICK)),
                    "list still denies iron");
        }
        FilterMode.ADDRESS.select(routing);
        h.assertTrue(!((FilterItem) routing.getItem()).canCopyToItem(routing), "protect inactive tabs");
        routing.set(AllDataComponents.PACKAGE_ADDRESS, "Mill");
        var menu = ((FilterItem) routing.getItem()).createMenu(3, player.getInventory(), player);
        h.assertTrue(menu instanceof PackageFilterMenu, "address editor");
        menu.removed(player);
        var parcel = item("cardboard_package_10x8");
        parcel.set(AllDataComponents.PACKAGE_ADDRESS, "Mill");
        h.assertTrue(ItemRules.matches(routing, parcel) && !ItemRules.matches(routing, log), "address only");
        FilterMode.MIMIC.select(routing);
        h.assertTrue(routing.has(AllDataComponents.FILTER_ITEMS) && ItemRules.matches(routing, log)
                && !ItemRules.matches(routing, iron), "address editor preserved the fallback list");
        h.succeed();
    }

    private static ItemStack item(String name) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", name)));
    }
}
