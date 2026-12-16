package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * Glare, the Keeper of Suns' Dissonant-only drop (#3455; docs/bosses/aether-side-bosses.md § Keeper of Suns), set on
 * a shield: block a foe's blow in daylight under an open sky, with the shield raised toward it, and the sun off the
 * shield's face dazzles the foe. It loses its target and takes no new one for {@value #DAZZLE_TICKS} ticks. The
 * Keeper burned whoever faced it; this turns the same light on what faces you. Not the Gorgon's Glare trophy, which
 * stiffens a striker to stone on a long cooldown, day or night.
 */
public final class GlareModifier extends NoLevelsModifier {
    static final int DAZZLE_TICKS = 40;
    private static final String UNTIL = "exile_tinkers:glare_until";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(GlareModifier::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(GlareModifier::onChangeTarget);
    }

    static boolean faced(ItemStack stack) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, TinkersModifiers.GLARE) > 0;
    }

    /** Daylight on the bearer: day, no rain, and open sky over their head. */
    static boolean sunlit(LivingEntity bearer) {
        return bearer.level().isDay() && !Sky.rainingNear(bearer.level(), bearer.blockPosition())
                && bearer.level().canSeeSky(BlockPos.containing(bearer.getX(), bearer.getEyeY(), bearer.getZ()));
    }

    /** Whether a bearer facing {@code yaw} degrees has their shield toward a foe at {@code toFoe} from them. */
    static boolean toward(float yaw, Vec3 toFoe) {
        Vec3 flat = new Vec3(toFoe.x, 0.0, toFoe.z);
        if (flat.lengthSqr() < 1.0E-8) return true;
        return Vec3.directionFromRotation(0.0F, yaw).dot(flat.normalize()) > 0.0;
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity bearer = event.getEntity();
        if (bearer.level().isClientSide || !bearer.isBlocking() || !faced(bearer.getUseItem())) return;
        if (!(event.getSource().getEntity() instanceof Mob foe) || !sunlit(bearer)) return;
        if (!toward(bearer.getYHeadRot(), foe.position().subtract(bearer.position()))) return;
        dazzle(foe);
    }

    /** {@code foe} drops its target and takes no new one for {@link #DAZZLE_TICKS} ticks. */
    static void dazzle(Mob foe) {
        foe.getPersistentData().putLong(UNTIL, foe.level().getGameTime() + DAZZLE_TICKS);
        foe.setTarget(null);
        foe.getNavigation().stop();
        if (foe.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.END_ROD, foe.getX(), foe.getEyeY(), foe.getZ(), 8, 0.2, 0.2, 0.2, 0.02);
            level.playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.6F);
        }
    }

    static boolean dazzled(LivingEntity foe) {
        return foe.getPersistentData().getLong(UNTIL) > foe.level().getGameTime();
    }

    static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() != null && dazzled(event.getEntity())) event.setCanceled(true);
    }
}
