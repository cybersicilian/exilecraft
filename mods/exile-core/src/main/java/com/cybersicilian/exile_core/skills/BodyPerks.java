package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks on the body's own state (#2421): Swimming's Lungful (one breath at the surface fills your lungs), and
 * Rotproof's Already Dead (the first withering each day doesn't take) and Bleed It Out (crouch by a fire and the
 * withering ends). Each checks the state first, so a player who isn't short of air or withering costs nothing.
 */
public final class BodyPerks {
    public static final String LUNGFUL = "swimming.lungful", ALREADY_DEAD = "rotproof.already_dead",
            BLEED_IT_OUT = "rotproof.bleed_it_out";
    /** Bleed It Out: how often it looks for the fire, and how near the fire must be. */
    static final int BLEED_EVERY = 10;
    static final double FIRE_NEAR = 2.5;
    /** Already Dead: the day (world days since the start) it last turned a withering, in the player's saved data. */
    static final String SPARED_DAY = "exile_rotproof_spared_day";

    private BodyPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(BodyPerks::onTick);
        NeoForge.EVENT_BUS.addListener(BodyPerks::onEffect);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        // Only at the water's surface (body in, head out): thin air at altitude is no breath to take.
        if (p.getAirSupply() < p.getMaxAirSupply() && p.isInWater() && !p.isEyeInFluid(FluidTags.WATER) && NicheActs.real(p)
                && ExileSkills.has(p, LUNGFUL)) {
            p.setAirSupply(p.getMaxAirSupply());
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 0.6F, 1.0F);
        }
        if (p.tickCount % BLEED_EVERY == 0 && p.hasEffect(MobEffects.WITHER) && p.isCrouching() && byFire(p)
                && ExileSkills.has(p, BLEED_IT_OUT)) {
            p.removeEffect(MobEffects.WITHER);
            p.level().playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.4F, 0.7F);
        }
    }

    /** A fire, or a lit campfire, within reach of where the player crouches. */
    private static boolean byFire(ServerPlayer p) {
        return p.level().getBlockStates(new AABB(p.blockPosition()).inflate(FIRE_NEAR))
                .anyMatch(s -> s.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(s));
    }

    /** Already Dead: once a world day, a withering doesn't take. */
    private static void onEffect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getEffectInstance().getEffect().value() != MobEffects.WITHER.value()
                || !ExileSkills.has(p, ALREADY_DEAD)) return;
        long day = p.level().getDayTime() / 24000L;
        CompoundTag saved = p.getPersistentData();
        if (saved.contains(SPARED_DAY) && saved.getLong(SPARED_DAY) == day) return;
        saved.putLong(SPARED_DAY, day);
        e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
}
