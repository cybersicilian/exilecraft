package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.world.TownShopGameTest;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("exile_commons")
@PrefixGameTestTemplate(false)
public final class ResidentGiftGameTest {
    private ResidentGiftGameTest() {}

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void aSobStoryMovesTwoRealGarnets(GameTestHelper h) {
        var shop=TownShopGameTest.shop(h,"cook");
        var p=TownShopGameTest.customer(h,5);
        var gifts=new TownActions();
        var cook=shop.person();
        int friendly=Relationship.Level.FRIENDLY.from;
        cook.purse=3;
        cook.relationships.put(Characters.id(p),friendly-1);
        h.assertFalse(gifts.deal(p,shop.entity(),"sob"),"A stranger lent beads");
        h.assertTrue(Purse.balance(p)==5 && cook.purse==3,"A refusal changed a purse");
        cook.relationships.put(Characters.id(p),friendly);
        h.assertTrue(gifts.deal(p,shop.entity(),"sob"),"Friendly resident refused");
        h.assertTrue(Purse.balance(p)==7 && cook.purse==1,"Garnet transfer not conserved");
        h.assertFalse(gifts.deal(p,shop.entity(),"sob"),"Overdrew a resident");
        h.assertTrue(gifts.deal(p,shop.entity(),"sample"),"Cook has no taste");
        cook.profession="miner";
        h.assertFalse(gifts.deal(p,shop.entity(),"sample"),"Bystander counted as cook");
        h.succeed();
    }
}
