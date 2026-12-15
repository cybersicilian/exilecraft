package com.cybersicilian.exile_core.compat.irons;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expect;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile.rules.spellcraft.Circles;
import com.cybersicilian.exile.rules.spellcraft.DeckCard;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_core.spellcraft.deck.Follows;
import com.cybersicilian.exile_core.spellcraft.deck.Sentries;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

/** The Iron's halves of the deck and circle GameTests (#552); loaded only when Iron's is. */
public final class IronsDeckChecks {
    private IronsDeckChecks() {}

    /**
     * Every Iron's spell each caster cast since their {@link #clear}, by id, after all listeners. Kept per caster:
     * tests in one batch run side by side, and one shared list mixed their casts (#785's run).
     */
    private static final java.util.Map<java.util.UUID, List<String>> CAST = new java.util.HashMap<>();

    /** The level of each caster's last Iron's cast, after all listeners (#2460). */
    private static final java.util.Map<java.util.UUID, Integer> LEVEL = new java.util.HashMap<>();

    static {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (SpellOnCastEvent e) -> {
            CAST.computeIfAbsent(e.getEntity().getUUID(), k -> new ArrayList<>()).add(e.getSpellId());
            LEVEL.put(e.getEntity().getUUID(), e.getSpellLevel());
        });
    }

    private static void clear(ServerPlayer p) { CAST.remove(p.getUUID()); }

    private static List<String> cast(ServerPlayer p) { return CAST.getOrDefault(p.getUUID(), List.of()); }

    private static void fill(ServerPlayer p) { Spellcraft.body().addMana(p, Spellcraft.body().maxMana(p)); }

    /** An Iron's scroll of {@code spell} at {@code level}: a named card. */
    static ItemStack scroll(AbstractSpell spell, int level) {
        ItemStack s = new ItemStack(ItemRegistry.SCROLL.get());
        ISpellContainer.set(s, ISpellContainer.createScrollContainer(spell, level, s));
        return s;
    }

    static ItemStack wand(ItemStack... cards) {
        ItemStack w = new ItemStack(DeckItems.WAND.get());
        DeckRuntime.store(w, List.of(cards));
        return w;
    }

    /** A roomy test vessel: ten cards fit, for the nested deck below. */
    private static final Vessel.Stats ROOMY = new Vessel.Stats(new Vessel.Crystal(12, 1, java.util.Set.of()),
            DeckRuntime.TEST_WAND.shaft(), DeckRuntime.TEST_WAND.binding(), false, false);

    /**
     * At Channeling 1 (cap circle 1): a Triple of three Twins of circle-1 scrolls is circle 5 and refused, with nothing
     * cast and the deck not moved on; one Twin (circle 2, one over) still goes off. Iron's book casts are gated at
     * pre-cast by their rarity's circle, and scrolls never are. The rarity config isn't loaded on the GameTest server
     * (every level reads as common, #663), so the book check takes Firebolt's highest circle and expects refusal only
     * if that is beyond.
     */
    public static void aCircleFiveCastIsRefusedAtChannelingOne(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-circles");
        AbstractSpell bolt = SpellRegistry.FIREBOLT_SPELL.get();
        int low = IronsCards.circle(bolt, 1);
        expectTrue(low <= 2, "Firebolt at level 1 is within one over circle 1: " + low);

        int top = 1, topCircle = low;
        for (int l = 1; l <= bolt.getMaxLevel(); l++) {
            int c = IronsCards.circle(bolt, l);
            if (c > topCircle) { top = l; topCircle = c; }
        }
        SpellPreCastEvent big = new SpellPreCastEvent(p, bolt.getSpellId(), top, bolt.getSchoolType(), CastSource.SPELLBOOK);
        NeoForge.EVENT_BUS.post(big);
        boolean beyond = Circles.reach(topCircle, 1) == Circles.Reach.BEYOND;
        expectTrue(big.isCanceled() == beyond, "a circle-" + topCircle + " book cast at Channeling 1 refused: " + beyond);
        SpellPreCastEvent small = new SpellPreCastEvent(p, bolt.getSpellId(), 1, bolt.getSchoolType(), CastSource.SPELLBOOK);
        NeoForge.EVENT_BUS.post(small);
        expectTrue(!small.isCanceled(), "a level-1 book cast at Channeling 1 goes through");
        SpellPreCastEvent read = new SpellPreCastEvent(p, bolt.getSpellId(), top, bolt.getSchoolType(), CastSource.SCROLL);
        NeoForge.EVENT_BUS.post(read);
        expectTrue(!read.isCanceled(), "anyone can read a scroll, whatever its circle");

        fill(p);
        clear(p);
        ItemStack twin = DeckItems.deckCard(DeckCard.TWIN);
        ItemStack w = wand(DeckItems.deckCard(DeckCard.TRIPLE),
                twin.copy(), scroll(bolt, 1), scroll(bolt, 1),
                twin.copy(), scroll(bolt, 1), scroll(bolt, 1),
                twin.copy(), scroll(bolt, 1), scroll(bolt, 1));
        DeckRuntime.Played r = DeckRuntime.play(p, w, ROOMY);
        expectTrue(low + 4 >= 5, "the nested deck reaches circle 5: " + (low + 4));
        expectTrue(r.outcome() == DeckRuntime.Outcome.BEYOND, "a wand's circle-" + (low + 4) + " cast is refused: " + r);
        expectTrue(cast(p).isEmpty(), "nothing went off: " + cast(p));
        expect(0, w.getOrDefault(DeckItems.STATE.get(), DeckItems.State.TOP).cursor(), "the deck didn't move on");

        if (low == 1) {
            ItemStack one = wand(twin.copy(), scroll(bolt, 1), scroll(bolt, 1));
            DeckRuntime.Played o = DeckRuntime.play(p, one, DeckRuntime.TEST_WAND);
            expectTrue(o.outcome() == DeckRuntime.Outcome.CAST, "a circle-2 Twin, one over, still casts: " + o);
        }
        h.succeed();
    }

    /**
     * #737: a spent Firebolt scroll dipped in Liquid Resonance drinks its refill cost and comes back full; a full card
     * takes nothing, and a vessel short of the cost refuses.
     */
    public static void aSpentScrollRefillsFromLiquidResonance(GameTestHelper h) {
        ItemStack card = scroll(SpellRegistry.FIREBOLT_SPELL.get(), 1);
        int circle = ((com.cybersicilian.exile.rules.spellcraft.Card.Payload) DeckRuntime.card(card).orElseThrow()).circle();
        Casting.Charges full = Casting.foundCharges(circle), spent = new Casting.Charges(0, full.max());
        card.set(DeckItems.CHARGES.get(), spent);
        int cost = Casting.refillCost(spent, circle);
        var tank = new net.neoforged.neoforge.fluids.capability.templates.FluidTank(cost * 2);
        tank.fill(com.cybersicilian.exile_core.compat.resonance.LiquidResonance.stack(cost - 1),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        expect(0, com.cybersicilian.exile_core.spellcraft.deck.CardRefill.refill(card, tank), "mB a short vessel gave");
        tank.fill(com.cybersicilian.exile_core.compat.resonance.LiquidResonance.stack(cost),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        expect(cost, com.cybersicilian.exile_core.spellcraft.deck.CardRefill.refill(card, tank), "mB the refill drank");
        expectTrue(full.equals(card.get(DeckItems.CHARGES.get())), "the scroll is full again: " + card.get(DeckItems.CHARGES.get()));
        expect(0, com.cybersicilian.exile_core.spellcraft.deck.CardRefill.refill(card, tank), "mB a full card drank");
        h.succeed();
    }

    /** A test wand of Twin cast, Firebolt and Icicle casts both in one use, spends a charge each, and recharges. */
    public static void aTwinWandCastsBothCards(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-twin");
        AbstractSpell bolt = SpellRegistry.FIREBOLT_SPELL.get(), icicle = SpellRegistry.ICICLE_SPELL.get();
        ItemStack w = wand(DeckItems.deckCard(DeckCard.TWIN), scroll(bolt, 1), scroll(icicle, 1));
        fill(p);
        clear(p);
        DeckRuntime.Played r = DeckRuntime.play(p, w, DeckRuntime.TEST_WAND);
        expectTrue(r.outcome() == DeckRuntime.Outcome.CAST, "the wand cast: " + r);
        expect(2, r.fired(), "payloads that went off");
        expectTrue(cast(p).equals(List.of(bolt.getSpellId(), icicle.getSpellId())), "Firebolt then Icicle went off: " + cast(p));
        expectTrue(r.recharge(), "the whole deck was played, so the wand recharges");
        DeckItems.State st = w.get(DeckItems.STATE.get());
        expectTrue(st != null && st.cursor() == 0 && st.cycle() == 1, "the deck is back at the top, once round: " + st);
        for (ItemStack card : DeckRuntime.cards(w)) {
            Casting.Charges c = card.get(DeckItems.CHARGES.get());
            if (card.getItem() == ItemRegistry.SCROLL.get()) {
                expectTrue(c != null && c.left() == c.max() - 1, "a found scroll spent one charge: " + c);
            }
        }
        h.succeed();
    }

    /**
     * A binding's burn (#736): Firebolt from a full-burn wand costs what Iron's charges; from a vessel whose binding
     * burns 0.5 it costs half of that, rounded up.
     */
    public static void aHalfBurnHalvesACardsResonance(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-burn");
        AbstractSpell bolt = SpellRegistry.FIREBOLT_SPELL.get();
        Vessel.Stats half = new Vessel.Stats(DeckRuntime.TEST_WAND.crystal(), DeckRuntime.TEST_WAND.shaft(),
                new Vessel.Binding(DeckRuntime.TEST_WAND.binding().recharge(), 0.5f), false, false);
        float full = spentOn(p, wand(scroll(bolt, 1)), DeckRuntime.TEST_WAND);
        expectTrue(full > 0, "Firebolt from a full-burn wand drew on the bar: " + full);
        float burned = spentOn(p, wand(scroll(bolt, 1)), half);
        expectTrue(Math.abs(burned - Vessel.burned(0.5f, full)) < 0.01f,
                "a 0.5 burn halved the cost, rounded up: " + burned + " of " + full);
        h.succeed();
    }

    /**
     * A charged staff (#2399, #2460): two free Empowered levels (two seconds held at Channeling 70, where the cap is 2)
     * cast a level-1 Firebolt at level 3, for what level 1 costs.
     */
    public static void aChargedStaffCastsLevelsHigherForFree(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-charge");
        AbstractSpell bolt = SpellRegistry.FIREBOLT_SPELL.get();
        // Only a staff charges (Vessel.chargeLevels: "Wands don't charge"), and TEST_WAND is a wand: charge a staff of its parts.
        Vessel.Stats staff = new Vessel.Stats(DeckRuntime.TEST_WAND.crystal(), DeckRuntime.TEST_WAND.shaft(),
                DeckRuntime.TEST_WAND.binding(), true, false);
        int empowered = Vessel.chargeLevels(staff, 40, Vessel.chargeCap(70));
        expect(2, empowered, "two seconds held at Channeling 70");
        fill(p);
        float before = Spellcraft.body().mana(p);
        DeckRuntime.Played r = DeckRuntime.play(p, wand(scroll(bolt, 1)), DeckRuntime.TEST_WAND, empowered);
        expectTrue(r.outcome() == DeckRuntime.Outcome.CAST, "the staff cast: " + r);
        expect(Math.min(bolt.getMaxLevel(), 3), LEVEL.getOrDefault(p.getUUID(), 0), "the level Firebolt went off at");
        float charged = before - Spellcraft.body().mana(p);
        float plain = spentOn(p, wand(scroll(bolt, 1)), DeckRuntime.TEST_WAND);
        expectTrue(Math.abs(charged - plain) < 0.01f, "the charge was free: " + charged + " against " + plain);
        h.succeed();
    }

    /** The Resonance one cast of {@code w} with {@code stats} took off a full bar. */
    private static float spentOn(ServerPlayer p, ItemStack w, Vessel.Stats stats) {
        fill(p);
        float before = Spellcraft.body().mana(p);
        DeckRuntime.Played r = DeckRuntime.play(p, w, stats);
        expectTrue(r.outcome() == DeckRuntime.Outcome.CAST, "the wand cast: " + r);
        return before - Spellcraft.body().mana(p);
    }

    /** Timer, Firebolt, Icicle: Firebolt goes off now, and Icicle a beat later, from where the bolt has flown. */
    public static void aTimerCardGoesOffABeatLater(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-timer");
        AbstractSpell bolt = SpellRegistry.FIREBOLT_SPELL.get(), icicle = SpellRegistry.ICICLE_SPELL.get();
        ItemStack w = wand(DeckItems.deckCard(DeckCard.TIMER), scroll(bolt, 1), scroll(icicle, 1));
        p.setYRot(0);
        p.setXRot(-30);
        fill(p);
        clear(p);
        DeckRuntime.Played r = DeckRuntime.play(p, w, DeckRuntime.TEST_WAND);
        expect(1, r.fired(), "only the carrier went off at once");
        expectTrue(cast(p).equals(List.of(bolt.getSpellId())), "Firebolt went off: " + cast(p));
        h.runAfterDelay(Follows.BEAT + 2, () -> {
            expectTrue(cast(p).equals(List.of(bolt.getSpellId(), icicle.getSpellId())), "Icicle followed a beat later: " + cast(p));
            h.succeed();
        });
    }

    /**
     * #3398: a sentry (Ars' basic spell turret) takes a holy scroll as a card and, on a redstone signal, plays it
     * through the deck runtime: the sentries' caster casts Heal, and a second pulse
     * straight after stays silent. A fifth card is refused (four slots), and the last card comes back off.
     */
    public static void aSentryFiresAHolyCard(GameTestHelper h) {
        var turret = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ars_nouveau", "basic_spell_turret"));
        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(1, 2, 1);
        h.setBlock(at, turret);
        net.minecraft.core.BlockPos pos = h.absolutePos(at);
        var level = h.getLevel();
        expectTrue(Sentries.is(level.getBlockState(pos)), "Ars' basic spell turret is a sentry");
        AbstractSpell heal = SpellRegistry.HEAL_SPELL.get();
        expectTrue(heal.getSchoolType() == io.redspace.ironsspellbooks.api.registry.SchoolRegistry.HOLY.get(), "Heal is a holy spell");
        for (int i = 0; i < 4; i++) expectTrue(Sentries.lay(level, pos, scroll(heal, 1), 9), "the sentry takes card " + (i + 1));
        expectTrue(!Sentries.lay(level, pos, scroll(heal, 1), 9), "a fifth card is refused: four slots");
        for (int i = 0; i < 3; i++) expectTrue(!Sentries.takeLast(level, pos).isEmpty(), "a card comes back off");
        expect(1, Sentries.cards(level, pos).size(), "cards left on the sentry");

        ServerPlayer sentry = Sentries.caster(level);
        clear(sentry);
        h.setBlock(at.above(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
        h.succeedWhen(() -> {
            expectTrue(cast(sentry).contains(heal.getSpellId()), "the sentry cast Heal on the signal: " + cast(sentry));
            int casts = cast(sentry).size();
            expectTrue(Sentries.fire(level, pos), "the deck takes a second pulse");
            expect(casts, cast(sentry).size(), "a sentry between casts (or owing its last) stays silent");
        });
    }
}
