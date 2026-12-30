package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile_core.mixin.SpellImpactAccess;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.SpellBolts;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.event.EventHooks;

/** Resolve precisely aimed casts after the shot tree has attached its impact triggers. */
final class DirectedCasts {
    private DirectedCasts() {}

    static void deliver(ServerPlayer player, Origin from, List<Projectile> bolts, boolean quiet) {
        if (quiet) for (Projectile pr : bolts) {
            pr.setSilent(true);
            pr.addTag("exile_quiet_cast");
        }
        if (!from.atCaster()) return;
        boolean beam = CastHandling.beam(player);
        if (!beam && (bolts.isEmpty() || !ExileSkills.has(player,DeckRuntime.CLOSE_QUARTERS))) return;
        var level = player.serverLevel();
        var at = Follows.reach(level,player,from,ClipContext.Fluid.NONE);
        var hit = at.hit().orElse(null);
        if (!beam) {
            if (!(hit instanceof EntityHitResult h) || !(h.getEntity() instanceof LivingEntity foe)
                    || player.isAlliedTo(foe) || !(foe instanceof Enemy || foe instanceof ServerPlayer)
                    || !foe.isAlive() || player.distanceToSqr(foe)>DeckRuntime.CLOSE*DeckRuntime.CLOSE) return;
        } else {
            var step = at.pos().subtract(from.pos());
            int n = Math.max(1,(int)Math.ceil(step.length()*2));
            for (int i=0;i<n;i++) {
                var point = from.pos().add(step.scale((i+.5)/n));
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,point.x,point.y,point.z,1,0,0,0,0);
            }
        }
        for (Projectile bolt : bolts) {
            if (bolt.isRemoved() || bolt.level()!=level) continue;
            if (hit==null) { bolt.discard(); continue; }
            if (hit instanceof EntityHitResult h && !h.getEntity().isAlive()) { bolt.discard(); continue; }
            bolt.setPos(at.pos());
            bolt.setDeltaMovement(from.dir().scale(Math.max(.5,bolt.getDeltaMovement().length())));
            if (EventHooks.onProjectileImpact(bolt,hit)) continue;
            if (hit instanceof BlockHitResult block) SpellBolts.directImpact(player,bolt,block);
            var deflection = ((SpellImpactAccess)bolt).exile$resolve(hit);
            if (deflection==ProjectileDeflection.NONE && !bolt.isRemoved()) bolt.discard();
        }
    }
}
