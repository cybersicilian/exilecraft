package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeDamageModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Brittle Cast, the Foundry Keeper's Dissonant-only drop (#1019; docs/bosses/06-foundry-keeper.md, DESIGN-CALLS bosses
 * 11): the quench in your hand. A hit on a wet target (in water or rain, or doused by a snowball or a splash of water
 * in the last {@value #DOUSED} ticks) leaves it brittle for {@value #MARK} ticks; the next Brittle Cast hit on it deals
 * {@value #BONUS} more and ends the mark. Water sets up the next blow, where Shatter breaks what is already frozen.
 */
public final class BrittleCastModifier extends NoLevelsModifier implements MeleeDamageModifierHook, MeleeHitModifierHook {
    static final int MARK = 60, DOUSED = 60;
    static final float BONUS = 4.0F;
    /** Splash water wets everything this far from where it breaks, as vanilla's splash reaches. */
    static final double SPLASH = 4.0;
    private static final String BRITTLE = "exile_tinkers:brittle_until", DOUSED_AT = "exile_tinkers:doused_at";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(BrittleCastModifier::onImpact);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_DAMAGE, ModifierHooks.MELEE_HIT);
    }

    @Override
    public float getMeleeDamage(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float baseDamage,
            float damage) {
        LivingEntity target = context.getLivingTarget();
        return target != null && brittle(target) ? damage + BONUS : damage;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || !(target.level() instanceof ServerLevel level)) return;
        CompoundTag data = target.getPersistentData();
        if (brittle(target)) {
            data.remove(BRITTLE);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GLASS_BREAK,
                    SoundSource.PLAYERS, 0.7F, 0.8F);
        } else if (damageDealt > 0 && wet(target)) {
            data.putLong(BRITTLE, level.getGameTime() + MARK);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.PLAYERS, 0.6F, 1.6F);
            level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY(0.6), target.getZ(), 6,
                    target.getBbWidth() / 2, target.getBbHeight() / 4, target.getBbWidth() / 2, 0.01);
        }
    }

    static boolean brittle(LivingEntity target) {
        return target.level().getGameTime() < target.getPersistentData().getLong(BRITTLE);
    }

    /** In water or rain, or doused lately. */
    static boolean wet(LivingEntity target) {
        CompoundTag data = target.getPersistentData();
        return target.isInWaterRainOrBubble()
                || data.contains(DOUSED_AT) && target.level().getGameTime() - data.getLong(DOUSED_AT) <= DOUSED;
    }

    static void douse(LivingEntity target) {
        target.getPersistentData().putLong(DOUSED_AT, target.level().getGameTime());
    }

    /** A snowball wets what it hits; a splash of water wets everything round where it breaks. */
    static void onImpact(ProjectileImpactEvent event) {
        Projectile p = event.getProjectile();
        if (p.level().isClientSide) return;
        if (p instanceof Snowball && event.getRayTraceResult() instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity target) {
            douse(target);
        } else if (p instanceof ThrownPotion potion) {
            PotionContents contents = potion.getItem().get(DataComponents.POTION_CONTENTS);
            if (contents == null || !contents.is(Potions.WATER)) return;
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SPLASH, 2.0, SPLASH))) {
                douse(e);
            }
        }
    }
}
