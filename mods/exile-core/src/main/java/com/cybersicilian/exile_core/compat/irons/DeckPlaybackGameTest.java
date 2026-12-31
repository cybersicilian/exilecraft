package com.cybersicilian.exile_core.compat.irons;

import static com.cybersicilian.exile_core.compat.irons.IronsDeckChecks.scroll;
import static com.cybersicilian.exile_core.compat.irons.IronsDeckChecks.wand;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expect;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;
import static com.cybersicilian.exile_core.spellcraft.deck.DeckItems.deckCard;
import static com.cybersicilian.exile_core.spellcraft.deck.DeckItems.logicCard;
import static com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime.TEST_WAND;

import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile.rules.spellcraft.Check;
import com.cybersicilian.exile.rules.spellcraft.DeckCard;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ars.ArsDeckChecks;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_core.spellcraft.deck.Follows;
import com.cybersicilian.exile_core.spellcraft.deck.Tomes;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real scrolls, a survival caster and no optional source overrides. Registered only with Iron's. */
@PrefixGameTestTemplate(false)
public final class DeckPlaybackGameTest {
    private DeckPlaybackGameTest() {}

    private static ServerPlayer ready(GameTestHelper h, String name) {
        ServerPlayer p = caster(h, "deck-" + name);
        var bar = Spellcraft.body();
        bar.addMana(p, bar.maxMana(p));
        p.setXRot(-80);
        p.setYRot(0);
        return p;
    }

    private static ItemStack bolt() { return scroll(SpellRegistry.FIREBOLT_SPELL.get(), 1); }

