package com.cybersicilian.exile_core.skills.superskill;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.EffectCures;

/**
 * The superskills' perks (docs/progression/superskills.md): three to a superskill, each one verb that reaches across
 * the skills under it. Every one hangs on an event that already happens; nothing here ticks.
 */
public final class SuperPerks {
    /** How far a perk that covers your company reaches. */
    static final double COMPANY = 16;

    private SuperPerks() {}

    public static void init(IEventBus game) {
        game.register(new Truce());
        game.register(new FightPerks());
        game.register(new MomentPerks());
        game.register(new WildPerks());
        game.register(new WorkPerks());
        game.register(new FolkPerks());
        WorkPerks.listen();
        FolkPerks.listen();
    }

    /** Whether {@code e} is a player (never a machine) who took {@code perk}. */
    static boolean has(Entity e, String perk) { return NicheActs.real(e) && ExileSkills.has((ServerPlayer) e, perk); }

    /** Whether a player within {@code range} of {@code e}, or {@code e} itself, took {@code perk}. */
    static boolean near(Entity e, double range, String perk) {
        for (var p : e.level().players()) if (p.closerThan(e, range) && has(p, perk)) return true;
        return false;
    }

    /** An effect medicine would lift, so a perk may lift it too: never a lasting curse or a form's own. */
    static boolean passing(MobEffectInstance e) { return e.getCures().contains(EffectCures.MILK); }

    static void run(LivingEntity who, int ticks) {
        who.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1, false, false, true));
    }
}
