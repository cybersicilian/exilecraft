package com.cybersicilian.exile_core.automata;

import com.cybersicilian.exile.rules.automata.Automaton;
import com.cybersicilian.exile.rules.automata.Automaton.Duty;
import com.cybersicilian.exile_core.power.PowerCells;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;

/**
 * A powered presser's press carries power (copper carries power; redstone runs on electricity, #405). A switch in
 * {@code #exile_core:needs_power} normally emits only while a power source touches it; when a copper golem with a
 * charged cell presses it, the golem's cell is that source for {@link #HOLD_TICKS}, longer than any button stays
 * down, and the press costs {@link Automaton#PRESS_COST} R. {@link PowerCells#unpowered} asks {@link #live}.
 */
public final class GolemPresses {
    /** Ticks a golem's press keeps a switch live; buttons stay down for 20 to 30. */
    public static final int HOLD_TICKS = 60;
    private static final Map<Level, Map<BlockPos, Long>> LIVE = new WeakHashMap<>();

    @SubscribeEvent
    public void onGameEvent(VanillaGameEvent e) {
        if (!e.getVanillaEvent().is(GameEvent.BLOCK_ACTIVATE) || !(e.getCause() instanceof LivingEntity golem)) return;
        Level level = e.getLevel();
        if (level.isClientSide || Automata.duty(golem).orElse(null) != Duty.PRESS) return;
        BlockPos pos = BlockPos.containing(e.getEventPosition());
        BlockState s = level.getBlockState(pos);
        if (!s.is(PowerCells.NEEDS_POWER) || !Automata.powered(golem) || !Automata.spend(golem, Automaton.PRESS_COST)) return;
        press(level, pos);
    }

    /** Makes the switch at {@code pos} live for {@link #HOLD_TICKS} and tells what it feeds. */
    public static void press(Level level, BlockPos pos) {
        synchronized (LIVE) {
            LIVE.computeIfAbsent(level, l -> new ConcurrentHashMap<>()).put(pos.immutable(), level.getGameTime() + HOLD_TICKS);
        }
        BlockState s = level.getBlockState(pos);
        level.updateNeighborsAt(pos, s.getBlock());
        for (Direction d : Direction.values()) level.updateNeighborsAt(pos.relative(d), s.getBlock());
    }

    /** Whether a golem's press is powering the switch at {@code pos} right now. */
    public static boolean live(BlockGetter getter, BlockPos pos) {
        if (!(getter instanceof Level level)) return false;
        Map<BlockPos, Long> m;
        synchronized (LIVE) {
            m = LIVE.get(level);
        }
        if (m == null) return false;
        Long until = m.get(pos);
        if (until == null) return false;
        if (until < level.getGameTime()) {
            m.remove(pos);
            return false;
        }
        return true;
    }
}
