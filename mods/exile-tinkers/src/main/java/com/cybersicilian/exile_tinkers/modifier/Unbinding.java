package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * The part of Shardglass's Unbinding that data can't say (#2050). The modifier itself is data
 * ({@code tinkering/modifiers/unbinding.json}: double melee damage to {@code #exile_tinkers:tethers}, cobweb cut at
 * once). Here: a mob on a lead is a tether too, whatever its type, so a hand-to-hand hit on it with an Unbinding tool
 * is doubled; and {@link #on} is the test Exile Frontier's strand pegs ask through {@code Tethers} (they aren't
 * living, so no damage module sees them). The armour half: a hold laid on someone wearing an Unbinding piece (an
 * effect in {@code #exile_tinkers:holds}: Slowness and the pack's webs, roots and pulls that come as effects) lasts
 * half as long. A hold that is a block (standing in cobweb) is not an effect and is not halved here.
 */
public final class Unbinding {
    public static final ModifierId UNBINDING = new ModifierId(ExileTinkers.id("unbinding"));
    /** Living tethers the data module already doubles against; a leashed one isn't doubled twice. */
    static final TagKey<EntityType<?>> TETHERS = TagKey.create(Registries.ENTITY_TYPE, ExileTinkers.id("tethers"));
    /** What a hit on a leashed mob is worth: the same double the data gives against the tether tag. */
    static final float LEASHED = 2.0F;

    private Unbinding() {
    }

    /** The effects that hold a creature in place: halved on a wearer of Unbinding armour. */
    static final TagKey<MobEffect> HOLDS = TagKey.create(Registries.MOB_EFFECT, ExileTinkers.id("holds"));
    private static final EquipmentSlot[] ARMOUR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET};
    /** Set while the halved effect is being laid, so that it isn't halved again. */
    private static boolean halving;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Unbinding::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(Unbinding::onHold);
    }

    /** Whether {@code entity} wears a piece of armour with Unbinding. */
    public static boolean worn(LivingEntity entity) {
        for (EquipmentSlot slot : ARMOUR) {
            if (on(entity.getItemBySlot(slot))) {
                return true;
            }
        }
        return false;
    }

    /** The armour half: a hold laid on a wearer goes on at half its length. */
    static void onHold(MobEffectEvent.Applicable event) {
        MobEffectInstance hold = event.getEffectInstance();
        if (halving || hold == null || !hold.getEffect().is(HOLDS) || hold.isInfiniteDuration()
                || hold.getDuration() < 2 || !worn(event.getEntity())) {
            return;
        }
        event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        halving = true;
        try {
            event.getEntity().addEffect(new MobEffectInstance(hold.getEffect(), hold.getDuration() / 2,
                    hold.getAmplifier(), hold.isAmbient(), hold.isVisible(), hold.showIcon()));
        } finally {
            halving = false;
        }
    }

    /** Whether {@code stack} is a tool with Unbinding. */
    public static boolean on(ItemStack stack) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, UNBINDING) > 0;
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Mob mob && mob.isLeashed()
                && !mob.getType().is(TETHERS)
                && event.getSource().getEntity() instanceof LivingEntity by
                && event.getSource().getDirectEntity() == by && on(by.getMainHandItem())) {
            event.setAmount(event.getAmount() * LEASHED);
        }
    }
}
