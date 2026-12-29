package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.body.ExileBody;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Vanilla food effects, curable status effects and the body's saved illnesses have different lifetimes. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class VanillaCareGameTest {
    private VanillaCareGameTest() {}

    @GameTest(template = "empty")
    public static void applesHelpAndMilkClearsEffectsWithoutCuringTheBody(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "care_apple");
        try {
            p.removeAllEffects();
            for (Sickness sickness : Sickness.values()) ExileBody.sicken(p, sickness, 1);
            requireIllnesses(h, p);
            new ItemStack(Items.GOLDEN_APPLE).finishUsingItem(h.getLevel(), p);
            var normal = p.getEffect(MobEffects.REGENERATION);
            if (normal == null) { h.fail("ordinary apple lost regeneration"); return; }
            int duration = normal.getDuration();
            h.assertTrue(p.hasEffect(MobEffects.ABSORPTION), "ordinary apple lost absorption");
            requireIllnesses(h, p);
            new ItemStack(Items.ENCHANTED_GOLDEN_APPLE).finishUsingItem(h.getLevel(), p);
            var better = p.getEffect(MobEffects.REGENERATION);
            h.assertTrue(better != null && better.getDuration() > duration, "enchanted apple lost longer recovery");
            h.assertTrue(p.hasEffect(MobEffects.FIRE_RESISTANCE) && p.hasEffect(MobEffects.DAMAGE_RESISTANCE),
                    "enchanted apple lost protection");
            requireIllnesses(h, p);
            p.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
            h.assertTrue(p.hasEffect(MobEffects.POISON), "poison control missing");
            new ItemStack(Items.MILK_BUCKET).finishUsingItem(h.getLevel(), p);
            h.assertTrue(!p.hasEffect(MobEffects.POISON) && !p.hasEffect(MobEffects.REGENERATION),
                    "milk should remove ordinary poison and regeneration");
            requireIllnesses(h, p);
            h.assertTrue(ExileBody.cure(p, Sickness.Cure.MEDICINAL_DISH).equals(java.util.Set.of(Sickness.INFECTION)),
                    "the specific remedy must still work");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    private static void requireIllnesses(GameTestHelper h, ServerPlayer p) {
        for (Sickness sickness : Sickness.values()) {
            h.assertTrue(ExileBody.data(p).sicknesses().active(sickness), "unexpected cure of " + sickness);
        }
    }

    /** This exercises the short-lived status only. A completed transformation belongs to its faction. */
    @GameTest(template = "empty")
    public static void milkRemovesTheCatchingEffectWhenPresent(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "care_milk");
        try {
            for (String id : new String[]{"vampirism:sanguinare", "werewolves:lupus_sanguinem"}) {
                var key = ResourceLocation.parse(id);
                if (!net.neoforged.fml.ModList.get().isLoaded(key.getNamespace())) continue;
                var effect = BuiltInRegistries.MOB_EFFECT.getHolder(key).orElseThrow();
                p.addEffect(new MobEffectInstance(effect, 200));
                h.assertTrue(p.hasEffect(effect), "missing control for " + id);
                new ItemStack(Items.MILK_BUCKET).finishUsingItem(h.getLevel(), p);
                h.assertTrue(!p.hasEffect(effect), "milk left " + id);
            }
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
