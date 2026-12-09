package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Sicknesses;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.body.ResonanceVisions;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/**
 * Warding's <b>Soothe</b> (#2421): a heal from you (a healing spell, or a bandage or splint you put on them) calms an
 * ally's Resonance-sickness hallucinations ({@link ResonanceVisions}) for {@link #CALM} ticks, and draws the sickness
 * down a little: its exposure falls and, once set in, it ends {@link #EASE_SECONDS} sooner, at most once per
 * {@link #EASE_EVERY} ticks for each ally.
 */
public final class SoothePerks {
    public static final String SOOTHE = "warding.soothe";
    static final int CALM = 6000, EASE_EVERY = 600;
    static final double EASE_EXPOSURE = 0.25, EASE_SECONDS = 60;

    private SoothePerks() {}

    /** Iron's healing spells reach {@link #healed} through its own hook, when Iron's is loaded. */
    public static void init() {
        if (ModList.get().isLoaded("irons_spellbooks")) com.cybersicilian.exile_core.compat.irons.IronsSoothe.init();
    }

    /**
     * A heal from {@code healer} reached {@code patient}. With Soothe, an ally who is Resonance-sick (or close to it)
     * is calmed. Returns true if it calmed anyone.
     */
    public static boolean healed(ServerPlayer healer, LivingEntity patient) {
        if (!(patient instanceof ServerPlayer ally) || !NicheActs.real(healer) || !SentinelPerks.ally(healer, ally)
                || !ExileSkills.has(healer, SOOTHE) || ResonanceVisions.severity(ally) <= 0) return false;
        ResonanceVisions.calm(ally, CALM);
        Sicknesses s = ExileBody.data(ally).sicknesses();
        boolean wasSick = s.active(Sickness.RESONANCE_SICKNESS);
        if (NicheActs.rationed(ally, "soothe_ease", EASE_EVERY)) s.ease(Sickness.RESONANCE_SICKNESS, EASE_EXPOSURE, EASE_SECONDS);
        if (wasSick && !s.active(Sickness.RESONANCE_SICKNESS)) {
            ExileBody.feel(ally, false);   // eased right out of it
        } else {
            ally.level().playSound(null, ally.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.5f, 0.7f);
            ally.serverLevel().sendParticles(ParticleTypes.WAX_OFF, ally.getX(), ally.getY(0.8), ally.getZ(), 8, 0.3, 0.3, 0.3, 0.2);
        }
        return true;
    }
}
