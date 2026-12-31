package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.Circles;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.CardSource;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_core.spellcraft.deck.Origin;
import io.redspace.ironsspellbooks.api.events.InscribeSpellEvent;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.item.Scroll;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Iron's Spells' named spells in the deck and the circles (docs/progression/spellcraft.md, Cards and decks, Circles).
 * <ul>
 *   <li><b>Named cards.</b> An Iron's scroll laid on a wand is a named card: its one spell at its level. A scroll of a
 *   spell its holder hasn't learned is a found card, so it has charges; one of a spell they know has none (#3041), and
 *   read by hand it isn't used up ({@code mixin/compat/irons/KnownScrollKeptMixin}). It goes off through Iron's own
 *   cast ({@code castSpell}) and draws on the one bar.</li>
 *   <li><b>Casting.</b> A spellbook or imbued cast beyond the caster's Channeling circle is refused at Iron's pre-cast.
 *   Scrolls are exempt: anyone can read one, which is how a mage hands a spell to a friend.</li>
 *   <li><b>Writing.</b> Inscribing a spell into a spellbook beyond the caster's Arcana circle is refused.</li>
 *   <li><b>Card pages.</b> A spellbook page holding another mod's card (an Ars sentence) is a {@link PageSpell}; its
 *   cast is gated by the card's own circle ({@link IronsTomes}, #735).</li>
 * </ul>
 */
public final class IronsCards implements CardSource {

    static void init() {
        DeckRuntime.source(new IronsCards());
        NeoForge.EVENT_BUS.addListener(IronsCards::preCast);
        NeoForge.EVENT_BUS.addListener(IronsCards::inscribe);
    }

    /** A spell's circle at a level: its rarity there, and whether the level is in that rarity's upper half. */
    public static int circle(AbstractSpell spell, int level) {
        return Circles.ofNamed(spell.getRarity(level).getValue(), upper(spell, level));
    }

    /** Whether {@code level} is in the upper half of the levels {@code spell} has at that level's rarity. */
    static boolean upper(AbstractSpell spell, int level) {
        SpellRarity r = spell.getRarity(level);
        SpellRarity[] all = SpellRarity.values();
        int next = r.ordinal() + 1;
        int highest = next < all.length && all[next].getValue() <= spell.getMaxRarity()
                ? spell.getMinLevelForRarity(all[next]) - 1 : spell.getMaxLevel();
        return Circles.upperHalf(level, spell.getMinLevelForRarity(r), highest);
    }

    /** The one spell on an Iron's scroll, if it carries one (also read by {@link ScrollUnravel}). */
    static Optional<SpellData> scrollSpell(ItemStack stack) {
        if (!(stack.getItem() instanceof Scroll) || !ISpellContainer.isSpellContainer(stack)) return Optional.empty();
        SpellData d = ISpellContainer.get(stack).getSpellAtIndex(0);
        return d == null || d == SpellData.EMPTY || d.getSpell() == SpellRegistry.none() ? Optional.empty() : Optional.of(d);
    }

    @Override
    public Optional<Card.Payload> read(ItemStack card) {
        return scrollSpell(card).map(d -> {
            AbstractSpell s = d.getSpell();
            School school = IronsSpellcraft.school(s.getSchoolType()).orElse(School.EVOCATION);
            return new Card.Named(s.getSpellId(), school, s.getRarity(d.getLevel()).getValue(), upper(s, d.getLevel()));
        });
    }

    @Override
    public com.cybersicilian.exile.rules.spellcraft.WandLoad.Demand demand(ItemStack stack,Card.Payload card,float burn) {
        int cost=scrollSpell(stack).map(d -> d.getSpell().getManaCost(d.getLevel())).orElse(0);
        return com.cybersicilian.exile.rules.spellcraft.WandLoad.nativeCard(card,Vessel.burned(burn,cost));
    }

    /** With no holder to ask, a scroll is a found card. */
    @Override
    public boolean found(ItemStack card) { return true; }

    /** A scroll is found, with charges, unless its holder has learned its spell (Ian, 2026-12-11, #3041). */
    @Override
    public boolean found(ServerPlayer holder, ItemStack card) { return !knows(holder, card); }

    /**
     * Whether {@code p} has learned {@code spell}: it is on their own Iron's learned list (unravelling puts it there).
     * Not Iron's {@code isSpellLearned}, which is true for every spell that needs no learning.
     */
    public static boolean knows(ServerPlayer p, AbstractSpell spell) {
        var synced = MagicData.getPlayerMagicData(p).getSyncedData();
        return ((com.cybersicilian.exile_core.mixin.compat.irons.LearnedSpellsAccess) synced).exile$learned()
                .learnedSpells.contains(spell.getSpellResource());
    }

    /** Whether {@code scroll} is an Iron's scroll of a spell {@code p} has learned: it spends neither itself nor a charge. */
    public static boolean knows(ServerPlayer p, ItemStack scroll) {
        return scrollSpell(scroll).map(d -> knows(p, d.getSpell())).orElse(false);
    }

