package com.cybersicilian.exile_core.compat.vitae;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.caster;
import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.expectTrue;

import com.breakinblocks.neovitae.api.sigil.ISigilEffect;
import com.breakinblocks.neovitae.common.item.sigil.SigilItem;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The held sigils (#874) in SpellcraftGameTest; loaded only when Neo Vitae is. */
public final class HeldSigilChecks {
    private HeldSigilChecks() {}

    /** Both sigils are switch-on sigils whose type (data) resolves to their effect. */
    public static void theHeldSigilsAreToggles(GameTestHelper h) {
        ServerPlayer p = caster(h, "held-sigils");
        effect(p, new ItemStack(HeldSigils.CLEANSING.get()), CleansingSigilEffect.class);
        effect(p, new ItemStack(HeldSigils.MENDING.get()), MendingSigilEffect.class);
        h.succeed();
    }

    /** Cleansing lifts poison and leaves a helpful effect alone. */
    public static void cleansingLiftsPoison(GameTestHelper h) {
        ServerPlayer p = caster(h, "held-sigil-cleansing");
        p.addEffect(new MobEffectInstance(MobEffects.POISON, 400));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400));
        expectTrue(CleansingSigilEffect.cleanse(p) == 1, "one harmful effect lifted");
        expectTrue(!p.hasEffect(MobEffects.POISON), "the poison is gone");
        expectTrue(p.hasEffect(MobEffects.MOVEMENT_SPEED), "speed stays");
        h.succeed();
    }

    /** Mending works on the most worn piece first, and finds nothing to do on whole gear. */
    public static void mendingMendsTheMostWorn(GameTestHelper h) {
        ServerPlayer p = caster(h, "held-sigil-mending");
        ItemStack blade = new ItemStack(Items.IRON_SWORD), helm = new ItemStack(Items.IRON_HELMET);
        blade.setDamageValue(10);
        helm.setDamageValue(helm.getMaxDamage() / 2);
        p.setItemSlot(EquipmentSlot.MAINHAND, blade);
        p.setItemSlot(EquipmentSlot.HEAD, helm);
        int helmWear = helm.getDamageValue();
        expectTrue(MendingSigilEffect.mend(p, 3), "something was mended");
        expectTrue(p.getItemBySlot(EquipmentSlot.HEAD).getDamageValue() == helmWear - 3, "the half-worn helmet went first");
        expectTrue(p.getItemBySlot(EquipmentSlot.MAINHAND).getDamageValue() == 10, "the sword waits its turn");
        p.getItemBySlot(EquipmentSlot.HEAD).setDamageValue(0);
        p.getItemBySlot(EquipmentSlot.MAINHAND).setDamageValue(0);
        expectTrue(!MendingSigilEffect.mend(p, 3), "whole gear needs no mending");
        h.succeed();
    }

    private static void effect(ServerPlayer p, ItemStack st, Class<? extends ISigilEffect> want) {
        SigilItem sigil = (SigilItem) st.getItem();
        expectTrue(sigil.isToggleable(st, p.level()), st + " switches on");
        ISigilEffect got = sigil.getSigilEffect(st, p.level());
        expectTrue(want.isInstance(got), st + " carries " + want.getSimpleName() + ", not " + got);
    }
}
