package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.*;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ResidentAccountsGameTest {
    private ResidentAccountsGameTest() {}

    @GameTest(template = "empty", batch = "town_haggle_short")
    public static void shopReceiptsAndRounds(GameTestHelper helper) {
        checkAccounts();
        helper.succeed();
    }

    static void checkAccounts() {
        var who = new UUID(7,31);
        var keeper = new Townsperson(new UUID(14,15),null);
        var town = new Settlement(new UUID(83,18),"Mill",20000);
        var account = TownHaggle.memory(keeper,who,1);
        account.helped = true;
        account.roundDay = 1;
        account.warmth = 5;
        account.invited = 1;
        account.shares = 3;
        keeper.relationships.put(who,15);
        long receipts=0;
        for(int n=1;n<=100;n++){
         ResidentAccounts.dividend(town,keeper,n);
         receipts+=n;
         if (account.hundredths!=receipts*3 || town.market.treasury()!=20000-receipts*3/100) throw new AssertionError(n);
        }
        var saved = SettlementData.savePerson(keeper);
        var loaded = SettlementData.loadPerson(saved);
        var today = TownHaggle.memory(loaded,who,1);
        if(today.shares!=3 || today.hundredths!=15150 || today.invited!=1 || today.roundDay!=1 || !today.helped || loaded.relationship(who)!=15)
         throw new AssertionError("missing account after reload");
        loaded.relationships.put(who,18);
        TownHaggle.memory(loaded,who,2);
        TownHaggle.memory(loaded,who,3);
        if(loaded.relationship(who)!=13 || today.blank(1000))throw new AssertionError("warmth");
    }
}
