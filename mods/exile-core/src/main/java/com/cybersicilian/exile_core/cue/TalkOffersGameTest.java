package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TalkOffersGameTest {
    private TalkOffersGameTest() {}

    @GameTest(template = "empty")
    public static void aClosedOrUnreachablePageCannotBeClaimed(GameTestHelper h) {
        var p = MockPlayers.join(h, "talk_receipt");
        var offers = new TalkOffers<Integer>("fixture", 1);
        var label = Component.literal("Store one");
        var old = offers.issue(p, p, 1, label, List.of());
        Talk.open(p, p, label, List.of(old));
        Talk.dispatch(p, new Talk.Choose(-1, Talk.CLOSE));
        boolean closed = offers.take(p, p, old.id()).isEmpty();
        var invalid = offers.issue(p, p, 2, label, List.of());
        Talk.open(p, p, label, List.of(invalid));
        Talk.dispatch(p, new Talk.Choose(-1, invalid.id()));
        boolean failed = offers.take(p, p, invalid.id()).isEmpty();
        var fresh = offers.issue(p, p, 3, label, List.of());
        Talk.open(p, p, label, List.of(fresh));
        Talk.dispatch(p, new Talk.Choose(-1, invalid.id()));
        boolean selected = offers.take(p, p, fresh.id()).orElse(-1) == 3;
        var expiring = offers.issue(p, p, 4, label, List.of());
        Talk.open(p, p, label, List.of(expiring));
        MockPlayers.check(h, List.of(p), () -> {
            if (!closed || !failed) return "close or missing entity retained a redeemable page";
            if (!selected) return "a delayed id closed a newer page";
            if (!offers.displayed(p, expiring.id()) || offers.take(p, p, expiring.id()).isPresent())
                return "an expired price was still redeemable";
            return null;
        });
    }
}
