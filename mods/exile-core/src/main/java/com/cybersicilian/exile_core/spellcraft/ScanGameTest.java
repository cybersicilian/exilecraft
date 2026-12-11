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
}
