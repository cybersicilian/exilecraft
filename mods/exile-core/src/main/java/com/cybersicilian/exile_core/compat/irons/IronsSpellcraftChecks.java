package com.cybersicilian.exile_core.compat.irons;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expect;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile.rules.spellcraft.Concentration;
import com.cybersicilian.exile_core.alchemy.AlchemyEffects;
import com.cybersicilian.exile_core.spellcraft.Concentrating;
import com.cybersicilian.exile_core.spellcraft.FallenStars;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

/** The Iron's halves of SpellcraftGameTest; loaded only when Iron's is. */
public final class IronsSpellcraftChecks {
    private IronsSpellcraftChecks() {}

    /** The level the last Iron's cast went out at, after every listener had its say. */
    private static int lastLevel;

    static {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (SpellOnCastEvent e) -> lastLevel = e.getSpellLevel());
    }

    private static SpellBody body() { return Spellcraft.body(); }

    private static void fill(ServerPlayer p) { body().addMana(p, body().maxMana(p)); }

    /** Casts Firebolt from the spellbook; returns the Resonance it took. */
    private static float castFirebolt(GameTestHelper h, ServerPlayer p) {
        fill(p);
        float before = body().mana(p);
        SpellRegistry.FIREBOLT_SPELL.get().castSpell(h.getLevel(), 1, p, CastSource.SPELLBOOK, false);
        return before - body().mana(p);
    }

    /** Book alone, then book with a fire focus in the off hand: one level up for twice the Resonance. */
    public static void dualCastSpendsTwiceForOneLevelMore(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-dual-irons");
        AbstractSpell bolt = SpellRegistry.FIREBOLT_SPELL.get();
        int cost = bolt.getManaCost(1);
        expectTrue(cost > 0, "Firebolt costs something");

        expect(cost, castFirebolt(h, p), "Resonance a plain book cast took");
        expect(1, lastLevel, "a plain cast's level");

        TagKey<Item> fireFocus = SchoolRegistry.FIRE.get().getFocus();
        Optional<Item> focus = BuiltInRegistries.ITEM.getTag(fireFocus).flatMap(t -> t.stream().findFirst()).map(Holder::value);
        expectTrue(focus.isPresent(), "some item is a fire focus");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(focus.get()));
        expectTrue(Spellcraft.dual(p, java.util.Set.of(com.cybersicilian.exile.rules.spellcraft.School.FIRE)).isPresent(),
                focus.get() + " in the off hand dual-casts fire; its schools: " + body().focusSchools(p.getOffhandItem()));
        SpellOnCastEvent probe = new SpellOnCastEvent(p, bolt.getSpellId(), 1, cost, bolt.getSchoolType(), CastSource.SPELLBOOK);
        expectTrue(IronsSpellcraft.school(bolt.getSchoolType()).isPresent(), "Firebolt's school " + bolt.getSchoolType().getId());
        SpellOnCastEvent direct = new SpellOnCastEvent(p, bolt.getSpellId(), 1, cost, bolt.getSchoolType(), CastSource.SPELLBOOK);
        IronsSpellcraft.onCast(direct);
        expect(cost * Casting.DUAL.costMultiplier(), direct.getManaCost(), "onCast called directly");
        NeoForge.EVENT_BUS.post(probe);
        expect(cost * Casting.DUAL.costMultiplier(), probe.getManaCost(), "a dual cast event's cost after the listeners");

        expect(cost * Casting.DUAL.costMultiplier(), castFirebolt(h, p), "Resonance a dual-cast took");
        expect(1 + Casting.DUAL.extraCircle(), lastLevel, "a dual-cast's level");
        h.succeed();
    }

    /** Oakskin, then Evasion: the second self-buff ends the first. */
    public static void aSecondSelfBuffEndsTheFirst(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-buffs");
        Holder<MobEffect> oak = effect("oakskin"), evasion = effect("evasion");
        p.addEffect(new MobEffectInstance(oak, 400));
        expectTrue(Concentrating.held(p).map(s -> s.id().equals("irons_spellbooks:oakskin")).orElse(false),
                "Oakskin is held under concentration");
        p.addEffect(new MobEffectInstance(evasion, 400));
        expectTrue(!p.hasEffect(oak), "Oakskin ended when Evasion began");
        expectTrue(p.hasEffect(evasion), "Evasion is on");
        expectTrue(Concentrating.held(p).map(s -> s.kind() == Concentration.Kind.SELF_BUFF
                && s.id().equals("irons_spellbooks:evasion")).orElse(false), "Evasion is held now");
        p.removeAllEffects();
        h.succeed();
    }

    /** A fallen star refills the bar by its fixed amount; a drunk mana flask's Resonance reaches it with sickness. */
    public static void aFallenStarRefillsTheBar(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-stars");
        body().addMana(p, -body().maxMana(p));
        expect(0, body().mana(p), "an empty bar");

        ItemStack stars = new ItemStack(FallenStars.STAR.get(), 2);
        p.setItemInHand(InteractionHand.MAIN_HAND, stars);
        stars.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        expect(Casting.STAR_REFILL, body().mana(p), "the bar after one star");
        expect(1, p.getMainHandItem().getCount(), "stars left");

        AlchemyEffects.data(p).addMana(20);
        FallenStars.drainFlask(p);
        expect(Casting.STAR_REFILL + 20, body().mana(p), "the bar after a mana flask");
        expectTrue(FallenStars.sick(p), "a mana flask brings mana sickness");
        expect(Casting.SICK_DAMAGE * 10, FallenStars.afterSickness(p, 10), "a sick caster's 10 damage");

        ItemEntity star = FallenStars.drop(h.getLevel(), h.absolutePos(new BlockPos(1, 2, 1)));
        expectTrue(star.isAlive() && star.isCurrentlyGlowing(), "a star lands, glowing");
        star.discard();
        p.removeAllEffects();
        h.succeed();
    }

    private static Holder<MobEffect> effect(String path) {
        return BuiltInRegistries.MOB_EFFECT.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.MOB_EFFECT, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", path)));
    }
}
