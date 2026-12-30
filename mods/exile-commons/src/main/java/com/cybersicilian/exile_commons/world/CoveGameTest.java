package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.law.contraband.DeadDrops;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CoveGameTest {
    private CoveGameTest() {}

    @GameTest(template="empty",batch="perk_verbs")
    public static void onlyTheCoveredCounterTrades(GameTestHelper h) {
        var p=MockPlayers.join(h,"cellar");
        try {
            var at=new BlockPos(2,1,2);
            var pos=h.absolutePos(at);
            MockPlayers.trained(p,pos,Skill.require("smuggling"),99,DeadDrops.COVE);
            h.setBlock(at,Blocks.BARREL);
            for (int y=0;y<2;y++) {
                h.setBlock(at.west().above(y),Blocks.STONE);
                h.setBlock(at.east().above(y),Blocks.STONE);
            }
            h.assertTrue(!CoveMarket.place(p,pos),"open counter");
            h.setBlock(at.above(2),Blocks.STONE);
            h.setBlock(at.above(3),Blocks.STONE);
            h.assertTrue(CoveMarket.place(p,pos),"cellar without Dead Drop");
            var tag=h.getLevel().getBlockEntity(pos).getPersistentData();
            h.assertTrue(tag.hasUUID("exile_cove_site") && !tag.hasUUID("exile_drop_owner"),"distinct market");
            h.setBlock(at.above(2),Blocks.AIR);
            h.setBlock(at.above(3),Blocks.AIR);
            h.assertTrue(!CoveMarket.room(p,pos),"roof must still exist");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
