package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.Flight;
import com.cybersicilian.exile.rules.spellcraft.Weave;
import com.cybersicilian.exile_core.power.thaumic.LensSpell;
import com.cybersicilian.exile_core.spellcraft.deck.Sentries;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.cybersicilian.exile_core.power.thaumic.LensSpell.Delivery;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.common.items.SpellBook;
import com.hollingsworth.arsnouveau.common.items.SpellParchment;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class ArsLens {
    private ArsLens() {}

    private static final ThreadLocal<SpellContext> LAUNCH = new ThreadLocal<>();

    static boolean launching(ServerPlayer caster, SpellContext context) {
        return context != null && Sentries.is(caster) && LAUNCH.get() == context;
    }

    public static LensSpell read(ItemStack stack, ServerPlayer writer) {
        boolean book = stack.getItem() instanceof SpellBook;
        if (!book && !(stack.getItem() instanceof SpellParchment)) return null;
        var caster = SpellCasterRegistry.from(stack);
        if (caster == null || book && caster.isSpellHidden()) return null;
        var spell = caster.getSpell();
        if (spell == null || !Spellforge.valid(spell) || spell.unsafeList().stream().anyMatch(word -> !word.isEnabled()))
            return null;
        var cards = new ArsCards();
        if (writer != null && book && !Spellforge.learned(writer, stack, spell)) return null;
        if (writer != null && !book && !writer.isCreative()) {
            var known = com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry.getPlayerDataCap(writer);
            if (known == null || !new com.hollingsworth.arsnouveau.common.spell.validation.GlyphKnownValidator(known)
                    .validate(new java.util.ArrayList<>(spell.unsafeList())).isEmpty()) return null;
        }
        if (writer != null && ArsSpellcraft.schools(spell).stream().anyMatch(s -> !CircleGate.mayBind(writer, s)))
            return null;
        String name = spell.name().isBlank() ? spell.getDisplayString() : spell.name();
        if (book && spell.getCastMethod() instanceof MethodProjectile) {
            var bound = BoundSpell.read(stack).orElse(null);
            if (bound != null && (!bound.program().flight().equals(Flight.DEFAULT) || !bound.seals().isEmpty())) {
                if (!bound.learned(writer, stack)) return null;
                var bolt = Spellforge.carrier(spell, bound.program().flight());
                var weave = Weave.decode(bound.program().weave()).orElse(null);
                int circle = weave == null ? bolt.circle() : Spellforge.circle(bolt, caster, weave);
                long price = weave == null ? bolt.cost() : Spellforge.maximum(bolt, caster, weave, bound.appraisal());
                if (price > Integer.MAX_VALUE || circle > com.cybersicilian.exile.rules.spellcraft.Circles.MAX) return null;
                var source = stack.copyWithCount(1);
                return new LensSpell(source, name, Math.max(1, (int) price), circle, 20, Delivery.PROJECTILE,
                        (p, origin) -> launch(p, source.copy()));
            }
        }
        var page = new ItemStack(ItemsRegistry.SPELL_PARCHMENT.get());
        SpellCasterRegistry.from(page).setSpell(spell).saveToStack(page);
        Delivery delivery = spell.getCastMethod() instanceof MethodProjectile ? Delivery.PROJECTILE
                : spell.getCastMethod() instanceof MethodSelf ? Delivery.SELF : Delivery.HIT;
        return new LensSpell(page, name, Math.max(1, spell.getCost()), ArsCards.circle(spell), 20, delivery,
                (p, origin) -> cards.fire(p, page.copy(), origin));
    }

    /** Give the flight and impact listeners the spell's own immutable book snapshot only for this launch. */
    private static boolean launch(ServerPlayer caster, ItemStack book) {
        var spell = SpellCasterRegistry.from(book).getSpell();
        var context = new SpellContext(caster.serverLevel(), spell, caster, new PlayerCaster(caster), book);
        var outer = LAUNCH.get();
        LAUNCH.set(context);
        try {
            ArsSpellcraft.mirror(caster);
            return new SpellResolver(context).onCast(book, caster.serverLevel());
        } finally {
            if (outer == null) LAUNCH.remove();
            else LAUNCH.set(outer);
        }
    }
}
