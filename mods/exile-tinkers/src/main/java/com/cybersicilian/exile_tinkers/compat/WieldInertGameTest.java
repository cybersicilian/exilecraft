package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_core.combat.Wielding;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.bridge.TinkersBuilds;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.LootController;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** #2945: a cobalt sword (Act 5) in a Blades 1 hand has no Tinkers modifiers and no affixes; out of the hand, both are back. */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class WieldInertGameTest {
    private WieldInertGameTest() {}

    @GameTest(template = "empty")
    public static void anUnderskilledCobaltSwordIsInert(GameTestHelper h) {
        ItemStack bare = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", "sword")));
        LootRarity rare = RarityRegistry.INSTANCE.getValue(ResourceLocation.fromNamespaceAndPath("apotheosis", "rare"));
        h.assertTrue(rare != null, "Apotheosis has the rare rarity");
        ItemStack sword = LootController.createLootItem(TinkersBuilds.built(bare, WorldTier.SUMMIT), rare,
                GenContext.standalone(h.getLevel().getRandom(), WorldTier.SUMMIT, 0, h.getLevel(), h.absolutePos(BlockPos.ZERO)));
        h.assertTrue(ToolStack.from(sword).getMaterials().get(0).getId().toString().equals("tconstruct:cobalt"), "a cobalt sword");
        h.assertFalse(ToolStack.from(sword).getModifierList().isEmpty(), "cobalt's trait is a modifier on it");
        h.assertTrue(AffixHelper.hasAffixes(sword), "a rare roll has affixes");

        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "wield-inert"));
        p.setItemInHand(InteractionHand.MAIN_HAND, sword);
        Wielding.refresh(p);
        h.assertTrue(Wielding.effectsOff(sword), "Blades 1 is far short of Act 5's level");
        h.assertTrue(ToolStack.from(sword).getModifierList().isEmpty(), "its modifiers read as none in that hand");
        h.assertTrue(AffixHelper.getAffixes(sword).isEmpty(), "its affixes read as none in that hand");
        h.assertTrue(ToolStack.copyFrom(sword).getModifierList().size() > 0, "a copy (the station's view) still sees them");

        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        Wielding.refresh(p);
        h.assertFalse(ToolStack.from(sword).getModifierList().isEmpty(), "out of the hand its modifiers are back");
        h.assertTrue(AffixHelper.hasAffixes(sword), "and its affixes");
        h.succeed();
    }
}
