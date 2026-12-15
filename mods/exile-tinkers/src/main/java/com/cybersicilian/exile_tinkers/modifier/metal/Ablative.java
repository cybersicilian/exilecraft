package com.cybersicilian.exile_tinkers.modifier.metal;

import com.cybersicilian.exile.rules.gear.MetalVerbs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Titanium's trait, Ablative (Act 9, #3511): titanium is what takes rocket exhaust (material-roles.md, C9: the nozzle),
 * and titanium plate takes it for the wearer too. Fire and blast (burning, lava, a hot floor, an explosion) that
 * would hurt the wearer is taken by the plates instead, a quarter by each sound Ablative piece, so a full suit takes
 * all of it. Each plate pays {@link MetalVerbs#WEAR_PER_POINT} durability a point it takes; a broken plate takes
 * nothing. Burning hurts every tick it is asked, so a plate pays for it at most once in {@link #BURN_GAP} ticks, as
 * the wearer would have been hurt.
 *
 * <p>Not Dragonhide (dragonscale: a share off fire and magic, for nothing), Obsidian Faced (a raised shield stops a
 * blast) or Heatsink (a wand's own fire): here the plate is spent in the wearer's place. The modifier is data with no
 * modules ({@code tinkering/modifiers/ablative.json}); this class is its work.
 */
public final class Ablative {
    /** Ticks between the wear two burns cost: vanilla's own gap between two wounds. */
    static final int BURN_GAP = 10;
    private static final String PAID_AT = "exile_tinkers:ablative_paid_at";

    private Ablative() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Ablative::onIncomingDamage);
    }

    /** Fire and blast: what a nozzle stands in. */
    static boolean exhaust(DamageSource source) {
        return source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION);
    }

    /** The sound Ablative plates {@code wearer} has on. */
    static List<ItemStack> plates(LivingEntity wearer) {
        List<ItemStack> plates = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = wearer.getItemBySlot(slot);
            if (slot.isArmor() && MetalTraits.on(stack, MetalTraits.ABLATIVE)) plates.add(stack);
        }
        return plates;
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity wearer = event.getEntity();
        float damage = event.getAmount();
        if (wearer.level().isClientSide || damage <= 0.0F || !exhaust(event.getSource())) return;
        List<ItemStack> plates = plates(wearer);
        if (plates.isEmpty()) return;
        long now = wearer.level().getGameTime();
        boolean blast = event.getSource().is(DamageTypeTags.IS_EXPLOSION);
        long paidAt = wearer.getPersistentData().getLong(PAID_AT);
        if (blast || paidAt == 0L || now - paidAt >= BURN_GAP || now < paidAt) {
            wearer.getPersistentData().putLong(PAID_AT, now);
            int wear = MetalVerbs.ablativeWear(damage);
            for (ItemStack plate : plates) {
                ToolDamageUtil.damage(ToolStack.from(plate), wear, wearer, plate);
            }
            wearer.level().playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(),
                    SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.4F, 1.6F);
        }
        float left = damage - MetalVerbs.ablated(damage, plates.size());
        if (left <= 0.0F) {
            event.setCanceled(true);
        } else {
            event.setAmount(left);
        }
    }
}
