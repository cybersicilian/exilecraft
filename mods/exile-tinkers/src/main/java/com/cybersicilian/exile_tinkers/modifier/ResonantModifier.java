package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.automata.ManaSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Starsteel's trait, the Act 7 fight verb (#934; material-roles: "spends Resonance, the gear end of the Resonance
 * chain"): a fully charged hit draws {@link #COST} from the wielder's mana bar (Iron's Spells' bar, through Exile Core's
 * {@link ManaSource}) and the blow rings through: half its damage again as magic, which armour does not stop. With a
 * part-empty bar the echo is that part of it; with none it is plain steel. Manasteel pays its wear from mana and
 * terrasteel throws a beam: starsteel alone turns mana into a blow armour can't stop.
 */
public final class ResonantModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    /** Mana a full echo costs. */
    static final int COST = 10;
    /** The echo's share of the hit's damage. */
    static final float ECHO = 0.5F;

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        if (!context.isFullyCharged() || damageDealt <= 0 || !(context.getAttacker() instanceof ServerPlayer player)
                || !(context.getLivingTarget() instanceof LivingEntity target) || !target.isAlive()) {
            return;
        }
        echo(player, target, damageDealt);
    }

    /** Spends the bar and lands the echo; returns the echo's damage (0 when the bar was empty). */
    static float echo(ServerPlayer player, LivingEntity target, float damageDealt) {
        int drawn = ManaSource.active().draw(player, COST);
        if (drawn <= 0) return 0;
        float amount = damageDealt * ECHO * drawn / COST;
        ServerLevel level = player.serverLevel();
        target.invulnerableTime = 0;
        target.hurt(level.damageSources().indirectMagic(player, player), amount);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY(0.6), target.getZ(), 10, 0.3, 0.4, 0.3, 0.1);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.PLAYERS, 0.8F, 1.4F);
        return amount;
    }
}
