package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_core.spellcraft.deck.Tomes;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.ISpellContainerMutable;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.item.SpellBook;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Iron's spellbooks as tomes that hold cards (docs/progression/spellcraft.md, Vessels; #735). Iron's spells are a
 * spellbook's pages as they always were. A card Iron's cannot hold (an Ars sentence card) takes a page through a
 * stand-in spell, {@link PageSpell}: the card itself is kept on the book ({@link Tomes}), and the stand-in sits in
 * Iron's own page list, so the spell wheel turns to it and the cast key casts it like any page. An Iron's scroll is
 * not set on a page this way: its spell is inscribed at Iron's own table.
 *
 * <p>Written against Iron's Spells 3.16.4 without its jar on this machine: {@code SpellRegistry.SPELL_REGISTRY_KEY},
 * the mutable container ({@code mutableCopy}, {@code addSpell}, {@code removeSpell}, {@code toImmutable}),
 * {@code ISpellContainer.create} and {@code Utils.getPlayerSpellbookStack} are from memory of its API; the rest is
 * used as the code beside this uses it.
 */
public final class IronsTomes implements Tomes.Book {
    private IronsTomes() {}

    private static final DeferredRegister<AbstractSpell> SPELLS =
            DeferredRegister.create(SpellRegistry.SPELL_REGISTRY_KEY, ExileCore.MODID);
    /** The stand-in of each page place. */
    private static final List<DeferredHolder<AbstractSpell, PageSpell>> PAGES = new ArrayList<>();

    static {
        for (int place = 0; place < Tomes.MOST; place++) {
            int at = place;
            PAGES.add(SPELLS.register(PageSpell.name(place), () -> new PageSpell(at)));
        }
    }

    /** With Iron's loaded ({@code Spellcraft.init}): registers the stand-ins and Iron's books as tomes. */
    public static void register(IEventBus modBus) {
        SPELLS.register(modBus);
        Tomes.book(new IronsTomes());
    }

    /** The stand-in spell of page place {@code place}. */
    public static PageSpell page(int place) { return PAGES.get(place).get(); }

    @Override
    public boolean is(ItemStack stack) { return stack.getItem() instanceof SpellBook; }

    /** The book's page list; a book that has never been opened gets its empty one. */
    private static ISpellContainer container(ItemStack tome) {
        if (ISpellContainer.isSpellContainer(tome)) return ISpellContainer.get(tome);
        return ISpellContainer.create(((SpellBook) tome.getItem()).getMaxSpellSlots(), true, true);
    }

    @Override
    public boolean shows(ItemStack tome, int place) {
        return container(tome).getIndexForSpell(page(place)) >= 0;
    }

    @Override
    public boolean open(ItemStack tome, int place) {
        if (shows(tome, place)) return true;
        ISpellContainerMutable pages = container(tome).mutableCopy();
        if (!pages.addSpell(page(place), 1, false)) return false;   // every page of the book is taken
        ISpellContainer.set(tome, pages.toImmutable());
        return true;
    }

    @Override
    public void close(ItemStack tome, int place) {
        ISpellContainer book = container(tome);
        // A card page can follow ordinary spells or an empty slot. Iron's 3.16.4 removeSpell
        // stops at the first non-match. Resolve the stand-in's actual slot before removing it.
        int index = book.getIndexForSpell(page(place));
        if (index < 0) return;
        ISpellContainerMutable pages = book.mutableCopy();
        if (pages.removeSpellAtIndex(index)) ISpellContainer.set(tome, pages.toImmutable());
    }

    /**
     * The tome {@code p} casts {@code page} from: the spellbook in a hand, then the one worn in the spellbook slot,
     * whichever first holds a card at the page's place.
     */
    static ItemStack tome(ServerPlayer p, PageSpell page) {
        if (holds(p.getMainHandItem(), page)) return p.getMainHandItem();
        if (holds(p.getOffhandItem(), page)) return p.getOffhandItem();
        ItemStack worn = Utils.getPlayerSpellbookStack(p); // null when the spellbook slot is empty
        return holds(worn, page) ? worn : ItemStack.EMPTY;
    }

    private static boolean holds(ItemStack stack, PageSpell page) {
        return stack != null && stack.getItem() instanceof SpellBook && !Tomes.page(stack, page.place()).isEmpty();
    }

    /**
     * Whether {@code p} may cast {@code page}: there is a card at its place, and the card's own circle is within their
     * Channeling ({@link CircleGate#mayCast}, which gives the refusal's cue). An empty page gets the empty knock.
     */
    static boolean mayCast(ServerPlayer p, PageSpell page) {
        ItemStack card = Tomes.page(tome(p, page), page.place());
        if (!(DeckRuntime.card(card).orElse(null) instanceof Card.Payload payload)) {
            Cue.no(p, Why.EMPTY);
            return false;
        }
        return CircleGate.mayCast(p, payload.circle());
    }

    /** The stand-in went off: plays the card at its place in the caster's tome. */
    static boolean cast(ServerPlayer p, PageSpell page) {
        ItemStack tome = tome(p, page);
        return !tome.isEmpty() && Tomes.cast(p, tome, page.place());
    }
}
