package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Scan (#2507): a block with a makeup shows its elements, and only its first scan pays Arcana. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ScanGameTest {
    private ScanGameTest() {}

    @GameTest(template = "empty")
    public static void firstScanPaysOnce(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Blocks.IRON_BLOCK);
        ServerPlayer p = MockPlayers.join(helper, "lens_reader");
        helper.assertTrue(!MakeupData.of(Items.IRON_BLOCK).elements().isEmpty(), "iron block has a makeup row");
        long before = ExileXp.of(p).progress().xp(Skill.ARCANA);
        List<String> shown = Scan.scan(p, helper.getLevel(), helper.absolutePos(at));
        helper.assertTrue(shown.contains("Fe"), "an iron block shows iron: " + shown);
        long once = ExileXp.of(p).progress().xp(Skill.ARCANA);
        helper.assertTrue(once > before, "the first scan pays Arcana");
        Scan.scan(p, helper.getLevel(), helper.absolutePos(at));
        helper.assertTrue(ExileXp.of(p).progress().xp(Skill.ARCANA) == once, "a second scan of the same thing pays nothing");
        MockPlayers.leave(p);
        helper.succeed();
    }

    /** The lens reads the place too: no wisps in clean air, more the fouler it is; a seep's motes follow its day. */
    @GameTest(template = "empty")
    public static void theLensReadsFoulAirAndASeepsDay(GameTestHelper helper) {
        helper.assertTrue(Scan.wisps(0) == 0 && Scan.wisps(Scan.CLEAR_AIR - 0.1) == 0, "clean air shows no wisps");
        helper.assertTrue(Scan.wisps(Scan.CLEAR_AIR) == 1, "one overreaching cast's air shows a wisp: " + Scan.wisps(Scan.CLEAR_AIR));
        helper.assertTrue(Scan.wisps(Scan.CLEAR_AIR + Backlash.WORKING) > Scan.wisps(Scan.CLEAR_AIR), "fouler air shows more");
        helper.assertTrue(Scan.wisps(1e6) == Scan.MOST, "never more than " + Scan.MOST);
        helper.assertTrue(Scan.motes(Seeps.DAILY) == Scan.MOST && Scan.motes(0) == 0, "a full seep glows, a spent one doesn't");
        helper.assertTrue(Scan.motes(1) == 1 && Scan.motes(Seeps.DAILY / 2) == Scan.MOST / 2, "the motes follow what is left");
        // The read is shown on a block with no makeup too, and off a seep it shows no motes (a test plot is no crater).
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Blocks.IRON_BLOCK);
        ServerPlayer p = MockPlayers.join(helper, "air_reader");
        Scan.place(p, helper.getLevel(), helper.absolutePos(at));
        MockPlayers.leave(p);
        helper.succeed();
    }
}
