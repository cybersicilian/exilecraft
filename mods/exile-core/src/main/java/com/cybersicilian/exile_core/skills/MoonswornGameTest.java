package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.company.CompanyGameTest;
import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_core.forms.Werewolf;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MoonswornGameTest {
    private MoonswornGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void anInvitationNamesBothBodiesAndExpires(GameTestHelper h) {
        UUID sender = UUID.randomUUID(), wolf = UUID.randomUUID(), friend = UUID.randomUUID();
        var offer = new Moonsworn.Invite(sender, wolf, friend, "choice", 200);
        h.assertTrue(offer.matches(sender,wolf,friend,"choice",199), "live invitation");
        h.assertTrue(!offer.matches(sender,wolf,friend,"choice",200), "expired");
        h.assertTrue(!offer.matches(sender,wolf,friend,"previous",1), "old invitation");
        h.assertTrue(!offer.matches(sender,friend,friend,"choice",1), "sender changed");
        h.assertTrue(!offer.matches(sender,wolf,sender,"choice",1), "recipient changed");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aCrouchingPlayerDoesNotConsent(GameTestHelper h) {
        var a = MockPlayers.join(h, "wolf_test");
        var b = MockPlayers.join(h, "wolf_friend");
        MockPlayers.check(h, List.of(a,b), () -> {
            a.moveTo(h.absolutePos(new BlockPos(1,1,1)).getCenter());
            b.moveTo(h.absolutePos(new BlockPos(2,1,1)).getCenter());
            b.setShiftKeyDown(true);
            if (Moonsworn.offer(a,b)) return "stranger invited";
            CompanyGameTest.party(a,b);
            try {
                if (Moonsworn.offer(a,b)) return "ordinary party member offered a curse";
                if (Moonsworn.accept(new PerkAction(b), Moonsworn.ACCEPT + UUID.randomUUID()))
                    return "unsolicited acceptance";
                return Forms.has(b,Werewolf.FORM) ? "crouching caused a curse" : null;
            } finally {
                CompanyGameTest.part(a,b);
            }
        });
    }
}
