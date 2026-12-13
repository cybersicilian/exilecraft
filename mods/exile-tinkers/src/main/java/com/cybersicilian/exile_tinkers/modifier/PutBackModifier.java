package com.cybersicilian.exile_tinkers.modifier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.combat.MeleeHitModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Put Back, Wakesteel's trait (#3454; docs/bosses/22-archon.md § Drops): the Archon's Count in a tool head. A
 * creature you strike is put back where it was struck {@value #AFTER} ticks later, once a creature each
 * {@value #EVERY} ticks; bosses and players are never moved. Its one role is to send a creature back to a place.
 */
public final class PutBackModifier extends NoLevelsModifier implements MeleeHitModifierHook {
    static final int AFTER = 100, EVERY = 300;
    private static final String NEXT = "exile_tinkers:put_back_next";

    /** One creature waiting to be put back; server thread only. */
    private record Mark(LivingEntity target, Vec3 at, float yaw, long due) {}

    private static final List<Mark> PENDING = new ArrayList<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PutBackModifier::onServerTick);
    }

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.MELEE_HIT);
    }

    /** Whether a strike marks {@code target}: a living creature that is no boss and no player, off its wait. */
    static boolean marks(LivingEntity target, long now) {
        return !(target instanceof Player) && !target.getType().is(Tags.EntityTypes.BOSSES)
                && target.getPersistentData().getLong(NEXT) <= now;
    }

    @Override
    public void afterMeleeHit(IToolStackView tool, ModifierEntry modifier, ToolAttackContext context, float damageDealt) {
        LivingEntity target = context.getLivingTarget();
        if (target == null || !target.isAlive() || context.isExtraAttack() || target.level().isClientSide) return;
        long now = target.level().getGameTime();
        if (!marks(target, now)) return;
        target.getPersistentData().putLong(NEXT, now + EVERY);
        PENDING.add(new Mark(target, target.position(), target.getYRot(), now + AFTER));
        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + 0.1, target.getZ(), 10, 0.3, 0.05, 0.3, 0.0);
        }
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        for (Iterator<Mark> it = PENDING.iterator(); it.hasNext(); ) {
            Mark m = it.next();
            if (m.target.isRemoved() || !m.target.isAlive()) {
                it.remove();
            } else if (m.target.level().getGameTime() >= m.due) {
                it.remove();
                putBack(m);
            }
        }
    }

    /** The creature is where it was struck again, facing as it faced. */
    private static void putBack(Mark m) {
        if (!(m.target.level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.SNOWFLAKE, m.target.getX(), m.target.getY() + 1.0, m.target.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        m.target.stopRiding();
        m.target.teleportTo(m.at.x, m.at.y, m.at.z);
        m.target.setYRot(m.yaw);
        m.target.setDeltaMovement(Vec3.ZERO);
        m.target.fallDistance = 0.0F;
        level.sendParticles(ParticleTypes.SNOWFLAKE, m.at.x, m.at.y + 1.0, m.at.z, 12, 0.3, 0.6, 0.3, 0.02);
        level.playSound(null, m.at.x, m.at.y, m.at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.5F, 1.6F);
    }
}
