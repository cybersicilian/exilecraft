package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownMusicGameTest {
    private TownMusicGameTest() {}

    @GameTest(template="empty",batch="perk_verbs")
    public static void aSongBelongsToItsPerformer(GameTestHelper h) {
        var a=UUID.randomUUID();
        var b=UUID.randomUUID();
        var memory=new CompoundTag();
        h.assertTrue(TownMusic.court(memory,a,0) && !TownMusic.court(memory,a,0)
                && TownMusic.court(memory,b,0) && TownMusic.court(memory,a,1),"daily regard by character");
        var anthem=new TownAnthem();
        int[] boundary=new int[4];
        h.assertTrue(!anthem.adopt(a,new int[3]) && anthem.adopt(a,boundary),"short and valid performances");
        boundary[0]=25;
        h.assertTrue(!anthem.adopt(b,boundary),"invalid pitch");
        var tag=new CompoundTag();
        anthem.write(tag);
        var copy=new TownAnthem();
        copy.read(tag);
        h.assertTrue(!copy.adopt(b,new int[4]),"a repeat cannot displace the author");
        var saved=new CompoundTag();
        copy.write(saved);
        h.assertTrue(a.equals(saved.getCompound("anthem").getUUID("composer")),"remember composer");
        h.succeed();
    }

    @GameTest(template="empty",batch="perk_verbs")
    public static void cheerReachesTheResident(GameTestHelper h) {
        var shop=TownShopGameTest.shop(h,"herder");
        var data=SettlementData.get(h.getLevel().getServer());
        try {
            var audience=new TownMusic();
            shop.person().needs.community=40;
            h.assertTrue(audience.resident(shop.entity()),"the resident can listen");
            audience.cheer(h.getLevel(),shop.entity());
            h.assertTrue(shop.person().needs.community==52,"actual resident mood input");
        } finally {
            data.forget(shop.town().settlement.id);
            shop.entity().discard();
        }
        h.succeed();
    }
}
