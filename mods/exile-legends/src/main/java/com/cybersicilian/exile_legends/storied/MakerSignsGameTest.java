package com.cybersicilian.exile_legends.storied;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_legends.ExileLegends;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Signing outside the crafting grid (#3049): a result handed over by a station ({@code ItemStack.onCraftedBy}, which
 * the crafting stump, the Tinker Station and the assembly bench all call) carries a skilled maker's name; an unskilled
 * hand's doesn't, a trade's doesn't, and a piece already signed keeps its first maker.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MakerSignsGameTest {
    private static final GameProfile SMITH =
            new GameProfile(UUID.fromString("5a17ed00-0000-4000-8000-000000003049"), "maker_test");
    private static final UUID OTHER = UUID.fromString("5a17ed00-0000-4000-8000-000000003050");

    private MakerSignsGameTest() {
    }

    @GameTest(template = "empty")
    public static void aStationMadeToolIsSigned(GameTestHelper h) {
        ServerPlayer smith = smith(h, MakerRule.MAKER_LEVEL);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        pick.onCraftedBy(h.getLevel(), smith, 1);
        Story s = StoriedEvents.story(pick);
        h.assertTrue(s.hasMaker() && smith.getUUID().equals(s.makerId()), "a journeyman's pickaxe is signed: " + s);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void anUnskilledHandDoesNotSign(GameTestHelper h) {
        ServerPlayer smith = smith(h, MakerRule.MAKER_LEVEL - 1);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        pick.onCraftedBy(h.getLevel(), smith, 1);
        h.assertTrue(!pick.has(StoriedInit.STORY.get()), "below the maker's level nothing is signed");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aTradeIsNotSigned(GameTestHelper h) {
        ServerPlayer smith = smith(h, MakerRule.MAKER_LEVEL);
        smith.containerMenu = new MerchantMenu(1, smith.getInventory());
        try {
            ItemStack bought = new ItemStack(Items.IRON_SWORD);
            bought.onCraftedBy(h.getLevel(), smith, 1);
            h.assertTrue(!bought.has(StoriedInit.STORY.get()), "a bought sword is not the buyer's work");
        } finally {
            smith.containerMenu = smith.inventoryMenu;
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aSignedPieceKeepsItsFirstMaker(GameTestHelper h) {
        ServerPlayer smith = smith(h, MakerRule.MAKER_LEVEL);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        pick.set(StoriedInit.STORY.get(), Story.EMPTY.made(OTHER, "First", 1));
        pick.onCraftedBy(h.getLevel(), smith, 1);
        h.assertTrue(OTHER.equals(StoriedEvents.story(pick).makerId()), "the first maker's name stays");
        h.succeed();
    }

    /** A fake player at exactly {@code level} in Smithing, the skill a pickaxe or sword is signed by. */
    private static ServerPlayer smith(GameTestHelper h, int level) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), SMITH);
        p.containerMenu = p.inventoryMenu;
        ExileXp.of(p).progress().restoreXp(Skill.SMITHING, XpCurve.xpForLevel(level));
        return p;
    }
}
