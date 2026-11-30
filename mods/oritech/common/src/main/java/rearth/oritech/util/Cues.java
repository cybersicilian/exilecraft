package rearth.oritech.util;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Friendsgiving 2027 pack change: feedback is diegetic (the pack's docs/feedback.md), so the fork reports through
 * Exile Core's cue kit ({@code com.cybersicilian.exile_core.cue.Cue}) instead of chat or the action bar. Exile Core
 * is a soft dependency, found by reflection, so this fork still builds and runs alone; without it a refusal is the
 * same dull knock and a puff of dust, and a glance or a ghost is skipped. Calls from the client side do nothing.
 */
public final class Cues {
    private Cues() {}

    private static final String CUE = "com.cybersicilian.exile_core.cue.Cue";
    private static final MethodHandle NO, WANT, GLANCE, DONE;
    private static final Class<?> GAUGE;

    static {
        MethodHandle no = null, want = null, glance = null, done = null;
        Class<?> gauge = null;
        try {
            Class<?> cue = Class.forName(CUE);
            gauge = Class.forName(CUE + "$Gauge");
            var l = MethodHandles.publicLookup();
            no = l.findStatic(cue, "no", MethodType.methodType(void.class, ServerPlayer.class, BlockPos.class));
            want = l.findStatic(cue, "want", MethodType.methodType(void.class, ServerPlayer.class, BlockPos.class, ItemStack[].class)).asFixedArity();
            glance = l.findStatic(cue, "glance", MethodType.methodType(void.class, ServerPlayer.class, BlockPos.class, gauge,
                    double.class, ItemStack[].class)).asFixedArity();
            done = l.findStatic(cue, "done", MethodType.methodType(void.class, ServerLevel.class, BlockPos.class));
        } catch (ReflectiveOperationException | LinkageError absent) {
            no = want = glance = done = null;
            gauge = null;
        }
        NO = no;
        WANT = want;
        GLANCE = glance;
        DONE = done;
        GAUGE = gauge;
    }

    /** It won't: a dull knock and a puff of dust at the block, for this player. */
    public static void no(Player player, BlockPos pos) {
        if (!(player instanceof ServerPlayer sp)) return;
        if (NO != null && call(NO, sp, pos)) return;
        sp.playNotifySound(SoundEvents.DECORATED_POT_INSERT_FAIL, SoundSource.BLOCKS, 0.7f, 1.0f);
        sp.serverLevel().sendParticles(sp, ParticleTypes.SMOKE, false, pos.getX() + 0.5, pos.getY() + 0.95,
                pos.getZ() + 0.5, 4, 0.2, 0.05, 0.2, 0.01);
    }

    /** It won't, and wants this: a ghost of each item in turn over the block (a plain refusal without Exile Core). */
    public static void want(Player player, BlockPos pos, ItemStack... what) {
        if (player instanceof ServerPlayer sp && WANT != null && call(WANT, sp, pos, what)) return;
        no(player, pos);
    }

    /**
     * How far along: Exile Core's brass dial over the block, filled to {@code share} (0..1). {@code gauge} names a
     * {@code Cue.Gauge} (PROGRESS, HEAT, FILL, FUEL, WATER, WEAR, LIFE, TIME).
     */
    public static void glance(Player player, BlockPos pos, String gauge, double share, ItemStack... holds) {
        if (!(player instanceof ServerPlayer sp) || GLANCE == null) return;
        try {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object g = Enum.valueOf((Class) GAUGE, gauge);
            GLANCE.invoke(sp, pos, g, share, holds);
        } catch (Throwable ignored) {
            // a glance is a nicety; never break the interaction over it
        }
    }

    /** It worked: a soft chime and motes at the block, for everyone near. */
    public static void done(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl)) return;
        if (DONE != null && call(DONE, sl, pos)) return;
        sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7f, 1.3f);
    }

    /** A mode switched: a click, higher for "on" or the first mode, lower for the other. */
    public static void toggled(Player player, boolean on) {
        click(player, SoundEvents.UI_BUTTON_CLICK.value(), on ? 1.4f : 0.8f);
    }

    /** A mode stepped to {@code index}: the click rises with the mode, so each mode sounds its own. */
    public static void stepped(Player player, int index) {
        click(player, SoundEvents.UI_BUTTON_CLICK.value(), 0.8f + 0.2f * Math.floorMod(index, 5));
    }

    /** A link cut (power poles disconnected, a designator cleared). */
    public static void cut(Player player) {
        click(player, SoundEvents.SHEEP_SHEAR, 0.9f);
    }

    private static void click(Player player, SoundEvent sound, float pitch) {
        if (player instanceof ServerPlayer sp) sp.playNotifySound(sound, SoundSource.PLAYERS, 0.5f, pitch);
    }

    private static boolean call(MethodHandle h, Object... args) {
        try {
            h.invokeWithArguments(args);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
