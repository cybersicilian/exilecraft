package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Enchanting's <b>Read Curse</b> (#2421): to a holder, a cursed item lying on the ground within {@link #SIGHT} blocks
 * smokes with a witch's motes, seen by them alone, so they know before they pick it up. Books that store a curse count.
 */
public final class CurseSight {
    public static final String READ_CURSE = "enchanting.read_curse";
    /** How far a holder reads a curse on the ground, in blocks. */
    static final double SIGHT = 8;
    /** Ticks between looks. */
    static final int EVERY = 10;

    private CurseSight() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(CurseSight::onTick);
    }

    /** Whether {@code stack} carries a curse, on itself or stored in a book. */
    public static boolean cursed(ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (Holder<Enchantment> h : EnchantmentHelper.getEnchantmentsForCrafting(stack).keySet()) {
            if (h.is(EnchantmentTags.CURSE)) return true;
        }
        return false;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0 || !NicheActs.real(p)
                || !ExileSkills.has(p, READ_CURSE)) return;
        for (ItemEntity item : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(SIGHT),
                i -> i.isAlive() && cursed(i.getItem()))) {
            p.serverLevel().sendParticles(p, ParticleTypes.WITCH, false, item.getX(), item.getY() + 0.4, item.getZ(),
                    3, 0.15, 0.15, 0.15, 0.01);
        }
    }
}
