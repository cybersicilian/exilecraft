package com.cybersicilian.exile_core.compat.irons;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.cybersicilian.exile.rules.spellcraft.DeckCard;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Server dispatch regression: ordinary practice stays open while opt-in checks the actual draw. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class OvercastDispatchGameTest {
    private OvercastDispatchGameTest() {}

    @GameTest(template = "empty")
    public static void overcastRequiresExactlyOneCircleAboveChanneling(GameTestHelper h) {
        var p = caster(h, "overcast-dispatch");
        var bolt = SpellRegistry.FIREBOLT_SPELL.get();
        expectTrue(IronsCards.circle(bolt, 1) == 1, "fixture needs a circle-one Firebolt");
        Spellcraft.body().addMana(p, Spellcraft.body().maxMana(p));
        var twin = DeckItems.deckCard(DeckCard.TWIN);
        var one = IronsDeckChecks.wand(IronsDeckChecks.scroll(bolt, 1));
        var two = IronsDeckChecks.wand(twin.copy(), IronsDeckChecks.scroll(bolt, 1), IronsDeckChecks.scroll(bolt, 1));
        var three = IronsDeckChecks.wand(twin.copy(), twin.copy(), IronsDeckChecks.scroll(bolt, 1),
                IronsDeckChecks.scroll(bolt, 1), IronsDeckChecks.scroll(bolt, 1));

        var under = DeckRuntime.play(p, one, DeckRuntime.TEST_WAND, 0, DeckRuntime.Intent.OVERCAST);
        expectTrue(under.outcome() == DeckRuntime.Outcome.BEYOND && !one.has(DeckItems.STATE.get()),
                "opt-in must reject a normal-range shot without advancing");
        var above = DeckRuntime.play(p, three, DeckRuntime.TEST_WAND, 0, DeckRuntime.Intent.OVERCAST);
        expectTrue(above.outcome() == DeckRuntime.Outcome.BEYOND && !three.has(DeckItems.STATE.get()),
                "opt-in must reject two circles above without advancing");
        var exact = DeckRuntime.play(p, two, DeckRuntime.TEST_WAND, 0, DeckRuntime.Intent.OVERCAST);
        expectTrue(exact.outcome() == DeckRuntime.Outcome.CAST && exact.fired() == 2,
                "opt-in must admit the circle-two Twin shot");
        Spellcraft.body().addMana(p, Spellcraft.body().maxMana(p));
        var ordinary = DeckRuntime.play(p, three, DeckRuntime.TEST_WAND);
        expectTrue(ordinary.outcome() == DeckRuntime.Outcome.CAST && ordinary.fired() == 3,
                "ordinary supplied casting must still admit the circle-three shot");
        Spellcraft.body().addMana(p, Spellcraft.body().maxMana(p));
        var held = IronsDeckChecks.wand(twin.copy(), IronsDeckChecks.scroll(bolt, 1), IronsDeckChecks.scroll(bolt, 1));
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        DeckRuntime.use(p, InteractionHand.MAIN_HAND, DeckRuntime.TEST_WAND, 0, DeckRuntime.Intent.OVERCAST);
        expectTrue(held.has(DeckItems.STATE.get()), "explicit use must reach the admitted draw");
        h.succeed();
    }
}
