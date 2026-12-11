package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile.rules.spellcraft.DeckCard;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import com.cybersicilian.exile_core.spellcraft.deck.DeckItems;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Unravelling a found scroll at the Arcana bench (#1028), through the player's own use, as a right-click would: the
 * scroll is used up and its spell goes on the player's Iron's learned list; on any other block the scroll stays whole.
 * The spell is one that Iron's makes players learn, so "learned" means the unravelling taught it. A found wand
 * unravels the same way when sneak-used on the bench (#3042): its new words are learned, its other cards come back, and
 * a wand with nothing new to teach stays whole. Registered only by
 * {@code IronsResonance.tests}, when Iron's is loaded (no {@code @GameTestHolder}, as ScrollWashGameTest).
 */
@PrefixGameTestTemplate(false)
public final class ScrollUnravelGameTest {
    private ScrollUnravelGameTest() {}

    private static final BlockPos BENCH = new BlockPos(1, 1, 2);

    private static ItemStack scroll(AbstractSpell spell) {
        ItemStack s = new ItemStack(ItemRegistry.SCROLL.get());
        ISpellContainer.set(s, ISpellContainer.createScrollContainer(spell, spell.getMinLevel(), s));
        return s;
    }

    private static void use(GameTestHelper h, ServerPlayer p) {
        BlockPos at = h.absolutePos(BENCH);
        p.gameMode.useItemOn(p, h.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void unravellingAScrollTeachesItsSpell(GameTestHelper h) {
        AbstractSpell spell = SpellRegistry.getEnabledSpells().stream().filter(AbstractSpell::requiresLearning)
                .findFirst().orElse(null);
        if (spell == null) { h.succeed(); return; } // no spell to learn in this run's config
        ServerPlayer p = SpellcraftTestKit.caster(h, "exile_unravel");
        p.gameMode.changeGameModeForPlayer(GameType.CREATIVE); // the circle gate is CircleGate's own test
        MagicData.getPlayerMagicData(p).getSyncedData().forgetAllSpells();

        h.setBlock(BENCH, Blocks.OAK_PLANKS);
        p.setItemInHand(InteractionHand.MAIN_HAND, scroll(spell));
        use(h, p);
        h.assertTrue(p.getMainHandItem().is(ItemRegistry.SCROLL.get()), "planks unravelled the scroll");
        h.assertFalse(MagicData.getPlayerMagicData(p).getSyncedData().isSpellLearned(spell), "planks taught the spell");

        h.setBlock(BENCH, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        use(h, p);
        h.assertTrue(p.getMainHandItem().isEmpty(), "the scroll is still whole: " + p.getMainHandItem());
        h.assertTrue(MagicData.getPlayerMagicData(p).getSyncedData().isSpellLearned(spell),
                "unravelling did not teach " + spell.getSpellId());
        h.succeed();
    }

    /** A wand of Twin and the spell's scroll, sneak-used on the bench, teaches the spell and gives Twin back (#3042). */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void unravellingAWandTeachesItsDeck(GameTestHelper h) {
        AbstractSpell spell = SpellRegistry.getEnabledSpells().stream().filter(AbstractSpell::requiresLearning)
                .findFirst().orElse(null);
        if (spell == null) { h.succeed(); return; } // no spell to learn in this run's config
        ServerPlayer p = SpellcraftTestKit.caster(h, "exile_unravel_wand");
        p.gameMode.changeGameModeForPlayer(GameType.CREATIVE); // the circle gate is CircleGate's own test
        MagicData.getPlayerMagicData(p).getSyncedData().forgetAllSpells();
        h.setBlock(BENCH, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());

        p.setItemInHand(InteractionHand.MAIN_HAND,
                IronsDeckChecks.wand(DeckItems.deckCard(DeckCard.TWIN), scroll(spell)));
        p.setShiftKeyDown(true);   // a plain use is the bench grid's (it lays the wand on a cell)
        use(h, p);
        h.assertFalse(p.getInventory().items.stream().anyMatch(s -> s.is(DeckItems.WAND.get())), "the wand is still whole");
        h.assertTrue(MagicData.getPlayerMagicData(p).getSyncedData().isSpellLearned(spell),
                "unravelling the wand did not teach " + spell.getSpellId());
        h.assertTrue(p.getInventory().items.stream().anyMatch(s -> s.get(DeckItems.KIND.get()) == DeckCard.TWIN),
                "the Twin card did not come back");
        h.assertFalse(p.getInventory().items.stream().anyMatch(s -> s.is(ItemRegistry.SCROLL.get())),
                "the unravelled scroll came back whole");

        p.setItemInHand(InteractionHand.MAIN_HAND, IronsDeckChecks.wand(scroll(spell)));
        use(h, p);
        h.assertTrue(p.getMainHandItem().is(DeckItems.WAND.get()), "a wand with nothing new to teach came apart");
        p.setShiftKeyDown(false);
        h.succeed();
    }

    /**
     * A scroll of a spell you know stops using up charges (Ian, 2026-12-11, #3041): read by hand it isn't spent, and on
     * a wand it is no found card. Fireball needs no learning, so this also checks that "known" is the learned list
     * itself, not Iron's {@code isSpellLearned}.
     */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void aKnownScrollIsNotUsedUp(GameTestHelper h) {
        AbstractSpell spell = SpellRegistry.FIREBALL_SPELL.get();
        ServerPlayer p = SpellcraftTestKit.caster(h, "exile_known_scroll");
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);   // Iron's never spends a creative reader's scroll
        MagicData data = MagicData.getPlayerMagicData(p);
        data.getSyncedData().forgetAllSpells();

        ItemStack found = scroll(spell);
        h.assertTrue(com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime.found(p, found), "an unknown scroll has no charges");
        data.setPlayerCastingItem(found);
        io.redspace.ironsspellbooks.item.Scroll.attemptRemoveScrollAfterCast(p);
        h.assertTrue(found.isEmpty(), "reading an unknown scroll did not use it up");

        data.getSyncedData().learnSpell(spell);
        ItemStack known = scroll(spell);
        h.assertFalse(com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime.found(p, known), "a known scroll still has charges");
        data.setPlayerCastingItem(known);
        io.redspace.ironsspellbooks.item.Scroll.attemptRemoveScrollAfterCast(p);
        h.assertTrue(known.getCount() == 1, "reading a known scroll used it up");
        data.setPlayerCastingItem(ItemStack.EMPTY);
        h.succeed();
    }
}
