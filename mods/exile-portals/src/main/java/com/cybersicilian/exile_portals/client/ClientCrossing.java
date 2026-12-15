package com.cybersicilian.exile_portals.client;

import com.cybersicilian.exile_portals.ExilePortals;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A crossing through a window. The server sends Cross just before it moves the player, so the client knows the coming
 * respawn is ours: it cancels the "Loading terrain" screen and keeps drawing the window's far box, now at its own
 * coordinates, until the player's section is compiled. Same-level crossings (a window to elsewhere in one dimension)
 * need the same: the far chunks are not loaded here either. The level change would also stop every sound; for a
 * crossing the music, the ambience and the player's own sounds carry ({@code mixin/MinecraftSoundCarryMixin}).
 *
 * <p>Under a shader pack the level change would also make Iris recompile everything, freezing the frame the screen
 * skip leaves up; {@link IrisPipelines} keeps its pipelines for this one change (#1611).
 */
public final class ClientCrossing {
    private static final long TIMEOUT_NANOS = 15_000_000_000L;
    private static boolean active, arrived, compiled;
    private static long start;
    private static ClientWindow home;
    private static Object levelAtStart;
    private static Vec3 posAtStart;
    private static int predicted;

    private ClientCrossing() {
    }

    public static void begin(UUID id) {
        Minecraft mc = Minecraft.getInstance();
        home = ClientWindows.get(id);
        if (home == null || mc.player == null) return;
        active = true;
        arrived = compiled = false;
        start = System.nanoTime();
        levelAtStart = mc.level;
        posAtStart = mc.player.position();
        IrisPipelines.crossing(home.window);
        ExilePortals.LOG.debug("exile_portals: crossing {} begins ({} frames predicted)", id, predicted);
        predicted = 0;
    }

    /** Whether the level change now under way is a window crossing: its sounds carry (#2993). */
    public static boolean carrying() {
        return active && !arrived;
    }

    /** The sounds that belong to the place left behind; everything else plays on through the crossing. */
    private static final SoundSource[] LEFT_BEHIND = {SoundSource.BLOCKS, SoundSource.HOSTILE, SoundSource.NEUTRAL,
            SoundSource.WEATHER, SoundSource.RECORDS};

    /**
     * In place of stopping every sound at the level change: only the ones tied to a spot in the world being left
     * (blocks, creatures, weather, jukeboxes) stop, since they would go on playing at the same coordinates of another
     * world. Music, ambience, voices and the player's own sounds carry.
     */
    public static void leaveBehind(SoundManager sounds) {
        for (SoundSource s : LEFT_BEHIND) sounds.stop(null, s);
    }

    /** The window being crossed, kept alive across the level change. */
    @Nullable
    static ClientWindow home() {
        return active ? home : null;
    }

    static void predicted() {
        predicted++;
    }

    public static void opening(ScreenEvent.Opening e) {
        if (active && e.getNewScreen() instanceof ReceivingLevelScreen) e.setCanceled(true);
    }

    /** Each frame's end: has the player arrived, and is their section compiled? */
    public static void frame() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null) {
            if (!arrived && (mc.level != levelAtStart || mc.player.position().distanceToSqr(posAtStart) > 16)) arrived = true;
            if (arrived && !compiled && mc.level.hasChunkAt(mc.player.blockPosition()) && compiled(mc, mc.player.blockPosition())) {
                compiled = true;
            }
        }
        if ((compiled && mc.levelRenderer.hasRenderedAllSections()) || System.nanoTime() - start > TIMEOUT_NANOS) {
            active = false;
            home = null;
            IrisPipelines.settle();
            ClientWindows.dropForeign();
        }
    }

    private static boolean compiled(Minecraft mc, BlockPos p) {
        try {
            return mc.levelRenderer.isSectionCompiled(p);
        } catch (RuntimeException e) {
            return mc.levelRenderer.hasRenderedAllSections();
        }
    }

    /**
     * On the far side before the real terrain is compiled: draw the far box where it really is, depth-tested, no
     * stencil. Returns true when it drew (the windows themselves are not drawn then).
     */
    static boolean drawAtHome(RenderLevelStageEvent e, Vec3 cam) {
        if (!active || !arrived || compiled || home == null || !home.drawable()) return false;
        WindowRenderer.drawMesh(home, new org.joml.Matrix4f(e.getModelViewMatrix()), cam.scale(-1), e.getProjectionMatrix());
        return true;
    }
}
