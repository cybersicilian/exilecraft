package com.cybersicilian.exile_core.compat.ars;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expect;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.spellcraft.FallenStars;
import com.cybersicilian.exile_core.spellcraft.GlyphSchools;
import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.hollingsworth.arsnouveau.api.event.SpellDamageEvent;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.common.capability.ManaCap;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/** The Ars halves of SpellcraftGameTest; loaded only when Ars and Iron's are. */
public final class ArsSpellcraftChecks {
    private ArsSpellcraftChecks() {}

    /** A bolt of harm: Harm is an evocation word (the pack's table, which Core's dev run has no datapack for). */
    private static Spell harmBolt() {
        GlyphSchools.INSTANCE.ensure(EffectHarm.INSTANCE.getRegistryName(), School.EVOCATION);
        return new Spell(MethodProjectile.INSTANCE, EffectHarm.INSTANCE);
    }

    private static SpellResolver resolver(ServerPlayer p, ItemStack tool) {
        return new SpellResolver(new SpellContext(p.level(), harmBolt(), p, new PlayerCaster(p), tool));
    }

    /** Ars' pool mirrors the bar, and what Ars spends comes off the bar. */
    public static void arsDrawsOnTheOneBar(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-ars-bar");
        SpellBody body = Spellcraft.body();
        float max = body.maxMana(p);
        body.addMana(p, max);
        ArsSpellcraft.mirror(p);
        ManaCap cap = CapabilityRegistry.getMana(p);
        expect(max, cap.getCurrentMana(), "Ars' pool after the mirror");

        SpellResolver r = resolver(p, ItemStack.EMPTY);
        int cost = r.getExpendedCost();
        expectTrue(cost > 0, "a bolt of harm costs something");
        r.expendMana();
        expect(max - cost, body.mana(p), "another school sees the Ars cost immediately");
        ArsSpellcraft.mirror(p);
        expect(max - cost, body.mana(p), "the bar after Ars spent " + cost);
        expect(max - cost, cap.getCurrentMana(), "Ars' pool after the next mirror");

        PlayerCaster caster = new PlayerCaster(p);
        body.addMana(p, -max);
        expectTrue(!caster.enoughMana(1), "Ars reused a balance spent by another school");
        expect(0, cap.getCurrentMana(), "Ars' pool when the bar is empty");
        body.addMana(p, 1);
        expectTrue(caster.enoughMana(1), "a real refill was invisible until the next tick");
        caster.expendMana(1);
        expect(0, body.mana(p), "the body still had the last point");
        body.addMana(p, 1);
        ArsSpellcraft.mirror(p);
        expect(1, body.mana(p), "the end of the tick charged the same cast twice");
        h.succeed();
    }

    /** Ars damage rises with the caster's power in the spell's school, and falls with mana sickness. */
    public static void arsDamageScalesWithSchoolPower(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-ars-power");
        AttributeInstance evocation = p.getAttribute(io.redspace.ironsspellbooks.api.registry.AttributeRegistry.EVOCATION_SPELL_POWER);
        double base = evocation.getBaseValue();
        Pig target = h.spawn(EntityType.PIG, 1, 2, 2);
        SpellContext ctx = new SpellContext(p.level(), harmBolt(), p, new PlayerCaster(p), ItemStack.EMPTY);
        try {
            evocation.setBaseValue(1.5);
            double power = Spellcraft.body().power(p, School.EVOCATION);
            expect(10 * power, hit(p, target, ctx), "10 harm at evocation power " + power);
            p.addEffect(new MobEffectInstance(FallenStars.MANA_SICKNESS, 100));
            expect(10 * power * Casting.SICK_DAMAGE, hit(p, target, ctx), "the same, mana-sick");
        } finally {
            evocation.setBaseValue(base);
            p.removeAllEffects();
            target.discard();
        }
        h.succeed();
    }

    private static float hit(ServerPlayer p, Pig target, SpellContext ctx) {
        SpellDamageEvent.Pre e = new SpellDamageEvent.Pre(p.damageSources().magic(), p, target, 10f, ctx);
        NeoForge.EVENT_BUS.post(e);
        return e.damage;
    }

    /** A book cast costs Ars' price; with an evocation focus in the off hand it costs twice, checked and charged. */
    public static void arsDualCastCostsTwice(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-ars-dual");
        ItemStack book = new ItemStack(ItemsRegistry.NOVICE_SPELLBOOK.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, book);
        SpellResolver r = resolver(p, book);
        int check = r.getResolveCost(), charge = r.getExpendedCost();
        expectTrue(ArsSpellcraft.dual(r.spellContext).isEmpty(), "no focus, no dual-cast");

        TagKey<Item> evocationFocus = io.redspace.ironsspellbooks.api.registry.SchoolRegistry.EVOCATION.get().getFocus();
        Optional<Item> focus = BuiltInRegistries.ITEM.getTag(evocationFocus).flatMap(t -> t.stream().findFirst()).map(Holder::value);
        expectTrue(focus.isPresent(), "some item is an evocation focus");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(focus.get()));

        expectTrue(ArsSpellcraft.dual(r.spellContext).isPresent(), "book and evocation focus dual-cast Harm");
        expect(check * Casting.DUAL.costMultiplier(), r.getResolveCost(), "the dual-cast's checked cost");
        expect(charge * Casting.DUAL.costMultiplier(), r.getExpendedCost(), "the dual-cast's charged cost");
        h.succeed();
    }
}
