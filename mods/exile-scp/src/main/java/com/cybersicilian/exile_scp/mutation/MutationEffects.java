package com.cybersicilian.exile_scp.mutation;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * What each {@link MutationRule} does to a living specimen. Any mob can carry a mutation: its entity calls these
 * hooks from its own tick, hurt, hit and death code, so the rules are written once for every specimen.
 */
public final class MutationEffects {
    private MutationEffects() {}

    /** How close the slowing cloud reaches, and how long its slowness and the poison last, in ticks. */
    static final double CLOUD_RADIUS = 3.0;
    static final int SLOW_TICKS = 60;
    static final int POISON_TICKS = 80;
    static final float SHOCK_DAMAGE = 2.0F;

    /** Every server tick of a mutated specimen. */
    public static void tick(Mob mob, Mutation m) {
        if (m == null || !(mob.level() instanceof ServerLevel level)) return;
        if (m.has(MutationRule.FIRE_IMMUNE) && mob.isOnFire()) mob.clearFire();
        if (m.has(MutationRule.SLOWS_NEARBY) && mob.tickCount % 40 == 0) {
            boolean puffed = false;
            for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class,
                    mob.getBoundingBox().inflate(CLOUD_RADIUS), e -> e != mob && e.isAlive() && !e.isCrouching()
                            && e.getType() != mob.getType() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
                near.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_TICKS, 1), mob);
                puffed = true;
            }
            if (puffed) {
                level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, mob.getX(), mob.getY(), mob.getZ(), 24,
                        CLOUD_RADIUS / 2, 0.6, CLOUD_RADIUS / 2, 0.01);
                level.playSound(null, mob.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.HOSTILE, 0.6F, 0.6F);
            }
        }
    }

    /** The damage a mutated specimen takes from a source, after its rules: 0 means it is unharmed. */
    public static float incoming(Mutation m, DamageSource source, float amount) {
        if (m == null) return amount;
        if (source.is(DamageTypeTags.IS_FIRE)) {
            if (m.has(MutationRule.FIRE_IMMUNE)) return 0;
            if (m.has(MutationRule.FIRE_WEAK)) return amount * 2;
        }
        return amount;
    }

    /** After a mutated specimen was hurt: a shocking one shocks its melee attacker back. */
    public static void hurtBy(Mob mob, Mutation m, DamageSource source) {
        if (m == null || !m.has(MutationRule.SHOCKS_ON_CONTACT)) return;
        if (source.getDirectEntity() instanceof LivingEntity attacker && source.getEntity() == attacker
                && mob.level() instanceof ServerLevel level) {
            attacker.hurt(mob.damageSources().lightningBolt(), SHOCK_DAMAGE);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, attacker.getX(), attacker.getY(1), attacker.getZ(), 12,
                    0.3, 0.4, 0.3, 0.1);
        }
    }

    /** When a mutated specimen's bite or grip lands on a target. */
    public static void hitLanded(Mob mob, Mutation m, LivingEntity target) {
        if (m != null && m.has(MutationRule.POISONS_ON_HIT)) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, 0), mob);
        }
    }

    /** When a mutated specimen dies: a bursting one bursts, and its extra loot is rolled. */
    public static void died(Mob mob, Mutation m, DamageSource source) {
        if (m == null || !(mob.level() instanceof ServerLevel level)) return;
        if (m.has(MutationRule.BURSTS_ON_DEATH)) {
            level.explode(mob, mob.getX(), mob.getY(0.5), mob.getZ(), 1.5F, Level.ExplosionInteraction.NONE);
        }
        if (m.extraLoot() != null) {
            ResourceLocation id = ResourceLocation.tryParse(m.extraLoot());
            if (id == null) return;
            LootTable table = level.getServer().reloadableRegistries()
                    .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
            LootParams.Builder params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.THIS_ENTITY, mob)
                    .withParameter(LootContextParams.ORIGIN, mob.position())
                    .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                    .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, source.getEntity())
                    .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, source.getDirectEntity());
            table.getRandomItems(params.create(LootContextParamSets.ENTITY), mob::spawnAtLocation);
        }
    }
}