    private static int left(ItemStack wand, int slot) {
        return DeckRuntime.cards(wand).get(slot).getOrDefault(DeckItems.CHARGES.get(), Casting.foundCharges(1)).left();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void onlyTheChosenBranchPays(GameTestHelper h) {
        var p = ready(h, "branch");
        var w = wand(logicCard(LogicCard.blank(LogicCard.Kind.BRANCH)), bolt(), bolt());
        expect(1, DeckRuntime.play(p, w, TEST_WAND).fired(), "one arm played looking at the sky");
        expect(10, left(w, 1), "untaken arm");
        expect(9, left(w, 2), "chosen arm");
        var seek = wand(logicCard(new LogicCard(LogicCard.Kind.SEEK, Check.RIPE_CROP, false, 1)), bolt());
        expect(0, DeckRuntime.play(p, seek, TEST_WAND).fired(), "no crop nearby");
        expect(10, left(seek, 1), "unmatched Seek");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aSkippedWhenLeavesTheScrollAndFollowingDrawAlone(GameTestHelper h) {
        var p = ready(h, "when");
        var w = wand(logicCard(new LogicCard(LogicCard.Kind.WHEN, Check.WET, false, 1)), bolt(), bolt());
        float before = Spellcraft.body().mana(p);
        var skipped = DeckRuntime.play(p, w, TEST_WAND);
        expectTrue(skipped.fired() == 0 && !skipped.recharge(), "miss skips a single unit");
        expect(before, Spellcraft.body().mana(p), "miss keeps Resonance");
        expect(10, left(w, 1), "skipped scroll stays charged");
        var next = DeckRuntime.play(p, w, TEST_WAND);
        expectTrue(next.fired() == 1 && next.recharge(), "next draw is independent");
        expect(10, left(w, 1), "skipped scroll remains charged");
        expect(9, left(w, 2), "only the last scroll fired");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void noManaSpendsNoCardOrPage(GameTestHelper h) {
        var p = ready(h, "empty");
        var bar = Spellcraft.body();
        bar.addMana(p, -bar.mana(p));
        var w = wand(bolt());
        expect(0, DeckRuntime.play(p, w, TEST_WAND).fired(), "failed draw");
        expect(10, left(w, 0), "failed draw charges");
        ItemStack page = bolt();
        expectTrue(!DeckRuntime.page(p, page) && !page.has(DeckItems.CHARGES.get()), "failed page stays whole");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void anEchoSharesTheLastCharge(GameTestHelper h) {
        var p = ready(h, "echo");
        var last = bolt();
        last.set(DeckItems.CHARGES.get(), new Casting.Charges(1, 10));
        var w = wand(deckCard(DeckCard.TWIN), last, deckCard(DeckCard.ECHO));
        expect(2, DeckRuntime.play(p, w, TEST_WAND).fired(), "bolt and Echo");
        expect(0, left(w, 1), "one charge pays for both");
        expect(0, DeckRuntime.play(p, w, TEST_WAND).fired(), "a new draw cannot reuse the charge");
        var divided = wand(deckCard(DeckCard.DIVIDE), bolt());
        expect(3, DeckRuntime.play(p, divided, TEST_WAND).fired(), "three divided bolts");
        expect(9, left(divided, 1), "one physical card");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aSpentCarrierCannotStartATimer(GameTestHelper h) {
        var p = ready(h, "carrier");
        var spent = bolt();
        spent.set(DeckItems.CHARGES.get(), new Casting.Charges(0, 10));
        var w = wand(deckCard(DeckCard.TIMER), spent, bolt());
        float before = Spellcraft.body().mana(p);
        expect(0, DeckRuntime.play(p, w, TEST_WAND).fired(), "spent carrier");
        h.runAfterDelay(Follows.BEAT + 3, () -> {
            expect(before, Spellcraft.body().mana(p), "no second spell");
            expect(10, left(w, 2), "no second charge");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aTimerUsesOnlyItsLiveSlot(GameTestHelper h) {
        var p = ready(h, "edit");
        var w = wand(deckCard(DeckCard.TIMER), bolt(), bolt());
        expect(1, DeckRuntime.play(p, w, TEST_WAND).fired(), "timer carrier");
        expect(10, left(w, 2), "waiting card");
        var live = DeckRuntime.cards(w);
        live.add(deckCard(DeckCard.FAN));
        DeckRuntime.store(w, live);
        var other = wand(deckCard(DeckCard.TIMER), bolt(), bolt());
        expect(1, DeckRuntime.play(p, other, TEST_WAND).fired(), "second carrier");
        DeckRuntime.store(other, List.of(deckCard(DeckCard.TWIN), bolt(), deckCard(DeckCard.FAN)));
        float before = Spellcraft.body().mana(p);
        h.runAfterDelay(Follows.BEAT + 3, () -> {
            expect(9, left(w, 2), "delayed payment");
            expect(4, DeckRuntime.cards(w).size(), "unrelated edit survived");
            expectTrue(DeckRuntime.card(DeckRuntime.cards(other).get(2)).orElseThrow() == DeckCard.FAN,
                    "replaced card was not resurrected");
            expect(before - SpellRegistry.FIREBOLT_SPELL.get().getManaCost(1), Spellcraft.body().mana(p),
                    "only one delayed spell");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void repeatRequiresASuccessfulFirstPlay(GameTestHelper h) {
        var p = ready(h, "repeat");
        p.setXRot(0);
        h.setBlock(new BlockPos(1, 3, 3), Blocks.OAK_LOG);
        var again = new LogicCard(LogicCard.Kind.REPEAT, Check.LOG, false, 2);
        var failed = wand(logicCard(again), bolt());
        var paid = wand(logicCard(again), bolt());
        var bar = Spellcraft.body();
        bar.addMana(p, -bar.mana(p));
        expect(0, DeckRuntime.play(p, failed, TEST_WAND).fired(), "no first bolt");
        bar.addMana(p, bar.maxMana(p));
        expect(1, DeckRuntime.play(p, paid, TEST_WAND).fired(), "first bolt on the second wand");
        float before = bar.mana(p);
        h.runAfterDelay(Follows.BEAT + 3, () -> {
            expect(10, left(failed, 1), "failed Repeat");
            expect(9, left(paid, 1), "successful Repeat shared one charge");
            expect(before - SpellRegistry.FIREBOLT_SPELL.get().getManaCost(1), bar.mana(p), "only the paid cast repeated");
            h.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void fanTurnsTheBoltsAndRestoresAim(GameTestHelper h) {
        var p = ready(h, "fan");
        p.setXRot(0);
        float head = p.getYHeadRot();
        var w = wand(deckCard(DeckCard.FAN), deckCard(DeckCard.TWIN), bolt(), bolt());
        expect(2, DeckRuntime.play(p, w, TEST_WAND).fired(), "both fanned bolts");
        var rays = h.getLevel().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(5), pr -> pr.getOwner() == p)
                .stream().map(pr -> pr.getDeltaMovement().normalize()).toList();
        expectTrue(rays.size() == 2 && rays.getFirst().x * rays.getLast().x < 0
                && rays.getFirst().dot(rays.getLast()) < .96, "separate headings " + rays);
        expect(0, p.getYRot(), "yaw");
        expect(0, p.getXRot(), "pitch");
        expect(head, p.getYHeadRot(), "head");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aRemovedPageLeavesTheOrdinarySpellInPlace(GameTestHelper h) {
        var tome = new ItemStack(ItemRegistry.IRON_SPELL_BOOK.get());
        var pages = ISpellContainer.create(3, true, true).mutableCopy();
        var original = SpellRegistry.FIREBOLT_SPELL.get();
        expectTrue(pages.addSpell(original, 1, false), "ordinary spell");
        ISpellContainer.set(tome, pages.toImmutable());
        expect(0, Tomes.add(tome, bolt()), "first card after an ordinary spell");
        expect(1, ISpellContainer.get(tome).getIndexForSpell(IronsTomes.page(0)), "card is in slot one");
        expectTrue(!Tomes.takeLast(tome).isEmpty(), "card comes back");
        var left = ISpellContainer.get(tome);
        expect(0, left.getIndexForSpell(original), "ordinary spell still in slot zero");
        expect(-1, left.getIndexForSpell(IronsTomes.page(0)), "no empty page left behind");
        expect(0, Tomes.add(tome, bolt()), "freed page can be used again");
        expect(2, ISpellContainer.get(tome).getActiveSpellCount(), "one ordinary spell and one card");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aScribedParchmentSurvivesSavingAndCasts(GameTestHelper h) {
        if (!ModList.get().isLoaded("ars_nouveau")) { h.succeed(); return; }
        ArsDeckChecks.copyFromBook(h);
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aTouchCardNeedsARealTarget(GameTestHelper h) {
        if (!ModList.get().isLoaded("ars_nouveau")) { h.succeed(); return; }
        ArsDeckChecks.touchTargets(h);
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void mixedDecksShareOneBalance(GameTestHelper h) {
        if (!ModList.get().isLoaded("ars_nouveau")) { h.succeed(); return; }
        ArsDeckChecks.mixedDraw(h, bolt());
    }
}
