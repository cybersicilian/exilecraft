package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.registry.TinkersItems;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * The craft kit (#2333, docs/progression/processing-ladders.md § The craft tools): each tool sits in its
 * {@code #exile_core:tools/<verb>} tag, so the surfaces that read the tag (the bench vise's file, the mason table's
 * chisel) take it, and its parts laid on the assembly bench offer it as a plan. Several tools share a part set; the
 * bench turns between them, so the test asks only that the tool is among the plans.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class CraftToolsGameTest {
    private static final List<String> BLADE_BINDING_HANDLE = List.of("tconstruct:small_blade", "tconstruct:tool_binding", "tconstruct:tool_handle");

    /** Tool, its verb tag, and the parts it is built from. */
    private record Kit(Supplier<? extends Item> tool, String tag, List<String> parts) {
    }

    private static final Map<String, Kit> KIT = Map.of(
            "file", new Kit(TinkersItems.FILE, "tools/files", BLADE_BINDING_HANDLE),
            "wire_cutters", new Kit(TinkersItems.WIRE_CUTTERS, "tools/wire_cutters", BLADE_BINDING_HANDLE),
            "chisel", new Kit(TinkersItems.CHISEL, "tools/chisels", BLADE_BINDING_HANDLE),
            "screwdriver", new Kit(TinkersItems.SCREWDRIVER, "tools/screwdrivers", BLADE_BINDING_HANDLE),
            "soft_mallet", new Kit(TinkersItems.SOFT_MALLET, "tools/soft_mallets", List.of("tconstruct:hammer_head", "tconstruct:tool_handle")),
            "saw", new Kit(TinkersItems.SAW, "tools/saws", List.of("tconstruct:small_blade", "tconstruct:tool_handle")));

    private CraftToolsGameTest() {
    }

    @GameTest(template = "empty")
    public static void everyCraftToolCarriesItsVerbAndBuildsOnTheBench(GameTestHelper helper) {
        TagKey<Item> anyTool = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "tools"));
        for (Map.Entry<String, Kit> e : KIT.entrySet()) {
            Kit kit = e.getValue();
            Item tool = kit.tool().get();
            TagKey<Item> verb = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", kit.tag()));
            ItemStack stack = new ItemStack(tool);
            helper.assertTrue(stack.is(verb), e.getKey() + " is in #exile_core:" + kit.tag());
            helper.assertTrue(stack.is(anyTool), e.getKey() + " is in #exile_core:tools");
            List<ItemStack> laid = kit.parts().stream().map(id -> part(id, "tconstruct:iron")).toList();
            boolean offered = ToolPlans.plans(helper.getLevel(), laid).stream().anyMatch(p -> p.output() == tool);
            helper.assertTrue(offered, e.getKey() + "'s parts offer it on the bench");
        }
        helper.succeed();
    }

    private static ItemStack part(String id, String material) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        return ((IMaterialItem) item).withMaterial(MaterialVariantId.parse(material));
    }
}
