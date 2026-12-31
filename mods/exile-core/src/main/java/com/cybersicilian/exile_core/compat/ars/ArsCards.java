package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.WandLoad;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.hollingsworth.arsnouveau.common.items.SpellBook;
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
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.api.util.SpellUtil;
import com.hollingsworth.arsnouveau.common.capability.ANPlayerDataCap;
import com.hollingsworth.arsnouveau.common.items.SpellParchment;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentSensitive;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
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

    private static Optional<Spell> written(ItemStack card) {
        return card.getItem() instanceof SpellBook?BoundSpell.read(card).map(BoundSpell::source):sentence(card);
    }
    @Override public Optional<Card.Payload> bound(ItemStack card) {
        return BoundSpell.read(card).map(b -> card(b.source()));
    }
    @Override public boolean unlocked(ServerPlayer player,ItemStack card) {
        return !(card.getItem() instanceof SpellBook) || BoundSpell.read(card).filter(b -> b.learned(player,card)).isPresent();
    }
    @Override public WandLoad.Demand demand(ItemStack stack,Card.Payload payload,float burn) {
        if (stack.getItem() instanceof SpellBook) return BoundSpell.read(stack).orElseThrow().demand(burn);
        var spell=sentence(stack).orElseThrow();
        return WandLoad.flight((Card.Sentence)payload,com.cybersicilian.exile.rules.spellcraft.Flight.DEFAULT,
                FlightPages.traits(spell).split(),Vessel.burned(burn,spell.getCost()));
    }

    @Override
    public boolean usesSpread(ItemStack card) {
        return written(card).map(spell -> !(spell.getCastMethod() instanceof MethodTouch)).orElse(true);
    }

    @Override
    public Optional<Card.Payload> read(ItemStack card) {
        return sentence(card).map(ArsCards::card);
    }

    /** The sentence's glyphs its reader doesn't know yet, by registry name (a found wand's unravelling, #3042). */
    @Override
    public List<String> unknown(ServerPlayer learner, ItemStack card) {
        ANPlayerDataCap known = CapabilityRegistry.getPlayerDataCap(learner);
        Optional<Spell> spell = sentence(card);
        if (known == null || spell.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        for (AbstractSpellPart part : spell.get().recipe()) {
            String id = part.getRegistryName().toString();
            if (!known.knowsGlyph(part) && !out.contains(id)) out.add(id);
        }
        return out;
    }

    /** Puts every glyph of the sentence on its reader's Ars known-glyph list, and syncs it to their client. */
    @Override
    public void teach(ServerPlayer learner, ItemStack card) {
        ANPlayerDataCap known = CapabilityRegistry.getPlayerDataCap(learner);
        Optional<Spell> spell = sentence(card);
        if (known == null || spell.isEmpty()) return;
        for (AbstractSpellPart part : spell.get().recipe()) known.unlockGlyph(part);
        known.syncToClient(learner);
    }

    /** Ars sends a projectile from the caster (the runtime moves it) and resolves anything else on the origin's target. */
    @Override
    public boolean placesItself() { return true; }

    /** The mana a charged staff's free Amplifies add to the sentence being fired, taken back off its cost (#2460). */
    private static int free;

    /** What {@link ArsSpellcraft}'s cost hook takes off: the free Amplifies' share of the sentence being fired. */
    static int free() { return free; }

    @Override
    public boolean fire(ServerPlayer caster, ItemStack card, Origin origin) {
        if (card.getItem() instanceof SpellBook) {
            var link=DeckRuntime.active(caster);
            if (link==null || !link.seated(caster,card) || !unlocked(caster,card)) return false;
        }
        Optional<Spell> written = written(card);
        if (written.isEmpty()) return false;
        Spell spell = empowered(written.get(), DeckRuntime.empowered());
        // A deck can alternate between Ars and other sources several times in one tick.
        ArsSpellcraft.mirror(caster);
        int outer = free;
        free = Math.max(0, spell.getCost() - written.get().getCost());
        try {
            SpellContext context=new SpellContext(caster.serverLevel(),spell,caster,new PlayerCaster(caster),card);
            var active=DeckRuntime.active(caster);
            if (active!=null) {
                var parts=active.parts();
                if (parts.duration()>1) context.tag.putFloat(ArsSpellcraft.SUMMON_TIME,parts.duration());
                if (parts.has(com.cybersicilian.exile.rules.spellcraft.WandParts.Part.FAMILIAR_INSCRIPTION))
                    context.tag.putBoolean(ArsSpellcraft.EXTRA_ZONE,true);
                context.tag.putBoolean(ArsSpellcraft.FROM_DECK,true);
            }
            SpellResolver r = new SpellResolver(context);
            if (origin.atCaster()) return castFromHand(caster, card, spell, r);
            if (spell.getCastMethod() instanceof MethodProjectile) {
                return r.onCast(card, caster.serverLevel());
            }
            if (!r.canCast(caster) || r.postEvent().isCanceled()) return false;
            r.onResolveEffect(caster.serverLevel(), origin.target());
            r.expendMana();
            return true;
        } finally {
            free = outer;
            ArsSpellcraft.mirror(caster);
        }
    }

    /** Match Ars' book dispatch. Touch has no in-air cast, even when the player faces a target. */
    private static boolean castFromHand(ServerPlayer caster, ItemStack card, Spell spell, SpellResolver resolver) {
        boolean sensitive = spell.getBuffsAtIndex(0, caster, AugmentSensitive.INSTANCE) > 0;
        double reach = (caster.blockInteractionRange() + 0.5)*DeckRuntime.reach();
        HitResult hit = SpellUtil.rayTrace(caster, reach, 1, sensitive);
        // Ars checks entities separately. A Touch directed at a crop, log or switch must not pass through it.
        if (spell.getCastMethod() instanceof MethodTouch && hit instanceof EntityHitResult) {
            var front = caster.pick(reach, 1, sensitive);
            var eye = caster.getEyePosition();
            if (front.getType() == HitResult.Type.BLOCK
                    && eye.distanceToSqr(front.getLocation()) < eye.distanceToSqr(hit.getLocation())) hit = front;
        }
        if (hit instanceof EntityHitResult entity && entity.getEntity() instanceof LivingEntity) {
            return resolver.onCastOnEntity(card, entity.getEntity(), InteractionHand.MAIN_HAND);
        }
        if (hit instanceof BlockHitResult block && (hit.getType() == HitResult.Type.BLOCK || sensitive)) {
            return resolver.onCastOnBlock(new UseOnContext(caster, InteractionHand.MAIN_HAND, block));
        }
        return resolver.onCast(card, caster.serverLevel());
    }

    /**
     * A charged staff's Empowered levels on a sentence (#2460): that many Amplifies right after its first effect, so
     * the first word hits harder; the sentence on the parchment is unchanged.
     */
    static Spell empowered(Spell spell, int levels) {
        if (levels <= 0) return spell;
        int at = -1, i = 0;
        for (AbstractSpellPart part : spell.recipe()) {
            if (part instanceof AbstractEffect) { at = i; break; }
            i++;
        }
        if (at < 0) return spell;
        Spell.Mutable m = spell.mutable();
        for (int n = 0; n < levels; n++) m.add(at + 1, AugmentAmplify.INSTANCE);
        return m.immutable();
    }

    /**
     * A found wand's sentence (#2403): a projectile carrying one enabled effect no higher in tier than the act allows
     * (Iron's rarity 0-1 is tier 1, 2-3 tier 2, then tier 3), written on a spell parchment.
     */
    @Override
    public Optional<ItemStack> roll(net.minecraft.util.RandomSource random, int highestRarity) {
        int tier = highestRarity <= 1 ? 1 : highestRarity <= 3 ? 2 : 3;
        java.util.List<AbstractEffect> effects = com.hollingsworth.arsnouveau.api.registry.GlyphRegistry.getSpellpartMap()
                .values().stream().filter(p -> p instanceof AbstractEffect && p.isEnabled() && p.getConfigTier().value <= tier)
                .map(p -> (AbstractEffect) p).toList();
        if (effects.isEmpty()) return Optional.empty();
        ItemStack s = new ItemStack(com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry.SPELL_PARCHMENT.get());
        Spell spell = new Spell(MethodProjectile.INSTANCE, effects.get(random.nextInt(effects.size())));
        SpellCasterRegistry.from(s).setSpell(spell).saveToStack(s);
        return Optional.of(s);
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
