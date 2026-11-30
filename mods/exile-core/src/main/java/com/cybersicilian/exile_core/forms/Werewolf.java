package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The werewolf (lycanthropy): caught from a dire wolf's or a hostile wolf's bite at night, lifted by the Wolfsbane
 * draught (data: {@code exile/forms/werewolf.json}). Its verb is the turn: on a full-moon night in the Overworld the beast
 * comes out, whether the player wants it or not, strong, fast and night-sighted, and every hit lands harder by the
 * Werewolf skill's {@code werewolf.beast_damage}. Each night it comes out trains the skill once. The rest of the month
 * the player is human, but silver still bites (the table's {@code silver_bane}).
 */
public final class Werewolf {
    public static final String FORM = "werewolf";
    /** The beast's effects are refreshed each second for this long, so they drop soon after dawn. */
    static final int HOLD_TICKS = 60;

    private Werewolf() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Werewolf::onTick);
        NeoForge.EVENT_BUS.addListener(Werewolf::onHit);
    }

    /** Whether the moon brings the beast out where this player stands: a full moon, at night, in the Overworld. */
    static boolean fullMoonNight(Level level) {
        return level.dimension() == Level.OVERWORLD && level.isNight() && level.getMoonPhase() == 0;
    }

    /** Whether the player is in beast shape now. */
    public static boolean beast(ServerPlayer p) { return Forms.has(p, FORM) && fullMoonNight(p.level()); }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || p.tickCount % 20 != 0 || !beast(p)) return;
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, HOLD_TICKS, 0, true, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, HOLD_TICKS, 0, true, false));
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, HOLD_TICKS + 200, 0, true, false));
        long night = p.level().getDayTime() / 24000L;
        FormState s = Forms.state(p);
        if (s.lastTurnNight != night) {
            s.lastTurnNight = night;
            ActXpTable.award(p, Forms.act("moon_turn"), null, 0);
        }
    }

    private static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p || !beast(p)) return;
        e.setAmount(e.getAmount() * (float) (1 + ExileSkills.bonus(p, "werewolf.beast_damage")));
    }
}
