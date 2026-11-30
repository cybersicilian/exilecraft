package com.cybersicilian.exile_core.automata;

import com.cybersicilian.exile.rules.automata.Automaton;
import com.cybersicilian.exile.rules.automata.Automaton.Duty;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The work step, once a second for every golem with a cell: a charged cell powers the body ({@link GolemBody#powered}),
 * an awake golem spends charge on the work clock ({@link Automaton#clock}), and a carrier does its job
 * ({@link Porter}). Pressers do theirs in their own AI and are paid for in {@link GolemPresses}; guards are read by
 * Exile Commons through {@link Automata#powered}.
 */
public final class AutomataWork {
    /** Ticks between work steps. */
    public static final int STEP = 20;
    /** Persistent data key: ticks of work not yet paid for. */
    static final String WORKED = "exile_core:automaton_worked";

    @SubscribeEvent
    public void onTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Mob golem) || golem.tickCount % STEP != 0
                || !(golem.level() instanceof ServerLevel level)) return;
        Optional<Duty> duty = Automata.duty(golem);
        if (duty.isEmpty() || Automata.charge(Automata.cell(golem)) <= 0) return;
        step(golem, duty.get(), level);
    }

    /** One work step for a powered golem. Public for GameTests. */
    public static void step(Mob golem, Duty duty, ServerLevel level) {
        GolemBody body = GolemBody.of(golem);
        body.powered(golem);
        if (!body.awake(golem)) return;
        CompoundTag d = golem.getPersistentData();
        int[] due = Automaton.clock(d.getInt(WORKED), STEP);
        d.putInt(WORKED, due[1]);
        if (due[0] > 0) {
            Automata.spend(golem, due[0]);
            if (Automata.charge(Automata.cell(golem)) <= 0) {
                level.playSound(null, golem.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.NEUTRAL, 0.6f, 1.6f);
                return;
            }
        }
        if (duty == Duty.CARRY) Porter.step(golem, body, level);
    }
}
