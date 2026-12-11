package com.cybersicilian.exile_tinkers.jewel;

import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_tinkers.bridge.gembonus.ResonantBonus;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Band material traits from {@code docs/progression/material-roles.md} (#684):
 * <ul>
 *   <li><b>Silver wards:</b> undead that strike a wearer carrying a silver jewel take its bane.</li>
 *   <li><b>Electrum carries Resonance:</b> Iron's spell gems work only in an electrum band or setting
 *       ({@link #isResonant}, read by {@link ResonantBonus#carries}).</li>
 * </ul>
 * Other metals make plain bands: their grade counts, with no extra worn verb.
 */
public final class JewelTraits {
    public static final float SILVER_BANE_DAMAGE = 4.0F;

    private JewelTraits() {}

    public static void register() {
        NeoForge.EVENT_BUS.register(JewelTraits.class);
    }

    /** True when the stack is an assembled jewel with an electrum ({@code #exile_tinkers:resonant}) part. */
    public static boolean isResonant(ItemStack stack) {
        JewelBuild build = stack.get(Jewelry.JEWEL_BUILD.get());
        return build != null && build.hasMaterialTag(ResonantBonus.MATERIALS);
    }

    /** True when the stack is an assembled jewel with a silver band, chain, or setting. */
    public static boolean isSilverWarded(ItemStack stack) {
        JewelBuild build = stack.get(Jewelry.JEWEL_BUILD.get());
        return build != null && build.hasMaterialPath("silver");
    }

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Player wearer)) {
            return;
        }
        if (!(wearer.level() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)) {
            return;
        }
        if (attacker == wearer || !attacker.isAlive() || !attacker.getType().is(EntityTypeTags.UNDEAD)) {
            return;
        }
        boolean warded = false;
        for (ItemStack worn : AccessoryPool.worn(wearer)) {
            if (isSilverWarded(worn)) {
                warded = true;
                break;
            }
        }
        if (!warded) {
            return;
        }
        attacker.hurt(level.damageSources().magic(), SILVER_BANE_DAMAGE);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT,
                attacker.getX(), attacker.getY() + attacker.getBbHeight() * 0.5, attacker.getZ(),
                8, 0.3, 0.4, 0.3, 0.05);
        level.playSound(null, attacker.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.6F, 1.4F);
    }
}