    /** The scroll's spell, when its reader hasn't learned it (a found wand's unravelling, #3042). */
    @Override
    public java.util.List<String> unknown(ServerPlayer learner, ItemStack card) {
        return scrollSpell(card).map(SpellData::getSpell).filter(s -> !knows(learner, s))
                .map(s -> java.util.List.of(s.getSpellId())).orElse(java.util.List.of());
    }

    /** Puts the scroll's spell on its reader's Iron's learned list, as {@link ScrollUnravel} does for a lone scroll. */
    @Override
    public void teach(ServerPlayer learner, ItemStack card) {
        scrollSpell(card).ifPresent(d -> MagicData.getPlayerMagicData(learner).getSyncedData().learnSpell(d.getSpell()));
    }

    /** A scroll of a random enabled spell, at the lowest level of a rarity it has, no rarer than {@code highestRarity}. */
    @Override
    public Optional<ItemStack> roll(net.minecraft.util.RandomSource random, int highestRarity) {
        java.util.List<AbstractSpell> spells = SpellRegistry.getEnabledSpells().stream()
                .filter(s -> s.getMinRarity() <= highestRarity && !(s instanceof PageSpell)).toList();
        if (spells.isEmpty()) return Optional.empty();
        AbstractSpell spell = spells.get(random.nextInt(spells.size()));
        int top = Math.min(highestRarity, spell.getMaxRarity());
        int rarity = spell.getMinRarity() + random.nextInt(top - spell.getMinRarity() + 1);
        int level = spell.getMinLevelForRarity(SpellRarity.values()[rarity]);
        ItemStack s = new ItemStack(io.redspace.ironsspellbooks.registries.ItemRegistry.SCROLL.get());
        ISpellContainer.set(s, ISpellContainer.createScrollContainer(spell, level, s));
        return Optional.of(s);
    }

    @Override
    public boolean fire(ServerPlayer caster, ItemStack card, Origin origin) {
        Optional<SpellData> d = scrollSpell(card);
        if (d.isEmpty()) return false;
        AbstractSpell s = d.get().getSpell();
        int level = d.get().getLevel();
        // A charged staff's Empowered levels raise the spell (to its highest) for free: it costs the scroll's own level.
        int cast = Math.min(s.getMaxLevel(), level + DeckRuntime.empowered());
        float burn = DeckRuntime.burn();
        int cost = Vessel.burned(burn, s.getManaCost(level));
        if (Spellcraft.body().mana(caster) < cost && !caster.isCreative()) return false;
        float before = Spellcraft.body().mana(caster);
        s.castSpell(caster.serverLevel(), cast, caster, CastSource.SPELLBOOK, false);
        if (cast == level) settleBurn(caster, before, burn);
        else settleTo(caster, before, cost);
        return true;
    }

    /**
     * Iron's cast charges its own cost; a vessel's binding wants {@code burn} of it (#736), so the difference goes back
     * on the bar (or, for a burn over 1, comes off it). Measured from the bar, so whatever Iron's charged is what burns.
     */
    static void settleBurn(ServerPlayer caster, float before, float burn) {
        if (burn == 1f || caster.isCreative()) return;
        float spent = before - Spellcraft.body().mana(caster);
        if (spent <= 0) return;
        Spellcraft.body().addMana(caster, spent - Vessel.burned(burn, spent));
    }

    /** Whatever Iron's charged for a raised cast, the bar ends {@code cost} below where it was. */
    static void settleTo(ServerPlayer caster, float before, int cost) {
        if (caster.isCreative()) return;
        Spellcraft.body().addMana(caster, (before - cost) - Spellcraft.body().mana(caster));
    }

    private static void preCast(SpellPreCastEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        CastSource src = e.getCastSource();
        if (src == CastSource.SPELLBOOK && Characters.has(p, CharacterVerbs.TOMELESS)) {   // a Runehand reads no tome
            e.setCanceled(true);
            Cue.no(p, Why.WRONG_TOOL);
            return;
        }
        if (src == CastSource.SCROLL || src == CastSource.COMMAND || src == CastSource.MOB) return;
        AbstractSpell s = SpellRegistry.getSpell(ResourceLocation.parse(e.getSpellId()));
        if (s instanceof PageSpell page) {   // a card page of a tome (#735): gated by the card on it, not by the stand-in
            if (!IronsTomes.mayCast(p, page)) e.setCanceled(true);
            return;
        }
        if (s != null && s != SpellRegistry.none() && !CircleGate.mayCast(p, circle(s, e.getSpellLevel()))) e.setCanceled(true);
    }

    private static void inscribe(InscribeSpellEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        SpellData d = e.getSpellData();
        if (d == null || d.getSpell() == SpellRegistry.none()) return;
        if (!CircleGate.mayWrite(p, circle(d.getSpell(), d.getLevel()))
                || !IronsSpellcraft.school(d.getSpell().getSchoolType()).map(s -> CircleGate.mayBind(p, s)).orElse(true)) {
            e.setCanceled(true);
        }
    }
}
