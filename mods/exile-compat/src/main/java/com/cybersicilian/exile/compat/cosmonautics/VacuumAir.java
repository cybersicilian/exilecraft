package com.cybersicilian.exile.compat.cosmonautics;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import com.cybersicilian.exile_core.body.SicknessSources;
import com.mojang.logging.LogUtils;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.EnumSet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import org.slf4j.Logger;

/**
 * Breathing in vacuum tests the condition, not a key (#942; README "Many roads": test the condition): where Create
 * Cosmonautics marks the air as drowning (deep space, airless heights and moons), a player breathes while wearing air,
 * Exile Core's {@link SicknessSources#AIR_SUPPLIES}: CelesTech's hermetic seal implant (tech, {@code HermeticSeal}), a
 * Tinkers air tank of oxygen (gear, {@code BreathingTank}), the clearbreath draught (alchemy), armour in
 * {@code #exile_core:air_supplies}. A tank spends its air about once a second. The listener runs last, so the verdict
 * is the pack's whatever Cosmonautics or Create decided before it. The server decides: the client neither spends nor
 * refills breath there and shows the server's. Creative players are left alone, as Cosmonautics leaves them.
 * Cosmonautics is named by string, so Exile Compat needs no Cosmonautics on its compile path.
 */
public final class VacuumAir {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String SPACE = "dev.devce.rocketnautics.content.physics.GlobalSpacePhysicsHandler";
    private static final String FLAGS = "dev.devce.rocketnautics.api.orbit.AtmosphereFlags";

    private static MethodHandle flagsOf;   // (LivingEntity) -> EnumSet<AtmosphereFlags>
    private static Object drowning;        // AtmosphereFlags.DROWNING

    private VacuumAir() {
    }

    public static void install() {
        try {
            flagsOf = MethodHandles.publicLookup().findStatic(Class.forName(SPACE), "getFlags",
                    MethodType.methodType(EnumSet.class, LivingEntity.class));
            drowning = Class.forName(FLAGS).getField("DROWNING").get(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            LOG.error("Exile Compat: vacuum air is off, Cosmonautics' atmosphere API changed", e);
            return;
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingBreatheEvent.class, VacuumAir::onBreathe);
    }

    private static void onBreathe(LivingBreatheEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.getAbilities().invulnerable || !inVacuum(player)) return;
        if (player instanceof ServerPlayer sp) {
            boolean air = com.cybersicilian.exile_core.infinity.WorldEngineEffects.breathable(sp)
                    || (sp.tickCount % 20 == 0
                    ? SicknessSources.shield(sp, SicknessSources.AIR_SUPPLIES)
                    : SicknessSources.shielded(sp, SicknessSources.AIR_SUPPLIES));
            event.setCanBreathe(air);
            if (air && sp.tickCount % 20 == 0
                    && sp.level().dimension().location().toString().equals("rocketnautics:deep_space"))
                WorkEvidence.credit(sp, "orbital_air");
        } else {
            event.setCanBreathe(false);
            event.setConsumeAirAmount(0);
        }
    }

    private static boolean inVacuum(Player player) {
        try {
            return ((EnumSet<?>) flagsOf.invoke((LivingEntity) player)).contains(drowning);
        } catch (Throwable e) {
            throw new IllegalStateException("Exile Compat: Cosmonautics' atmosphere check failed", e);
        }
    }
}
