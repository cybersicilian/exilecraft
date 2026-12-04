package com.cybersicilian.exile_core.character;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.EnderManAngerEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What the knacks do that the levers can't say (Feats: small feats that fill the level-up offers before perks open,
 * {@code exile/feats/knacks.json}; their levers are {@code exile/characters/knacks.json}). {@code ember_soles},
 * {@code soft_tread} and {@code unwithering} are levers alone.
 */
public final class KnackVerbs {
    /** Crouching pulls out the arrows stuck in you, and you keep them. */
    static final String PINCUSHION = "pincushion";
    /** Endermen don't mind being looked at. */
    static final String STEADY_GAZE = "steady_gaze";
    /** Blows set the undead alight. */
    static final String GRAVEWARDEN = "gravewarden";
    /** Spiders never turn on you unprovoked. */
    static final String SPIDER_KIN = "spider_kin";

    static final float GRAVE_FIRE_SECONDS = 4f;

    private static boolean has(Player p, String verb) { return Characters.has(p, verb); }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isCrouching() || p.getArrowCount() <= 0 || !has(p, PINCUSHION)) return;
        ItemStack arrows = new ItemStack(Items.ARROW, p.getArrowCount());
        p.setArrowCount(0);
        if (!p.getInventory().add(arrows)) p.drop(arrows, false);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 0.4f, 1.4f);
    }

    @SubscribeEvent
    public void onStare(EnderManAngerEvent e) {
        if (has(e.getPlayer(), STEADY_GAZE)) e.setCanceled(true);
    }

    @SubscribeEvent
    public void onTarget(LivingChangeTargetEvent e) {
        if (e.getEntity() instanceof Spider spider && e.getNewAboutToBeSetTarget() instanceof Player p && has(p, SPIDER_KIN)
                && spider.getLastHurtByMob() != p) e.setCanceled(true);
    }

    @SubscribeEvent
    public void onHit(LivingDamageEvent.Post e) {
        LivingEntity struck = e.getEntity();
        DamageSource src = e.getSource();
        if (e.getNewDamage() > 0 && struck.isAlive() && struck.isInvertedHealAndHarm()
                && src.getDirectEntity() instanceof ServerPlayer p && src.getEntity() == p && has(p, GRAVEWARDEN)) {
            struck.igniteForSeconds(GRAVE_FIRE_SECONDS);
        }
    }
}
