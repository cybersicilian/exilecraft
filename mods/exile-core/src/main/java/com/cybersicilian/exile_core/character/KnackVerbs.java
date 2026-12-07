package com.cybersicilian.exile_core.character;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.EnderManAngerEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What the knacks do that the levers can't say (Feats: small feats that fill the level-up offers before perks open,
 * {@code exile/feats/knacks.json}; their levers are {@code exile/characters/knacks.json}). {@code ember_soles},
 * {@code soft_tread}, {@code unwithering} and {@code frostproof} are levers alone. The rest of #2220's knacks are here:
 * creatures that leave you be (goats, slimes, polar bears, pufferfish, llamas, evoker fangs) and effects that never
 * take hold (the Darkness, mining fatigue).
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

    /** A goat's ram neither hurts nor throws you. */
    static final String GOAT_KIN = "goat_kin";
    /** Slimes and magma cubes leave you be unless you strike first. */
    static final String SLIME_KIN = "slime_kin";
    /** Polar bears leave you be unless you strike first. */
    static final String POLAR_KIN = "polar_kin";
    /** A pufferfish's spines never sting you. */
    static final String PUFFER_PROOF = "puffer_proof";
    /** Llama spit never lands on you. */
    static final String SPIT_SHY = "spit_shy";
    /** Evoker fangs never bite you. */
    static final String FANG_DANCER = "fang_dancer";
    /** The Darkness (wardens, sculk shriekers) never dims your sight. */
    static final String CLEAR_SIGHTED = "clear_sighted";
    /** Mining fatigue (elder guardians) never takes hold. */
    static final String TIRELESS = "tireless";

    static final float GRAVE_FIRE_SECONDS = 4f;

    /** Goat Kin: the game time a goat's ram was stopped on each player, so its knockback that tick goes too. */
    private static final Map<UUID, Long> RAMMED = new ConcurrentHashMap<>();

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
        LivingEntity mob = e.getEntity();
        if (!(e.getNewAboutToBeSetTarget() instanceof Player p) || mob.getLastHurtByMob() == p) return;
        if (mob instanceof Spider && has(p, SPIDER_KIN) || mob instanceof Slime && has(p, SLIME_KIN)
                || mob instanceof PolarBear && has(p, POLAR_KIN)) e.setCanceled(true);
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

    /** The creatures' own blows, stopped before they land. */
    @SubscribeEvent
    public void onIncoming(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Entity by = e.getSource().getEntity(), direct = e.getSource().getDirectEntity();
        boolean spared = by instanceof Goat && has(p, GOAT_KIN)
                || by instanceof Slime slime && slime.getLastHurtByMob() != p && has(p, SLIME_KIN)
                || by instanceof Pufferfish && has(p, PUFFER_PROOF)
                || direct instanceof LlamaSpit && has(p, SPIT_SHY)
                || direct instanceof EvokerFangs && has(p, FANG_DANCER);
        if (!spared) return;
        e.setCanceled(true);
        if (by instanceof Goat) RAMMED.put(p.getUUID(), p.level().getGameTime());
    }

    @SubscribeEvent
    public void onKnockback(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Long.valueOf(p.level().getGameTime()).equals(RAMMED.remove(p.getUUID()))) e.setCanceled(true);
    }

    /** Effects that never take hold: the Darkness, mining fatigue, and a pufferfish's poison. */
    @SubscribeEvent
    public void onEffect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var effect = e.getEffectInstance().getEffect();
        if (effect.is(MobEffects.DARKNESS) && has(p, CLEAR_SIGHTED) || effect.is(MobEffects.DIG_SLOWDOWN) && has(p, TIRELESS)
                || e.getEffectSource() instanceof Pufferfish && has(p, PUFFER_PROOF)) {
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }
}
