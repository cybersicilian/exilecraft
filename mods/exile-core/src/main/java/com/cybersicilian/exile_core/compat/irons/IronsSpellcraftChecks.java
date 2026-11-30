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
import com.cybersicilian.exile_core.spellcraft.StainReaders;
import com.cybersicilian.exile_core.spellcraft.Stains;
import com.cybersicilian.exile.rules.spellcraft.Reactions;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.Stain;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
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

        // Firebolt's own school (fire, once Iron's config is built: ironsSpellsReadTheirOwnSchool) and a focus of it.
        Optional<com.cybersicilian.exile.rules.spellcraft.School> school = IronsSpellcraft.school(bolt.getSchoolType());
        expectTrue(school.isPresent(), "Firebolt's school " + bolt.getSchoolType().getId() + " is one of ours");
        TagKey<Item> schoolFocus = bolt.getSchoolType().getFocus();
        Optional<Item> focus = BuiltInRegistries.ITEM.getTag(schoolFocus).flatMap(t -> t.stream().findFirst()).map(Holder::value);
        expectTrue(focus.isPresent(), "some item is a " + school.get().id() + " focus");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(focus.get()));
        expectTrue(Spellcraft.dual(p, java.util.Set.of(school.get())).isPresent(),
                focus.get() + " in the off hand dual-casts " + school.get().id() + "; its schools: " + body().focusSchools(p.getOffhandItem()));
        SpellOnCastEvent direct = new SpellOnCastEvent(p, bolt.getSpellId(), 1, cost, bolt.getSchoolType(), CastSource.SPELLBOOK);
        IronsSpellcraft.onCast(direct);
        expect(cost * Casting.DUAL.costMultiplier(), direct.getManaCost(), "onCast called directly");
        SpellOnCastEvent probe = new SpellOnCastEvent(p, bolt.getSpellId(), 1, cost, bolt.getSchoolType(), CastSource.SPELLBOOK);
        NeoForge.EVENT_BUS.post(probe);
        expect(cost * Casting.DUAL.costMultiplier(), probe.getManaCost(), "a dual cast event's cost after the listeners");

        expect(cost * Casting.DUAL.costMultiplier(), castFirebolt(h, p), "Resonance a dual-cast took");
        expect(1 + Casting.DUAL.extraCircle(), lastLevel, "a dual-cast's level");
        h.succeed();
    }

    /** #663: Iron's spell config is built at server start, so Firebolt reads fire and Ray of Frost ice, not evocation. */
    public static void spellsReadTheirOwnSchool(GameTestHelper h) {
        expectTrue(school(SpellRegistry.FIREBOLT_SPELL.get()).equals("fire"), "Firebolt's school: " + school(SpellRegistry.FIREBOLT_SPELL.get()));
        expectTrue(school(SpellRegistry.RAY_OF_FROST_SPELL.get()).equals("ice"), "Ray of Frost's school: " + school(SpellRegistry.RAY_OF_FROST_SPELL.get()));
        h.succeed();
    }

    private static String school(AbstractSpell spell) {
        return IronsSpellcraft.school(spell.getSchoolType()).map(com.cybersicilian.exile.rules.spellcraft.School::id).orElse("none");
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

    /**
     * #551: Iron's Heal on a Cursed caster heals nothing, on a clean one it heals; a blood spell aimed at a Bloody
     * target costs half (the stain table's CHEAP_BLOOD).
     */
    public static void healSkipsACursedTargetAndBloodIsCheap(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-holy");
        AbstractSpell heal = SpellRegistry.HEAL_SPELL.get();
        p.setHealth(4);
        Stains.put(p, Stain.CURSED);
        fill(p);
        heal.castSpell(h.getLevel(), 1, p, CastSource.SPELLBOOK, false);
        expect(4, p.getHealth(), "a Cursed caster's health after Heal");
        Stains.remove(p, Stain.CURSED);
        fill(p);
        heal.castSpell(h.getLevel(), 1, p, CastSource.SPELLBOOK, false);
        expectTrue(p.getHealth() > 4, "a clean caster heals: " + p.getHealth());

        AbstractSpell blood = SpellRegistry.BLOOD_SLASH_SPELL.get();
        var zombie = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 2, 4);
        int cost = blood.getManaCost(1);
        expect(cost, StainReaders.bloodCost(() -> zombie, School.BLOOD) * cost, "a blood spell at a clean zombie");
        Stains.put(zombie, Stain.BLOODY);
        expect(cost * Reactions.CHEAP_BLOOD_COST, StainReaders.bloodCost(() -> zombie, School.BLOOD) * cost, "at a Bloody zombie");
        expect(cost, StainReaders.bloodCost(() -> zombie, School.FIRE) * cost, "a fire spell at a Bloody zombie");
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        h.succeed();
    }

    /** #121: a fresh player (Act 0) can't bind a fire scroll (fire opens at Act 4) into a book; creative can. */
    public static void aFireScrollWontBindBeforeItsAct(GameTestHelper h) {
        ServerPlayer p = caster(h, "spellcraft-bind");
        var fire = new io.redspace.ironsspellbooks.api.spells.SpellData(SpellRegistry.FIREBOLT_SPELL.get(), 1);
        expectTrue(com.cybersicilian.exile_core.leads.ExileLeads.act(p) < School.FIRE.openAct(), "a fresh caster is before Act 4");
        expectTrue(NeoForge.EVENT_BUS.post(new io.redspace.ironsspellbooks.api.events.InscribeSpellEvent(p, fire)).isCanceled(),
                "binding Firebolt before fire's act is refused");
        p.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
        expectTrue(!NeoForge.EVENT_BUS.post(new io.redspace.ironsspellbooks.api.events.InscribeSpellEvent(p, fire)).isCanceled(),
                "creative binds anything");
        p.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        h.succeed();
    }

    private static Holder<MobEffect> effect(String path) {
        return BuiltInRegistries.MOB_EFFECT.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.MOB_EFFECT, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", path)));
    }
}
