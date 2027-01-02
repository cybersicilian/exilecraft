package com.cybersicilian.exile_core.compat.ars;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expect;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile.rules.spellcraft.DeckCard;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import com.cybersicilian.exile_core.compat.irons.IronsTomes;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_core.spellcraft.deck.Tomes;
import com.hollingsworth.arsnouveau.api.event.SpellCastEvent;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectLight;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectLightning;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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

    /** Use the same table interactions as a player. The writer can copy a spell above their casting range. */
    public static void copyFromBook(GameTestHelper h) {
        var defaults = GlyphRegistry.getDefaultStartingSpells();
        expectTrue(defaults.contains(MethodProjectile.INSTANCE) && defaults.contains(EffectHarm.INSTANCE),
                "both words of the first spell are available in a fresh book");
        var p = caster(h, "deck-scribe");
        ArsStationChecks.placeScribes(h);
        var table = ArsStationChecks.scribesTable(h);
        var blank = BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:blank_parchment"));
        useTable(p, table.getBlockPos(), new ItemStack(blank), false);
        expectTrue(table.getStack().is(blank), "blank on the table");
        var book = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:archmage_spell_book")));
        SpellCasterRegistry.from(book).setSpell(new Spell(MethodProjectile.INSTANCE, EffectLightning.INSTANCE)).saveToStack(book);
        useTable(p, table.getBlockPos(), book, true);
        expectTrue(table.getStack().is(ItemsRegistry.SPELL_PARCHMENT.get())
                && DeckRuntime.card(table.getStack()).orElse(null) instanceof Card.Sentence lightning
                && lightning.circle() == 5, "a new scribe can copy a circle-five spell");

        table.setStack(new ItemStack(blank));
        book = new ItemStack(ItemsRegistry.NOVICE_SPELLBOOK.get());

        SpellCasterRegistry.from(book).setSpell(new Spell(MethodProjectile.INSTANCE, EffectHarm.INSTANCE)).saveToStack(book);
        useTable(p, table.getBlockPos(), book, true);
        var registry = h.getLevel().registryAccess();
        var copy = ItemStack.parseOptional(registry, (CompoundTag) table.getStack().save(registry));
        expectTrue(copy.is(ItemsRegistry.SPELL_PARCHMENT.get()) && DeckRuntime.card(copy).orElse(null)
                instanceof Card.Sentence sentence && sentence.circle() == 1, "a written Harm Bolt survives saving");
        expectTrue(SpellCasterRegistry.from(book).getSpell().serializeRecipe().equals(
                List.of(MethodProjectile.INSTANCE.getRegistryName(), EffectHarm.INSTANCE.getRegistryName())),
                "the book still holds Harm");
        Spellcraft.body().addMana(p, Spellcraft.body().maxMana(p));
        expectTrue(DeckRuntime.page(p, copy), "the saved parchment casts");
        h.succeed();
    }

    private static void useTable(ServerPlayer p, BlockPos at, ItemStack held, boolean sneak) {
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        p.setShiftKeyDown(sneak);
        try {
            p.gameMode.useItemOn(p, p.serverLevel(), held, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.45, 0), Direction.UP, at, false));
        } finally {
            p.setShiftKeyDown(false);
        }
    }

    /** Touch uses the book's hit result. No projectile is spawned even when the cast works. */
    public static void touchTargets(GameTestHelper h) {
        ServerPlayer p = caster(h, "deck-touch");
        p.setYRot(0);
        p.setYHeadRot(0);
        p.setXRot(0);
        var bar = Spellcraft.body();
        bar.addMana(p, bar.maxMana(p));
        float before = bar.mana(p);
        Spell harm = new Spell(MethodTouch.INSTANCE, EffectHarm.INSTANCE);
        expectTrue(!DeckRuntime.page(p, parchment(harm)), "no target in reach");
        expect(before, bar.mana(p), "an empty-air Touch is free");

        var mob = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 4));
        float health = mob.getHealth();
        expectTrue(DeckRuntime.page(p, parchment(harm)) && mob.getHealth() < health, "Touch Harm hit the creature");
        expectTrue(bar.mana(p) < before, "the hit costs Resonance");
        mob.discard();

        var wall = new BlockPos(1, 3, 4);
        h.setBlock(wall, Blocks.STONE);
        var face = h.absolutePos(wall.north());
        var wand = new ItemStack(DeckItems.WAND.get());
        DeckRuntime.store(wand, List.of(parchment(new Spell(MethodTouch.INSTANCE, EffectLight.INSTANCE))));
        expect(1, DeckRuntime.play(p, wand, DeckRuntime.TEST_WAND).fired(), "the instant light spell counted");
        var state = h.getLevel().getBlockState(face);
        expectTrue(!state.isAir() && state.getLightEmission(h.getLevel(), face) > 0, "a light on the wall");
        h.succeed();
    }

    static ItemStack parchment(Spell spell) {
        ItemStack s = new ItemStack(ItemsRegistry.SPELL_PARCHMENT.get());
        SpellCasterRegistry.from(s).setSpell(spell).saveToStack(s);
        return s;
    }

    /** A tier III sentence (circle 5) works at Channeling 1; a Twin wand of two Harm bolts casts both. */
    public static void arsCirclesAndATwinWand(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-ars-deck");
        Spell bolt = new Spell(MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        Spell storm = new Spell(MethodProjectile.INSTANCE, EffectLightning.INSTANCE);
        expect(1, ArsCards.circle(bolt), "a Harm bolt's circle");
        expect(5, ArsCards.circle(storm), "a Lightning bolt's circle");

        SpellCastEvent big = new SpellCastEvent(storm, new SpellContext(h.getLevel(), storm, p, new PlayerCaster(p)));
        NeoForge.EVENT_BUS.post(big);
        expectTrue(!big.isCanceled(), "a Circle V sentence at Channeling 1");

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
     * Tomes hold cards as pages (#735): a Harm parchment set on a page of an Iron's spellbook becomes a page of the
     * book; casting that page sends the sentence off and spends Resonance on the one bar; a tier III sentence on a
     * page (circle 5) works at Channeling 1, at Iron's pre-cast and at the page itself; and the last card page
     * comes back off the tome whole.
     */
    public static void aParchmentOnATomePageCasts(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-tome-page");
        Spell bolt = new Spell(MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        Spell storm = new Spell(MethodProjectile.INSTANCE, EffectLightning.INSTANCE);
        ItemStack tome = new ItemStack(io.redspace.ironsspellbooks.registries.ItemRegistry.IRON_SPELL_BOOK.get());
        expectTrue(Tomes.of(tome) != null, "an Iron's spellbook is a tome");
        expectTrue(Tomes.add(tome, DeckItems.deckCard(DeckCard.TWIN)) < 0, "a deck card is no page: a tome has no deck");
        expect(0, Tomes.add(tome, parchment(bolt)), "the Harm parchment's page place");
        var slots = io.redspace.ironsspellbooks.api.spells.ISpellContainer.get(tome).getActiveSpells();
        expect(1, slots.size(), "pages of the book in use");
        expectTrue(slots.get(0).getSpell() == IronsTomes.page(0), "the book's page is the stand-in for place 0");

        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tome);
        Spellcraft.body().addMana(p, Spellcraft.body().maxMana(p));
        ArsSpellcraft.mirror(p);
        float before = Spellcraft.body().mana(p);
        casts = 0;
        var page = IronsTomes.page(0);
        var pre = new io.redspace.ironsspellbooks.api.events.SpellPreCastEvent(p, page.getSpellId(), 1,
                page.getSchoolType(), io.redspace.ironsspellbooks.api.spells.CastSource.SPELLBOOK);
        NeoForge.EVENT_BUS.post(pre);
        expectTrue(!pre.isCanceled(), "a circle-1 page at Channeling 1 goes through Iron's pre-cast");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var empty = new io.redspace.ironsspellbooks.api.events.SpellPreCastEvent(p, page.getSpellId(), 1,
                page.getSchoolType(), io.redspace.ironsspellbooks.api.spells.CastSource.SPELLBOOK);
        NeoForge.EVENT_BUS.post(empty);
        expectTrue(empty.isCanceled(), "no held or worn tome refuses without throwing");
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, tome);
        page.castSpell(h.getLevel(), 1, p, io.redspace.ironsspellbooks.api.spells.CastSource.SPELLBOOK, false);
        ArsSpellcraft.mirror(p);
        expect(1, casts, "Ars casts that went off from the page");
        expectTrue(Spellcraft.body().mana(p) < before, "the page spent Resonance on the one bar: "
                + Spellcraft.body().mana(p) + " of " + before);

        expect(1, Tomes.add(tome, parchment(storm)), "the Lightning parchment's page place");
        var high = IronsTomes.page(1);
        var ready = new io.redspace.ironsspellbooks.api.events.SpellPreCastEvent(p, high.getSpellId(), 1,
                high.getSchoolType(), io.redspace.ironsspellbooks.api.spells.CastSource.SPELLBOOK);
        NeoForge.EVENT_BUS.post(ready);
        expectTrue(!ready.isCanceled(), "Circle V tome page admitted at Channeling 1");
        Spellcraft.body().addMana(p, Spellcraft.body().maxMana(p));
        ArsSpellcraft.mirror(p);
        casts = 0;
        expectTrue(Tomes.cast(p, tome, 1), "the lightning page resolves");
        expect(1, casts, "one native cast from the page");

        ItemStack back = Tomes.takeLast(tome);
        expectTrue(ItemStack.isSameItemSameComponents(back, parchment(storm)), "the last card page comes back whole");
        expect(1, io.redspace.ironsspellbooks.api.spells.ISpellContainer.get(tome).getActiveSpells().size(),
                "pages of the book in use after one is taken off");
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
        expectTrue(plain > 0, "Ars spent Resonance before the next card");
        expectTrue(Math.abs(plain - charged) < 0.01f, "the charge was free: " + charged + " against " + plain);
        h.succeed();
    }

    private static float spent(ServerPlayer p, Spell spell, int empowered) {
        Spellcraft.body().addMana(p, Spellcraft.body().maxMana(p));
        float before = Spellcraft.body().mana(p);
        ItemStack w = new ItemStack(DeckItems.WAND.get());
        DeckRuntime.store(w, List.of(parchment(spell)));
        DeckRuntime.Played r = DeckRuntime.play(p, w, DeckRuntime.TEST_WAND, empowered);
        expectTrue(r.outcome() == DeckRuntime.Outcome.CAST && r.fired() == 1, "the wand cast: " + r);
        return before - Spellcraft.body().mana(p);
    }

    /** Either source can use the last of the bar. There is no player tick between the two cards. */
    public static void mixedDraw(GameTestHelper h, ItemStack scroll) {
        ServerPlayer p = caster(h, "spellcraft-mixed");
        var bar = Spellcraft.body();
        Spell spell = new Spell(MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
        float cost = spent(p, spell, 0);
        expectTrue(cost > 0, "a Harm bolt has a cost");
        for (boolean arsFirst : new boolean[]{true, false}) {
            var ars = parchment(spell);
            ItemStack w = new ItemStack(DeckItems.WAND.get());
            DeckRuntime.store(w, List.of(DeckItems.deckCard(DeckCard.TWIN),
                    arsFirst ? ars : scroll.copy(), arsFirst ? scroll.copy() : ars));
            bar.addMana(p, bar.maxMana(p));
            ArsSpellcraft.mirror(p);
            bar.addMana(p, Math.max(cost, io.redspace.ironsspellbooks.api.registry.SpellRegistry.FIREBOLT_SPELL
                    .get().getManaCost(1)) - bar.mana(p));
            var result = DeckRuntime.play(p, w, DeckRuntime.TEST_WAND);
            expect(1, result.fired(), "enough for either card alone, Ars first " + arsFirst);
            expectTrue(DeckRuntime.cards(w).get(arsFirst ? 2 : 1).has(DeckItems.CHARGES.get()) != arsFirst,
                    "only a successful scroll spent a charge");
            double settled = bar.mana(p);
            ArsSpellcraft.mirror(p);
            expect(settled, bar.mana(p), "no delayed debit");
        }
        h.succeed();
    }
}
