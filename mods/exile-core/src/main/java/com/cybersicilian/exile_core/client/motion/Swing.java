package com.cybersicilian.exile_core.client.motion;

import com.cybersicilian.exile.rules.motion.Hinge;
import com.cybersicilian.exile.rules.motion.SwingTiming;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One panel in motion at {@code pos}, from its old state to its new one. While {@code hidden}, the chunk mesh leaves
 * the block out and {@link SwingRenderer} draws it turning; once the swing lands it is released (the mesh shows the
 * block again) and drawn at rest for a short grace while the section rebuilds, so it never blinks.
 *
 * @param startTick game time (with partial tick) the swing began
 * @param startProgress where it began, above 0 when it reverses a swing still under way
 */
record Swing(BlockPos pos, BlockState from, BlockState to, Motion motion, double startTick, double startProgress,
        int durationTicks, boolean hidden) {

    /** How the panel moves. */
    sealed interface Motion permits Whole, Leaves {}

    /** The whole old model turns a quarter about one hinge (doors, trapdoors). */
    record Whole(Hinge hinge) implements Motion {}

    /**
     * A fence gate: the posts stay, the two leaves turn about their posts. {@code closed} is the shut state whose model
     * is drawn; {@code alongX} says the gate spans x (else z); each leaf turns by {@code sign * angle}, with
     * {@code opening} saying whether the angle grows with progress.
     */
    record Leaves(BlockState closed, boolean alongX, int leftSign, int rightSign, boolean opening) implements Motion {}

    double progress(double now) {
        return SwingTiming.progress(now - startTick, durationTicks, startProgress);
    }

    /** The ticks of game time still to run before it lands: negative once landed, counting the time since. */
    double remaining(double now) {
        return (1 - startProgress) * durationTicks - (now - startTick);
    }

    Swing released() {
        return new Swing(pos, from, to, motion, startTick, startProgress, durationTicks, false);
    }
}
