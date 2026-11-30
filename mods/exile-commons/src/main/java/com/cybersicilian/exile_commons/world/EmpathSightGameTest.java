package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.alchemy.AlchemyData;
import com.cybersicilian.exile_core.alchemy.AlchemyEffects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The empath draught (#1029): the townsperson the drinker looks at is read; one looked away from is not. */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EmpathSightGameTest {
    private EmpathSightGameTest() {}

    @GameTest(template = "empty")
    public static void anEmpathReadsTheTownspersonTheyLookAt(GameTestHelper h) {
        TownShopGameTest.Shop1 s = TownShopGameTest.shop(h, "butcher");
        ServerPlayer p = TownShopGameTest.customer(h, 0);   // two blocks east of the butcher
        AlchemyEffects.data(p).activate(new AlchemyData.Active(EmpathSight.EMPATH, "draught", 1, 1,
                h.getLevel().getGameTime() + 200, false, false));
        s.person().needs.food = 0;
        p.setYRot(90);   // facing west, at the butcher
        p.setXRot(0);
        h.assertTrue(EmpathSight.read(p).filter(x -> x == s.person()).isPresent(), "the empath reads the butcher");
        h.assertTrue(EmpathSight.want(s.person().needs.worst()).is(Items.BREAD), "a hungry butcher wants bread");
        p.setYRot(-90);   // facing east, away
        h.assertTrue(EmpathSight.read(p).isEmpty(), "nobody is read behind the drinker");
        AlchemyEffects.data(p).clearActive();
        h.succeed();
    }
}
