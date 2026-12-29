package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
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
 * the player is human, but silver still bites (the table's {@code silver_bane}). The skill's unlocks loosen the moon's
 * hold ({@link WerewolfUnlocks}): from 45 a howl lets the beast out on any night, and at 99 the full moon no longer
 * forces it.
 *
 * <p>With Werewolves loaded the form is bridged ({@link Forms#bridge}, compat/vampirism/VampirismForms, #3056): Werewolves
 * keeps the turn, the beast's strength and its model, so the beast shape is read from it, the effects here and the
 * drawn wolf ({@link BeastSync}) stand down, and each night out still trains the skill once.
 */
public final class Werewolf {
    public static final String FORM = "werewolf";
    /** The beast's effects are refreshed each second for this long, so they drop soon after dawn. */
    static final int HOLD_TICKS = 60;
    /** Werewolves' beast shape, when it keeps the werewolf. */
    private static Predicate<ServerPlayer> modShape;

    private Werewolf() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Werewolf::onTick);
        NeoForge.EVENT_BUS.addListener(Werewolf::onHit);
        WerewolfUnlocks.init();
    }

    /** Reads the beast shape from another mod that keeps the werewolf (#3056). */
    public static void shapeFrom(Predicate<ServerPlayer> shape) { modShape = shape; }

    /** Whether it is night under the moon where this player stands: the Overworld, after dusk by the sun over them (#1689). */
    static boolean night(Entity e) { return e.level().dimension() == Level.OVERWORLD && LocalSky.isNightAt(e.level(), e.blockPosition()); }

    /** Which night it is: the local day count, the same from dusk to dawn (the day turns over at the local sunrise). */
    static long nightOf(Entity e) { return LocalSky.localDayAt(e.level(), e.blockPosition()); }

    /**
     * Whether the player is in beast shape now: a werewolf on an Overworld night when the moon is full (until Master of
     * the Moon, 99) or when it called the change tonight (Call the Change, 45).
     */
    public static boolean beast(ServerPlayer p) {
        if (!Forms.has(p, FORM)) return false;
        if (com.cybersicilian.exile_core.body.ExileBody.data(p).medicine.active(
                com.cybersicilian.exile.rules.body.Herbalism.Herb.WOLFSBANE)) return false;
        if (modShape != null) return modShape.test(p);
        if (!night(p)) return false;
        boolean called = Forms.state(p).calledNight == nightOf(p), full = p.level().getMoonPhase() == 0;
        return turns(called, full, called || !full ? 0 : WerewolfUnlocks.level(p));   // the level only when it matters
    }

    /** On a night: whether the beast is out, called or not, under a full moon or not, at this Werewolf level. */
    static boolean turns(boolean called, boolean fullMoon, int level) {
        return called || fullMoon && level < WerewolfUnlocks.MASTER_OF_THE_MOON;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || p.tickCount % 20 != 0 || !beast(p)) return;
        if (modShape == null) {   // Werewolves gives its own beast its strength
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, HOLD_TICKS, 0, true, false));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, HOLD_TICKS, 0, true, false));
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, HOLD_TICKS + 200, 0, true, false));
        }
        long night = nightOf(p);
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
