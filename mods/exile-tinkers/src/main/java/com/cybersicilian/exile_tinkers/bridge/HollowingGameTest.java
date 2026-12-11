package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile.rules.gear.HollowingRules.Outcome;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.vise.StationWork;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.LootController;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Headless checks for Gear Hollowing (#3244): data table, all four outcomes, irreversibility, and Haunt Heart block tag. */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class HollowingGameTest {
    private HollowingGameTest() {}

    @GameTest(template = "empty")
    public static void outcomesApplyAndLockIrreversibly(GameTestHelper h) {
        h.assertTrue(HollowingTable.current().weight(Outcome.OVERCAP) > 0, "hollowing data table loaded");
        h.assertTrue(Hollowing.HAUNT_HEART.get().defaultBlockState().is(Hollowing.HAUNT_HEARTS),
                "haunt_heart carries #exile_tinkers:haunt_hearts");

        // 1. ADD_SOCKET opens a socket and prevents a second Hollowing.
        ItemStack sockSword = rareSword(h);
        int beforeSockets = SocketHelper.getSockets(sockSword);
        Hollowing.Result addRes = Hollowing.hollowWithOutcome(sockSword, Outcome.ADD_SOCKET, h.getLevel().getRandom());
        h.assertTrue(addRes.ok() && Hollowing.isHollowed(sockSword), "ADD_SOCKET succeeds and marks hollowed");
        h.assertTrue(SocketHelper.getSockets(sockSword) == beforeSockets + 1, "ADD_SOCKET increments socket count");
        h.assertFalse(Hollowing.hollow(sockSword, h.getLevel().getRandom()).ok(), "second hollowing is rejected");
        h.assertFalse(StationWork.INSTANCE.handles(sockSword), "hollowed tool cannot be reworked at the vise");

        // 2. STRIP_AFFIX removes one affix.
        ItemStack stripSword = rareSword(h);
        int beforeAffixes = AffixHelper.getAffixes(stripSword).size();
        h.assertTrue(beforeAffixes > 0, "rare sword starts with affixes");
        Hollowing.Result stripRes = Hollowing.hollowWithOutcome(stripSword, Outcome.STRIP_AFFIX, h.getLevel().getRandom());
        h.assertTrue(stripRes.ok() && AffixHelper.getAffixes(stripSword).size() == beforeAffixes - 1,
                "STRIP_AFFIX removes exactly one affix");

        // 3. OVERCAP records surged affix and positive bonus.
        ItemStack overSword = rareSword(h);
        Hollowing.Result overRes = Hollowing.hollowWithOutcome(overSword, Outcome.OVERCAP, h.getLevel().getRandom());
        h.assertTrue(overRes.ok() && Hollowing.overcapBonus(overSword) > 0f && !Hollowing.affectedAffix(overSword).isEmpty(),
                "OVERCAP marks surged affix and bonus");

        // 4. SEALED blocks even gem socketing.
        ItemStack sealedSword = rareSword(h);
        SocketHelper.setSockets(sealedSword, 1);
        Hollowing.Result sealRes = Hollowing.hollowWithOutcome(sealedSword, Outcome.SEALED, h.getLevel().getRandom());
        h.assertTrue(sealRes.ok() && Hollowing.isSealed(sealedSword), "SEALED marks item sealed");
        h.assertFalse(GemSetting.INSTANCE.fits(sealedSword, new ItemStack(Apoth.Items.SIGIL_OF_SOCKETING)),
                "SEALED rejects sigil of socketing");
        h.succeed();
    }

    private static ItemStack rareSword(GameTestHelper h) {
        ItemStack bare = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", "sword")));
        LootRarity rare = RarityRegistry.INSTANCE.getValue(ResourceLocation.fromNamespaceAndPath("apotheosis", "rare"));
        h.assertTrue(rare != null, "Apotheosis rare rarity present");
        return LootController.createLootItem(TinkersBuilds.built(bare, WorldTier.HAVEN), rare,
                GenContext.standalone(h.getLevel().getRandom(), WorldTier.HAVEN, 0, h.getLevel(), h.absolutePos(BlockPos.ZERO)));
    }
}
