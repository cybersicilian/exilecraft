package com.cybersicilian.exile_core.compat.ars;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expect;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.cybersicilian.exile.rules.spellcraft.DeckCard;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.hollingsworth.arsnouveau.api.event.SpellCastEvent;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectLightning;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

/** The Ars halves of the deck and circle GameTests (#552); loaded only with Ars (-PwithMagic). */
public final class ArsDeckChecks {
    private ArsDeckChecks() {}

    /** Ars casts that went through (not cancelled) since the counter was last zeroed. */
    private static int casts;

    static {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (SpellCastEvent e) -> {
            if (!e.isCanceled()) casts++;
        });
    }

    static ItemStack parchment(Spell spell) {
        ItemStack s = new ItemStack(ItemsRegistry.SPELL_PARCHMENT.get());
        SpellCasterRegistry.from(s).setSpell(spell).saveToStack(s);
        return s;
    }

    /** A tier III sentence (circle 5) is refused at Channeling 1; a Twin wand of two Harm bolts casts both. */
    public static void arsCirclesAndATwinWand(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-ars-deck");
        Spell bolt = new Spell(MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        Spell storm = new Spell(MethodProjectile.INSTANCE, EffectLightning.INSTANCE);
        expect(1, ArsCards.circle(bolt), "a Harm bolt's circle");
        expect(5, ArsCards.circle(storm), "a Lightning bolt's circle");

        SpellCastEvent big = new SpellCastEvent(storm, new SpellContext(h.getLevel(), storm, p, new PlayerCaster(p)));
        NeoForge.EVENT_BUS.post(big);
        expectTrue(big.isCanceled(), "a circle-5 sentence at Channeling 1 is refused");

        Spellcraft.body().addMana(p, Spellcraft.body().maxMana(p));
        ArsSpellcraft.mirror(p);
        ItemStack w = new ItemStack(DeckItems.WAND.get());
        DeckRuntime.store(w, List.of(DeckItems.deckCard(DeckCard.TWIN), parchment(bolt), parchment(bolt)));
        casts = 0;
        DeckRuntime.Played r = DeckRuntime.play(p, w, DeckRuntime.TEST_WAND);
        expectTrue(r.outcome() == DeckRuntime.Outcome.CAST, "the wand cast: " + r);
        expect(2, casts, "Ars casts that went off");
        h.succeed();
    }

    /**
     * A charged staff on an Ars card (#2460): two Empowered levels put two Amplifies after the first effect, and the
     * cast costs what the written sentence costs.
     */
    public static void arsChargedCardAmplifiesForFree(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-ars-charge");
        Spell bolt = new Spell(MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        Spell amped = ArsCards.empowered(bolt, 2);
        int amplifies = 0;
        for (var part : amped.recipe()) if (part == com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify.INSTANCE) amplifies++;
        expect(2, amplifies, "Amplifies added");
        expectTrue(amped.getCost() > bolt.getCost(), "the amplified sentence costs more as written");
        ArsSpellcraft.mirror(p);
        float plain = spent(p, bolt, 0), charged = spent(p, bolt, 2);
        expectTrue(Math.abs(plain - charged) < 0.01f, "the charge was free: " + charged + " against " + plain);
        h.succeed();
    }

    private static float spent(ServerPlayer p, Spell spell, int empowered) {
        Spellcraft.body().addMana(p, Spellcraft.body().maxMana(p));
        float before = Spellcraft.body().mana(p);
        ItemStack w = new ItemStack(DeckItems.WAND.get());
        DeckRuntime.store(w, List.of(parchment(spell)));
        DeckRuntime.Played r = DeckRuntime.play(p, w, DeckRuntime.TEST_WAND, empowered);
        expectTrue(r.outcome() == DeckRuntime.Outcome.CAST, "the wand cast: " + r);
        return before - Spellcraft.body().mana(p);
    }
}
