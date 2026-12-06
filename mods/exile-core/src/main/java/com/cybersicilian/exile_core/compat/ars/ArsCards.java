package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.cybersicilian.exile_core.spellcraft.deck.CardSource;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_core.spellcraft.deck.Follows;
import com.cybersicilian.exile_core.spellcraft.deck.Origin;
import com.hollingsworth.arsnouveau.api.event.ScribesTableInteractEvent;
import com.hollingsworth.arsnouveau.api.event.SpellCastEvent;
import com.hollingsworth.arsnouveau.api.event.SpellProjectileHitEvent;
import com.hollingsworth.arsnouveau.api.item.IScribeable;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.AbstractCaster;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.common.items.SpellParchment;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Ars Nouveau's sentences in the deck and the circles (docs/progression/spellcraft.md, Sentences, Cards and decks,
 * Circles).
 * <ul>
 *   <li><b>Sentence cards.</b> A written spell parchment laid on a wand is a sentence card. Its words are the
 *   writer's own, so it has no charges. From the caster it is cast as Ars casts it; from another point (a Trigger's
 *   hit) a projectile sentence flies on from there and any other resolves on what was struck.</li>
 *   <li><b>Casting.</b> A player's sentence beyond their Channeling circle is refused (Ars' cast event).</li>
 *   <li><b>Writing.</b> Copying a sentence at the scribe's table beyond the writer's Arcana circle is refused.</li>
 *   <li>Ars' own projectile hits reach {@link Follows}, for Triggers riding on a sentence.</li>
 * </ul>
 */
public final class ArsCards implements CardSource {

    static void init() {
        DeckRuntime.source(new ArsCards());
        NeoForge.EVENT_BUS.addListener(ArsCards::onCast);
        NeoForge.EVENT_BUS.addListener(ArsCards::onScribe);
        NeoForge.EVENT_BUS.addListener((SpellProjectileHitEvent e) -> Follows.impact(e.getProjectile(), e.getHitResult()));
    }

    /** What the rules see of a sentence: its highest glyph tier, how many inflections, the schools of its words. */
    public static Card.Sentence card(Spell spell) {
        int tier = 1, inflections = 0;
        for (AbstractSpellPart part : spell.recipe()) {
            tier = Math.max(tier, Math.min(3, part.getConfigTier().value));
            if (part instanceof AbstractAugment) inflections++;
        }
        return new Card.Sentence(tier, inflections, ArsSpellcraft.schools(spell));
    }

    /** A sentence's circle ({@code Circles.ofSentence}). */
    public static int circle(Spell spell) { return card(spell).circle(); }

    private static Optional<Spell> sentence(ItemStack stack) {
        if (!(stack.getItem() instanceof SpellParchment)) return Optional.empty();
        AbstractCaster<?> caster = SpellCasterRegistry.from(stack);
        Spell spell = caster == null ? null : caster.getSpell();
        return spell == null || spell.size() == 0 ? Optional.empty() : Optional.of(spell);
    }

    @Override
    public Optional<Card.Payload> read(ItemStack card) {
        return sentence(card).map(ArsCards::card);
    }

    /** Ars sends a projectile from the caster (the runtime moves it) and resolves anything else on the origin's target. */
    @Override
    public boolean placesItself() { return true; }

    @Override
    public boolean fire(ServerPlayer caster, ItemStack card, Origin origin) {
        Optional<Spell> spell = sentence(card);
        if (spell.isEmpty()) return false;
        SpellResolver r = new SpellResolver(new SpellContext(caster.serverLevel(), spell.get(), caster,
                new PlayerCaster(caster), card));
        if (origin.atCaster() || spell.get().getCastMethod() instanceof MethodProjectile) {
            return r.onCast(card, caster.serverLevel());
        }
        if (!r.canCast(caster) || r.postEvent().isCanceled()) return false;
        r.onResolveEffect(caster.serverLevel(), origin.target());
        r.expendMana();
        return true;
    }

    private static void onCast(SpellCastEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.spell != null && !CircleGate.mayCast(p, circle(e.spell))) {
            e.setCanceled(true);
        }
    }

    /** A spell book (or written parchment) used on a table holding something to write onto. */
    private static void onScribe(ScribesTableInteractEvent e) {
        if (!(e.player instanceof ServerPlayer p) || e.tile == null) return;
        if (!(e.tile.getStack().getItem() instanceof IScribeable) || !SpellCasterRegistry.hasCaster(e.stack)) return;
        Spell spell = SpellCasterRegistry.from(e.stack).getSpell();
        if (spell == null || spell.size() == 0 || CircleGate.mayWrite(p, circle(spell))) return;
        e.result = ItemInteractionResult.FAIL;
        e.setCanceled(true);
    }
}
