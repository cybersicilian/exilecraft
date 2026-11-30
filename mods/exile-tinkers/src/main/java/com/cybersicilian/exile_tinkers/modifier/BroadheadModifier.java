package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

/**
 * The amethyst broadhead (amethyst bronze's verb, Act 3, #1073): an arrow with an amethyst bronze head leaves crystal
 * shards in the foe it strikes, and the shooter's next hit on that foe, arrow or blade, bursts them for extra damage.
 * The shards are the shooter's own and fall out after thirty seconds. The hit that lodges them never bursts them, so a
 * volley alternates: one arrow lodges, the next bursts.
 */
public final class BroadheadModifier extends NoLevelsModifier implements ProjectileHitModifierHook {
    static final String SHARDS = "exile_tinkers:broadhead_shards";
    /** Extra damage when the shards burst: about what a second arrow does. */
    static final float BURST = 4.0F;
    static final int LODGED_TICKS = 600;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.PROJECTILE_HIT);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(BroadheadModifier::onIncomingDamage);
    }

    @Override
    public boolean onProjectileHitEntity(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier,
            Projectile projectile, EntityHitResult hit, LivingEntity attacker, LivingEntity target) {
        if (attacker != null && target != null && !lodged(target, attacker)) {
            lodge(target, attacker);
        }
        return false;
    }

    static void lodge(LivingEntity target, LivingEntity owner) {
        CompoundTag shards = new CompoundTag();
        shards.putUUID("owner", owner.getUUID());
        shards.putLong("at", target.level().getGameTime());
        target.getPersistentData().put(SHARDS, shards);
    }

    /** Whether this owner's shards are in the target and still fresh. */
    static boolean lodged(LivingEntity target, LivingEntity owner) {
        CompoundTag data = target.getPersistentData();
        if (!data.contains(SHARDS)) {
            return false;
        }
        CompoundTag shards = data.getCompound(SHARDS);
        return shards.hasUUID("owner") && shards.getUUID("owner").equals(owner.getUUID())
                && target.level().getGameTime() - shards.getLong("at") <= LODGED_TICKS;
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(event.getSource().getEntity() instanceof LivingEntity owner) || !lodged(target, owner)
                || target.getPersistentData().getCompound(SHARDS).getLong("at") == target.level().getGameTime()) {
            return;
        }
        target.getPersistentData().remove(SHARDS);
        event.setAmount(event.getAmount() + BURST);
        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_CLUSTER.defaultBlockState()),
                    target.getX(), target.getY(0.5), target.getZ(), 16, 0.25, 0.3, 0.25, 0.1);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK,
                    SoundSource.PLAYERS, 1.0F, 1.2F);
        }
    }
}
