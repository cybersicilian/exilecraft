package com.cybersicilian.exile_portals_spike.client;

import com.cybersicilian.exile_portals_spike.ExilePortalsSpike;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * A crossing through the window. The server sends Cross just before it moves the player, so the client knows the
 * coming respawn is ours: it cancels the "Loading terrain" screen (ScreenEvent.Opening, before the mouse is
 * released) and keeps drawing the far box, now at its own coordinates, until the player's section is compiled.
 * With {@link #skipScreen} off it lets the screen open and times how long it stays up.
 */
public final class Crossing {
    public static boolean skipScreen = true;
    static boolean active;
    static long start;
    static int frames;
    static long lastFrame;
    /** Milestones of the last crossing, ms after Cross arrived (-1: not reached). */
    public static double levelSwitchMs = -1, firstChunkMs = -1, compiledMs = -1, allRenderedMs = -1, screenUpMs = -1, screenDownMs = -1, worstFrameMs;
    public static int framesDrawnFromBox, cancelledScreens, predictedFrames;
    public static final List<String> log = new ArrayList<>();
    private static Object levelAtStart;

    private Crossing() {}

    public static void begin(int id) {
        active = true;
        start = System.nanoTime();
        frames = 0;
        lastFrame = start;
        levelSwitchMs = firstChunkMs = compiledMs = allRenderedMs = screenUpMs = screenDownMs = -1;
        worstFrameMs = 0;
        framesDrawnFromBox = cancelledScreens = 0;
        // predictedFrames counts from before Cross arrives (the camera dips first): reset when the drop starts.
        levelAtStart = Minecraft.getInstance().level;
        ExilePortalsSpike.LOG.info("portalspike: crossing {} begins (skip screen {})", id, skipScreen);
    }

    static double ms() { return (System.nanoTime() - start) / 1e6; }

    public static void opening(ScreenEvent.Opening e) {
        if (!active || !(e.getNewScreen() instanceof ReceivingLevelScreen)) return;
        if (skipScreen) {
            e.setCanceled(true);
            cancelledScreens++;
        } else if (screenUpMs < 0) {
            screenUpMs = ms();
        }
    }

    public static void closing(ScreenEvent.Closing e) {
        if (active && e.getScreen() instanceof ReceivingLevelScreen) screenDownMs = ms();
    }

    /** Called each frame end: milestones and the frame-time record of the crossing's first frames. */
    public static void frame() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        worstFrameMs = Math.max(worstFrameMs, (now - lastFrame) / 1e6);
        lastFrame = now;
        frames++;
        if (levelSwitchMs < 0 && mc.level != levelAtStart) levelSwitchMs = ms();
        if (mc.player != null && mc.level != null && mc.level != levelAtStart) {
            BlockPos p = mc.player.blockPosition();
            if (firstChunkMs < 0 && mc.level.hasChunkAt(p)) firstChunkMs = ms();
            if (compiledMs < 0 && firstChunkMs >= 0 && compiled(mc, p)) compiledMs = ms();
            if (allRenderedMs < 0 && compiledMs >= 0 && mc.levelRenderer.hasRenderedAllSections()) allRenderedMs = ms();
        }
        boolean done = (allRenderedMs >= 0 && (screenDownMs >= 0 || skipScreen) && ms() > compiledMs + 250) || ms() > 15000;
        if (done) {
            active = false;
            String s = String.format(Locale.ROOT, "skip=%s levelSwitch=%.0fms firstChunk=%.0fms playerSectionCompiled=%.0fms allSectionsRendered=%.0fms "
                            + "screenUp=%.0f screenDown=%.0f cancelledScreens=%d framesDrawnFromBox=%d predictedFrames=%d frames=%d worstFrame=%.0fms",
                    skipScreen, levelSwitchMs, firstChunkMs, compiledMs, allRenderedMs, screenUpMs, screenDownMs, cancelledScreens,
                    framesDrawnFromBox, predictedFrames, frames, worstFrameMs);
            log.add(s);
            ExilePortalsSpike.LOG.info("portalspike: crossing done: {}", s);
        }
    }

    private static boolean compiled(Minecraft mc, BlockPos p) {
        try {
            return mc.levelRenderer.isSectionCompiled(p);
        } catch (RuntimeException e) {
            return mc.levelRenderer.hasRenderedAllSections();
        }
    }

    public static boolean active() { return active; }

    public static int frames() { return frames; }

    /**
     * On the far side before the real terrain is compiled: draw the far box where it really is, depth-tested, no
     * stencil. Returns true when it drew (the window itself is not drawn then).
     */
    static boolean drawAtHome(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        FarBox box = FarBoxes.box;
        FarMesh mesh = FarBoxes.mesh;
        if (!active || box == null || mesh == null || mc.level == null || mc.level.dimension() != box.open.farDim()) return false;
        if (compiledMs >= 0) return false;
        Vec3 cam = e.getCamera().getPosition();
        GpuTimer.begin();
        WindowRenderer.drawMesh(e, mesh, box, (float) (mesh.originX - cam.x), (float) (mesh.originY - cam.y), (float) (mesh.originZ - cam.z));
        GpuTimer.end();
        framesDrawnFromBox++;
        return true;
    }
}
