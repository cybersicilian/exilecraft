package com.cybersicilian.exile_earlywindow;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.neoforged.fml.earlydisplay.ColourScheme;
import net.neoforged.fml.earlydisplay.DisplayWindow;
import net.neoforged.fml.earlydisplay.RenderElement;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Exilecraft's startup window: the window NeoForge shows while the game loads, before the main menu (#2869).
 *
 * <p>It is NeoForge's own {@link DisplayWindow} with a different draw list. The stock class keeps everything that is
 * hard to get right and must stay in step with NeoForge: making the GLFW window, its GL context, the frame pacing, the
 * hand-over of the window to Minecraft. Only what is drawn is ours: {@link ExileScene}'s backdrop, animated logo and
 * bars replace the fox, log lines and plain bars. After the hand-over the pack's in-game loading overlay (Drippy's
 * FancyMenu layout, {@code exilecraft_loading_overlay}) takes over, with the same backdrop and logo.
 *
 * <p>Chosen in {@code config/fml.toml} with {@code earlyWindowProvider = "exilecraft"}. NeoForge finds this class as
 * an {@code ImmediateWindowProvider} service: a jar in {@code mods/} that provides one is put on the early service
 * layer, before mods load. If the jar is missing, NeoForge logs that it found no provider of that name and starts
 * without a startup window; nothing else breaks.
 */
public class ExileWindow extends DisplayWindow {
    static final String NAME = "exilecraft";
    static final String TITLE = "Exilecraft: BC27";
    private static final Logger LOGGER = LoggerFactory.getLogger("ExileWindow");

    @Override
    public String name() {
        return NAME;
    }

    /**
     * Runs after the stock class has read its options and before it builds its window. The colour scheme is set to
     * black first, since it also paints the letterbox margins round the picture; then, once the stock render thread
     * has built its draw list, the list is emptied and refilled with ours on that same thread, before its first frame.
     */
    @Override
    public Runnable start(@Nullable String mcVersion, String forgeVersion) {
        Hidden.set(this, "colourScheme", ColourScheme.BLACK);
        Runnable tick = super.start(mcVersion, forgeVersion);
        long window = Hidden.get(this, "window");
        if (window != 0L) {
            GLFW.glfwSetWindowTitle(window, TITLE); // on the main thread, as GLFW needs; Minecraft retitles it at hand-over
        }
        ScheduledExecutorService renderThread = Hidden.get(this, "renderScheduler");
        // One thread runs both, in order of their times: the stock setup is due 1 ms after super.start began, so this
        // follows it, and runs before the first frame, which the setup schedules 50 ms after it ends.
        renderThread.schedule(() -> install(mcVersion, forgeVersion), 2L, TimeUnit.MILLISECONDS);
        return tick;
    }

    private void install(@Nullable String mcVersion, String forgeVersion) {
        try {
            List<RenderElement> elements = Hidden.get(this, "elements");
            ExileScene scene = new ExileScene(new Text(Hidden.get(this, "font")), versionLine(mcVersion, forgeVersion));
            elements.clear();
            elements.addAll(scene.elements());
        } catch (RuntimeException | LinkageError e) {
            // The stock picture stays: a plain window is better than none.
            LOGGER.error("Could not set up Exilecraft's startup window; NeoForge's own is shown instead", e);
        }
    }

    static String versionLine(@Nullable String mcVersion, @Nullable String forgeVersion) {
        String neo = forgeVersion == null ? "" : forgeVersion.split("-")[0];
        return (mcVersion == null ? "" : "Minecraft " + mcVersion + "   ") + (neo.isEmpty() ? "" : "NeoForge " + neo);
    }

    /**
     * The stock method makes {@code getClass()}'s module read NeoForge's. Called from the stock class on this
     * subclass's module, that is refused (a module may only add its own reads), so this does the same from here: read
     * the NeoForge module, and find the loading overlay's factory that {@link #loadingOverlay} calls at hand-over.
     */
    @Override
    public void updateModuleReads(ModuleLayer layer) {
        Module neoforge = layer.findModule("neoforge").orElseThrow();
        getClass().getModule().addReads(neoforge);
        Class<?> overlay = Class.forName(neoforge, "net.neoforged.neoforge.client.loading.NeoForgeLoadingOverlay");
        if (overlay == null) {
            throw new IllegalStateException("NeoForge has no NeoForgeLoadingOverlay; the startup window cannot hand over");
        }
        Map<String, Method> statics = Arrays.stream(overlay.getMethods())
                .filter(m -> Modifier.isStatic(m.getModifiers()))
                .collect(Collectors.toMap(Method::getName, Function.identity(), (a, b) -> a));
        Hidden.set(this, "loadingOverlay", statics.get("newInstance"));
    }
}
