package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.TinkersModifiers;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The Apotheosis bridge (#146): an Apotheosis rarity on a Tinkers tool becomes the rarity modifier with its extra
 * slots, a changed rarity swaps the modifier, and the Tinkers socket modifier becomes Apotheosis sockets.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class BridgeGameTest {
    private static final ModifierId RARE = new ModifierId(ExileTinkers.id("rarity_rare"));
    private static final ModifierId EPIC = new ModifierId(ExileTinkers.id("rarity_epic"));

    private BridgeGameTest() {
    }

    @GameTest(template = "empty")
    public static void rarityBecomesItsModifierAndSlots(GameTestHelper helper) {
        ItemStack stack = pickaxe(helper);
        int upgrades = ToolStack.from(stack).getFreeSlots(SlotType.UPGRADE);
        helper.assertTrue(!ApothBridge.sync(stack), "a plain tool needs no sync");

        AffixHelper.setRarity(stack, rarity(helper, "rare"));
        helper.assertTrue(ApothBridge.sync(stack), "a rare tool syncs");
        ToolStack tool = ToolStack.from(stack);
        helper.assertTrue(tool.getModifierLevel(RARE) == 1, "the rare modifier is on the tool");
        helper.assertTrue(tool.getFreeSlots(SlotType.UPGRADE) == upgrades + 1, "rare gives one more upgrade slot");
        helper.assertTrue(!ApothBridge.sync(stack), "a second sync changes nothing");

        AffixHelper.setRarity(stack, rarity(helper, "epic"));
        helper.assertTrue(ApothBridge.sync(stack), "a reforged tool syncs again");
        tool = ToolStack.from(stack);
        helper.assertTrue(tool.getModifierLevel(EPIC) == 1 && tool.getModifierLevel(RARE) == 0,
                "the epic modifier replaces the rare one");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void socketModifierBecomesSockets(GameTestHelper helper) {
        ItemStack stack = pickaxe(helper);
        helper.assertTrue(SocketHelper.getSockets(stack) == 0, "no sockets to begin with");
        ToolStack tool = ToolStack.from(stack);
        tool.addModifier(TinkersModifiers.SOCKET, 2);
        tool.updateStack(stack);
        helper.assertTrue(ApothBridge.sync(stack), "a socketed tool syncs");
        helper.assertTrue(SocketHelper.getSockets(stack) == 2, "two sockets, got " + SocketHelper.getSockets(stack));
        SocketHelper.setSockets(stack, 3);
        helper.assertTrue(!ApothBridge.sync(stack) && SocketHelper.getSockets(stack) == 3,
                "sockets Apotheosis gave on its own are kept");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void categoriesCoverToolsPrefabsAndArtefacts(GameTestHelper helper) {
        assertCat(helper, ResourceLocation.fromNamespaceAndPath("tconstruct", "fishing_rod"), "breaker");
        assertCat(helper, ExileTinkers.id("sling"), "bow");
        assertCat(helper, ExileTinkers.id("saw"), "breaker");
        assertCat(helper, ExileTinkers.id("wand"), "melee_weapon");
        assertCat(helper, ExileTinkers.id("heavy_helmet"), "helmet");
        assertCat(helper, ExileTinkers.id("beachcomber_maul"), "melee_weapon");
        helper.succeed();
    }

    private static void assertCat(GameTestHelper helper, ResourceLocation itemId, String expected) {
        LootCategory got = BridgeTables.category(new ItemStack(BuiltInRegistries.ITEM.get(itemId)));
        LootCategory want = Apoth.BuiltInRegs.LOOT_CATEGORY.get(ResourceLocation.fromNamespaceAndPath("apotheosis", expected));
        helper.assertTrue(got == want && got != null, itemId + " should resolve to apotheosis:" + expected + ", got " + got);
    }

    private static LootRarity rarity(GameTestHelper helper, String name) {
        LootRarity rarity = RarityRegistry.INSTANCE.getValue(ResourceLocation.fromNamespaceAndPath("apotheosis", name));
        helper.assertTrue(rarity != null, "Apotheosis has the " + name + " rarity");
        return rarity;
    }

    private static ItemStack pickaxe(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("tconstruct", "pickaxe");
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, "Tinkers' pickaxe");
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) BuiltInRegistries.ITEM.get(id),
                new MaterialNBT(List.of(variant("tconstruct:iron"), variant("tconstruct:wood"),
                        variant("tconstruct:string"))));
    }

    private static MaterialVariant variant(String id) {
        return MaterialVariant.of(MaterialVariantId.parse(id));
    }
}
