package com.cybersicilian.exile_core.power.thaumic;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import com.cybersicilian.exile_core.spellcraft.deck.Sentries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LensSpellGameTest {
    private LensSpellGameTest() {}

    @GameTest(template = "empty", batch = "thaumic")
    public static void theLensKeepsItsOwnSpell(GameTestHelper h) {
        var player = SpellcraftTestKit.caster(h, "lens_writer");
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        h.assertTrue(LensSpell.copy(player, new ItemStack(Items.PAPER)) == null, "plain paper is not a spell");
        if (ModList.get().isLoaded("ars_nouveau")) ArsCheck.copy(h, player);
        if (ModList.get().isLoaded("irons_spellbooks")) IronCheck.copy(h, player);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "thaumic")
    public static void aPaidCastReturnsTheSentryBar(GameTestHelper h) {
        if (ModList.get().isLoaded("irons_spellbooks")) {
            var caster = Sentries.caster(h.getLevel());
            var body = Spellcraft.body();
            float before = body.mana(caster), max = body.maxMana(caster);
            int cost = (int) max + 50;
            h.assertTrue(LensSpell.paid(caster, cost, 1, () -> body.mana(caster) == cost), "full prepaid supply");
            SpellcraftTestKit.expect(before, body.mana(caster), "sentry mana");
            SpellcraftTestKit.expect(max, body.maxMana(caster), "sentry capacity");
            h.assertTrue(!LensSpell.paid(caster, cost, 1, () -> false), "failed spell");
            SpellcraftTestKit.expect(before, body.mana(caster), "mana after refusal");
        }
        h.succeed();
    }

    private static final class ArsCheck {
        static void copy(GameTestHelper h, net.minecraft.server.level.ServerPlayer player) {
            var book = new ItemStack(com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry.NOVICE_SPELLBOOK.get());
            var caster = com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry.from(book);
            var glyph = com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm.INSTANCE;
            var spell = new com.hollingsworth.arsnouveau.api.spell.Spell(
                    com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile.INSTANCE, glyph);
            caster.setSpell(spell).saveToStack(book);
            var data = LensSpell.copy(player, book);
            h.assertTrue(data != null, "a selected page engraves directly");
            caster.setSpell(new com.hollingsworth.arsnouveau.api.spell.Spell(
                    com.hollingsworth.arsnouveau.common.spell.method.MethodTouch.INSTANCE, glyph)).saveToStack(book);
            h.assertTrue(LensSpell.load(h.getLevel(), data) == null, "absent author cannot run the lens");
            var loaded = LensSpell.restore(player, data.copy());
            h.assertTrue(loaded != null && loaded.delivery() == LensSpell.Delivery.PROJECTILE
                    && loaded.cost() == spell.getCost(), "editing the book cannot edit the lens");
        }
    }

    private static final class IronCheck {
        static void copy(GameTestHelper h, net.minecraft.server.level.ServerPlayer player) {
            var spell = io.redspace.ironsspellbooks.api.registry.SpellRegistry.FIREBALL_SPELL.get();
            var scroll = new ItemStack(io.redspace.ironsspellbooks.registries.ItemRegistry.SCROLL.get());
            int level = spell.getMaxLevel();
            var container = io.redspace.ironsspellbooks.api.spells.ISpellContainer.createScrollContainer(spell, level, scroll);
            io.redspace.ironsspellbooks.api.spells.ISpellContainer.set(scroll, container);
            var data = LensSpell.copy(player, scroll);
            h.assertTrue(data != null, "an Iron's spell engraves");
            var loaded = LensSpell.restore(player, data.copy());
            h.assertTrue(loaded != null && loaded.cost() == spell.getManaCost(level)
                    && loaded.delivery() == LensSpell.Delivery.PROJECTILE, "spell level and delivery survive");
        }
    }
}
