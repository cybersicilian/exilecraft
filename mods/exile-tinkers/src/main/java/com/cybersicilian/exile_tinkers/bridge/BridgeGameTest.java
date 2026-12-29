package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Temper;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.forge.Craft;
import com.cybersicilian.exile_tinkers.forge.Folds;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Forged;
import com.cybersicilian.exile_tinkers.forge.ForgedTools;
import com.cybersicilian.exile_tinkers.lapidary.GemCut;
import com.cybersicilian.exile_tinkers.modifier.TinkersModifiers;
import com.cybersicilian.exile_tinkers.prefab.Prefabs;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootController;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.SocketedGems;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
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
import slimeknights.tconstruct.library.tools.stat.ToolStats;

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
        for (Prefabs.Tool tool : Prefabs.TOOLS) {
            if (tool.kind() == Prefabs.Kind.BOW || tool.kind() == Prefabs.Kind.LENT_BOW) {
                assertCat(helper, ExileTinkers.id(tool.name()), "bow");
            }
        }
        assertCat(helper, ExileTinkers.id("solaris"), "melee_weapon");
        assertCat(helper, ExileTinkers.id("saw"), "breaker");
        assertCat(helper, ExileTinkers.id("wand"), "melee_weapon");
        assertCat(helper, ExileTinkers.id("heavy_helmet"), "helmet");
        assertCat(helper, ExileTinkers.id("beachcomber_maul"), "melee_weapon");
        helper.succeed();
    }

    /** One carried sword through hand work, affixing and setting. Keep older sockets readable. */
    @GameTest(template = "empty")
    public static void forgedSwordKeepsItsWorkAndTakesOneSapphire(GameTestHelper h) {
        var steel = variant("tconstruct:steel");
        var sword = (IModifiable) BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:sword"));
        ItemStack built = ToolBuildHandler.buildItemFromMaterials(sword, new MaterialNBT(List.of(steel, variant("tconstruct:wood"), variant("tconstruct:wood"))));
        ToolStack tool = ToolStack.from(built);
        int upgrades = tool.getFreeSlots(SlotType.UPGRADE);
        int abilities = tool.getFreeSlots(SlotType.ABILITY);
        float damage = tool.getStats().get(ToolStats.ATTACK_DAMAGE);
        var fold = ExileTinkers.id("damascus");
        var stamp = new Forged(ForgeQuality.MASTERWORK, Optional.of(Temper.STRAW), "Smith", ExileTinkers.id("steel"));
        var blade = TinkersParts.part(ResourceLocation.parse("tconstruct:small_blade"), "tconstruct:steel");
        var handle = TinkersParts.part(ResourceLocation.parse("tconstruct:tool_handle"), "tconstruct:wood");
        blade.set(Forge.FORGED.get(), stamp.withFold(Optional.of(fold)));
        handle.set(Forge.FORGED.get(), Forged.byHand(ForgeQuality.SUPERIOR, "Smith",
                ResourceLocation.parse("tconstruct:wood"), Craft.WHITTLED));
        ForgedTools.apply(tool, List.of(blade, handle, handle.copy()), Optional.of(ForgeQuality.MASTERWORK));
        tool.rebuildStats();
        tool.updateStack(built);
        h.assertTrue(tool.getStats().get(ToolStats.ATTACK_DAMAGE) > damage, "hand work raises damage");
        ItemStack rolled = LootController.createLootItem(built, rarity(h, "rare"),
                GenContext.standalone(h.getLevel().getRandom(), WorldTier.HAVEN, 0, h.getLevel(), h.absolutePos(BlockPos.ZERO)));
        ApothBridge.sync(rolled);
        h.assertTrue(!AffixHelper.getAffixes(rolled).isEmpty(), "rare sword has affixes");
        h.assertTrue(SocketHelper.getSockets(rolled) >= 1, "Masterwork gives a socket floor");
        SocketHelper.setSockets(rolled, 3); // fixture at the Socketwright limit
        ItemStack sapphire = cut(h, "core/guardian");
        h.assertTrue(GemSetting.INSTANCE.fits(rolled, sapphire), "Sapphire fits the sword");
        ItemStack set = SocketHelper.socketGemInItem(rolled, sapphire);
        h.assertTrue(!set.isEmpty() && !GemSetting.INSTANCE.fits(set, sapphire.copy()), "no repeated Sapphire");
        h.assertTrue(GemSetting.INSTANCE.fits(set, cut(h, "core/breach")), "Diamond can share the sword");
        h.assertTrue(!ApothBridge.sync(set), "no extra slots on resync");
        ItemStack legacy = set.copy();
        SocketHelper.setGems(legacy, new SocketedGems(List.of(GemInstance.socketed(legacy, sapphire.copy(), 0),
                GemInstance.socketed(legacy, sapphire.copy(), 1), GemInstance.EMPTY)));
        h.assertTrue(SocketHelper.getGems(legacy).streamValidGems().count() == 2, "existing duplicate stones stay valid");
        var finished = ToolStack.from(set);
        h.assertTrue(finished.getFreeSlots(SlotType.UPGRADE) == upgrades + 3
                && finished.getFreeSlots(SlotType.ABILITY) == abilities + 2, "Masterwork plus Rare pay once each");
        for (var id : List.of(ForgedTools.qualityModifier(ForgeQuality.MASTERWORK), ForgedTools.temperModifier(Temper.STRAW),
                Folds.modifier(fold), RARE)) {
            h.assertTrue(finished.getUpgrades().getLevel(id) == 1, "expected one " + id);
        }
        h.succeed();
    }

    private static ItemStack cut(GameTestHelper h, String path) {
        var gem = GemRegistry.INSTANCE.getValue(ResourceLocation.fromNamespaceAndPath("apotheosis", path));
        h.assertTrue(gem != null, "missing gem " + path);
        return GemCut.stamp(GemRegistry.createGemStack(gem, Purity.PERFECT));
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
