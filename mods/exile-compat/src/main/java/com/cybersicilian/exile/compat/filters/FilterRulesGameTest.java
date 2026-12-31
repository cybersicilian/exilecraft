package com.cybersicilian.exile.compat.filters;

import com.cybersicilian.exile.compat.ExileCompat;
import com.hollingsworth.arsnouveau.common.items.ItemScroll.SortPref;
import com.hollingsworth.arsnouveau.common.items.data.ItemScrollData;
import com.hollingsworth.arsnouveau.common.items.itemscrolls.MimicItemScroll;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.logistics.item.filter.attribute.ItemAttribute.ItemAttributeEntry;
import com.simibubi.create.content.logistics.item.filter.attribute.attributes.InTagAttribute;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class FilterRulesGameTest {
    private FilterRulesGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID)
    public static void portableRules(GameTestHelper h) {
        var log = new ItemStack(Items.OAK_LOG);
        var iron = new ItemStack(Items.IRON_INGOT);
        var list = item("create:filter");
        h.assertTrue(!ItemRules.configured(list), "a blank sample has no rule");
        list.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(iron)));
        var named = iron.copy();
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Lot 2"));
        h.assertTrue(ItemRules.matches(list, named), "ignore components by default");
        list.set(AllDataComponents.FILTER_ITEMS_RESPECT_NBT, true);
        h.assertTrue(!ItemRules.matches(list, named), "respect components when checked");
        var attribute = item("create:attribute_filter");
        attribute.set(AllDataComponents.ATTRIBUTE_FILTER_MATCHED_ATTRIBUTES,
                List.of(new ItemAttributeEntry(new InTagAttribute(ItemTags.LOGS), false)));
        h.assertTrue(ItemRules.matches(attribute, log) && !ItemRules.matches(attribute, iron), "tag membership");
        var address = item("create:package_filter");
        address.set(AllDataComponents.PACKAGE_ADDRESS, "Mill");
        var parcel = item("create:cardboard_package_10x8");
        parcel.set(AllDataComponents.PACKAGE_ADDRESS, "Mill");
        h.assertTrue(ItemRules.matches(address, parcel) && !ItemRules.matches(address, log), "only addressed packages");
        parcel.set(AllDataComponents.PACKAGE_ADDRESS, "Dock");
        h.assertTrue(!ItemRules.matches(address, parcel), "different destination");
        var scroll = item("ars_nouveau:deny_scroll");
        scroll.set(DataComponentRegistry.ITEM_SCROLL_DATA.get(), new ItemScrollData(List.of(attribute, iron)));
        var wrapper = FilterItemStack.of(scroll);
        h.assertTrue(!wrapper.isFilterItem(), "a ghost scroll must never drop a second copy");
        h.assertTrue(!wrapper.test(h.getLevel(), log) && !wrapper.test(h.getLevel(), named)
                && wrapper.test(h.getLevel(), parcel), "deny a trait alongside an ordinary example");
        var allow = ScrollRules.asScroll(list);
        h.assertTrue(ItemRules.matches(allow, iron) && !ItemRules.matches(allow, named), "Starbuncle retains strictness");
        FilterMode.MIMIC.select(address);
        var mimic = ScrollRules.asScroll(address);
        var destination = new net.neoforged.neoforge.items.ItemStackHandler(1);
        destination.setStackInSlot(0, log);
        h.assertTrue(mimic.getItem() instanceof MimicItemScroll, "Ars receives its live destination rule");
        var live = (MimicItemScroll) mimic.getItem();
        h.assertTrue(live.getSortPref(log, mimic, destination) == SortPref.HIGHEST, "destination has logs");
        destination.setStackInSlot(0, iron);
        h.assertTrue(live.getSortPref(log, mimic, destination) == SortPref.INVALID
                && live.getSortPref(iron, mimic, destination) == SortPref.HIGHEST, "Mimic follows changes");
        for (String tier : List.of("create:filter", "create:package_filter")) {
            var sample = item(tier);
            FilterMode.TRAITS.select(sample);
            sample.set(AllDataComponents.ATTRIBUTE_FILTER_MATCHED_ATTRIBUTES,
                    List.of(new ItemAttributeEntry(new InTagAttribute(ItemTags.LOGS), false)));
            var jar = ScrollRules.asScroll(sample);
            var ignore = ScrollRules.asExclusion(sample);
            h.assertTrue(ItemRules.matches(jar, log) && !ItemRules.matches(jar, iron), "allay collects logs");
            h.assertTrue(!ItemRules.matches(ignore, log) && ItemRules.matches(ignore, iron), "ignore logs once");
            h.assertTrue(FilterMode.of(sample) == FilterMode.TRAITS, "teaching keeps the original");
        }
        var nested = item("create:filter");
        nested.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(scroll)));
        var saved = nested.save(h.getLevel().registryAccess());
        var reloaded = ItemStack.parseOptional(h.getLevel().registryAccess(), (net.minecraft.nbt.CompoundTag) saved);
        h.assertTrue(ItemRules.matches(reloaded, parcel) && !ItemRules.matches(reloaded, log), "nested rule reload");
        h.succeed();
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }
}
