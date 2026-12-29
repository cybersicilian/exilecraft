package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile.rules.perf.Detection;
import com.cybersicilian.exile.rules.perf.FpsWatch;
import com.cybersicilian.exile.rules.perf.Hardware;
import com.cybersicilian.exile.rules.perf.GraphicsBudget;
import com.cybersicilian.exile.rules.perf.ManualPins;
import com.cybersicilian.exile.rules.perf.PerfTier;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Graphics profiles: one choice (Auto, Low, Medium, High, Ultra) instead of thirty video settings (docs/performance.md).
 *
 * <p>On the first screen of a launch (the title, or a fresh install's accessibility screen) or on joining a world,
 * whichever comes first: with no saved choice, Auto reads the machine and applies its tier; with Auto on and a
 * different machine (new GPU, heap or memory), it reads again. A fixed tier is never re-applied on
 * launch, so a player's own later tweaks stay. In a world, Auto's {@link FpsWatch} steps the tier down when the median
 * fps stays under the tier's floor or pacing detects sustained stalls, with a toast. Whenever Auto applies a tier it first pins the settings the
 * player changed since its last apply ({@link ManualPins}) and leaves those alone. Picking a fixed tier turns Auto off,
 * applies the whole tier and clears the pins. The choice lives in Video Settings (Sodium's page,
 * {@link SodiumPerfPage}) and in the {@code /graphics} client command.
 */
public final class PerfClient {
    /** What a player can choose. */
    public enum Choice {
        AUTO, LOW, MEDIUM, HIGH, ULTRA;

        PerfTier tier() {
            return this == AUTO ? null : PerfTier.valueOf(name());
        }

        static Choice of(PerfTier t) {
            return valueOf(t.name());
        }
    }

    private static final FpsWatch WATCH = new FpsWatch(FpsWatch.Settings.DEFAULTS);
    private static PerfState state;
    private static Detection.Verdict lastVerdict;
    private static Hardware lastHardware;
    private static boolean started;
    private static long lastFrame;
    private static volatile boolean reduceView, reduceParticles;
    private static long nextVisualCheck;

    public static int pressureDistance(int capped) {
        return reduceView ? Math.min(capped, 4) : capped;
    }

    public static boolean reduceParticles() { return reduceParticles; }

    static boolean managed(PerfState settings, String key, String current) {
        return settings != null && settings.auto() && !settings.pinned().contains(key)
                && current.equals(settings.applied().get(key));
    }

    // Only the client thread changes the temporary caps. Use vanilla's existing options packet
    // on transitions so the server can stop sending distant chunks. Never touch saved options.
    private static void updatePressure(Minecraft mc, long now) {
        if (mc.level == null || mc.player == null || mc.hasSingleplayerServer()) {
            reduceView = reduceParticles = false;
            CompactPacing.viewCap(0);
            nextVisualCheck = 0;
            return;
        }
        if (nextVisualCheck != 0 && now - nextVisualCheck < 0) return;
        nextVisualCheck = now + 1_000_000_000L;
        boolean emergency = CompactPacing.critical();
        reduceParticles = emergency && managed(state, "particles", PerfSettings.text(mc.options.particles().get()));
        boolean limit = emergency && PerfProfiles.launchOption("distance", compact())
                && mc.options.renderDistance().get() > 4
                && managed(state, "render_distance", PerfSettings.text(mc.options.renderDistance().get()));
        if (reduceView != limit) {
            reduceView = limit;
            CompactPacing.viewCap(limit ? 4 : 0);
            mc.options.broadcastOptions();
        }
    }

    private PerfClient() {}

    public static void init() {
        MenuMemory.init();
        // The first screen once loading is done: the title screen, or on a fresh install the accessibility screen.
        // Not any screen with no overlay: Minecraft's constructor opens one before it sets the loading overlay, and
        // applying a profile there (graphics mode -> LevelRenderer.allChanged) reached FramedBlocks' model-cache hook
        // before the model bakery existed and crashed a fresh install's first launch (1 Dec perf tours).
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (Minecraft.getInstance().getOverlay() == null
                    && (e.getScreen() instanceof TitleScreen || e.getScreen() instanceof AccessibilityOnboardingScreen)) {
                startup();
            }
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> {
            startup();
            resetWatch();
        });
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> onFrame());
        NeoForge.EVENT_BUS.addListener(PerfClient::registerCommand);
    }

    /** The memory profile is independent of the selected graphics tier. */
    public static boolean compact() { return PerfProfiles.compact(); }

    /** The choice shown in Video Settings. */
    public static Choice choice() {
        if (state == null) return Choice.AUTO;
        return state.auto() ? Choice.AUTO : Choice.of(state.tier());
    }

    /** Whether shader packs can be chosen (Iris is loaded). */
    public static boolean hasShaders() { return PerfSettings.iris(); }

    /**
     * Sodium's video settings as Ledger leaves, one per {@link VideoTopic} (Quality, Effects, Culling, Performance,
     * Shaders, Misc), {@code shaders} leading the Shaders leaf; empty without Sodium.
     */
    public static java.util.List<com.cybersicilian.exile_core.ledger.client.InkLine.Leaf> videoLeaves(
            java.util.List<com.cybersicilian.exile_core.ledger.client.InkLine> shaders) {
        return PerfSettings.sodium() ? SodiumBridge.pages(shaders) : java.util.List.of();
    }

    /** Whether Iris draws shaders now (false without Iris). */
    public static boolean shadersOn() { return hasShaders() && IrisBridge.shadersOn(); }

    /** Turns shaders on or off (nothing without Iris). */
    public static void shaders(boolean on) { if (hasShaders()) IrisBridge.shaders(on); }

    /** The shader packs in the shaderpacks folder; empty without Iris. */
    public static java.util.List<String> shaderPacks() { return hasShaders() ? IrisBridge.packs() : java.util.List.of(); }

    /** The shader pack Iris loads, or "". */
    public static String shaderPack() { return hasShaders() ? IrisBridge.pack() : ""; }

    /** Loads a shader pack, with shaders on. */
    public static void chooseShaderPack(String pack) { if (hasShaders()) IrisBridge.choose(pack); }

    /** The shaderpacks folder, or null without Iris. */
    public static java.nio.file.Path shaderFolder() { return hasShaders() ? IrisBridge.folder() : null; }

    /** Iris's shader pack screen, or null without Iris. */
    public static net.minecraft.client.gui.screens.Screen shadersScreen(net.minecraft.client.gui.screens.Screen parent) {
        return hasShaders() ? IrisBridge.screen(parent) : null;
    }

    /** The tier in force (what Auto picked, or the fixed one). */
    public static PerfTier tier() {
        return state == null ? PerfTier.MEDIUM : state.tier();
    }

    /** A player's choice: Auto reads the machine again; a tier applies as is. */
    public static void choose(Choice c) {
        if (c == Choice.AUTO) {
            detectAndApply();
        } else {
            PerfTier detected = state == null ? c.tier() : state.detected();
            Map<String, String> applied = PerfApplier.apply(PerfProfiles.get().profile(c.tier()), Set.of());
            setState(new PerfState(false, c.tier(), detected, state == null ? "" : state.fingerprint(), applied, Set.of()));
        }
        resetWatch();
    }

    private static void startup() {
        if (started) return;
        started = true;
        lastHardware = HardwareProbe.read();
        // Compact is independent of graphics Auto and the selected tier. Sample once at startup.
        if (compact()) ExileCore.LOGGER.info("Compact runtime {} threads, heap {} MiB, {} px",
                lastHardware.cpuThreads(), lastHardware.maxHeapMb(), lastHardware.framebufferPixels());
        saveRendererTier(lastHardware);
        state = PerfState.load();
        if (state == null || (state.auto() && !state.fingerprint().equals(HardwareProbe.fingerprint(lastHardware)))) {
            detectAndApply();
        } else {
            ExileCore.LOGGER.info("Graphics: {} {} on {}", state.auto() ? "Auto," : "fixed", state.tier().id(), lastHardware.describe());
        }
    }

    // Only the running game's GL context knows the active renderer. Remember a coarse tier,
    // never a renderer string, account or device identifier. Unknown and stale hints are ignored.
    private static void saveRendererTier(Hardware hw) {
        if (hw.totalRamMb() <= 0) return;
        try {
            var dir = java.nio.file.Path.of(System.getProperty("user.home"), ".exilecraft");
            if (!java.nio.file.Files.isDirectory(dir, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return;
            var rules = PerfProfiles.get().detection();
            PerfTier match = GraphicsBudget.match(rules, hw);
            String tier = match == null ? "UNKNOWN" : match.name();
            if (match != null && GraphicsBudget.dedicated(hw.renderer())) tier += "\ndedicated";
            var temp = java.nio.file.Files.createTempFile(dir, "render-tier-", ".tmp");
            try {
                java.nio.file.Files.writeString(temp, hw.totalRamMb() + "\n" + tier);
                java.nio.file.Files.move(temp, dir.resolve("render-tier"), java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } finally {
                java.nio.file.Files.deleteIfExists(temp);
            }
        } catch (java.io.IOException | RuntimeException ignored) {
            // An unavailable launcher preference must never prevent a client from starting.
        }
    }

    private static GraphicsBudget budget() {
        return GraphicsBudget.choose(PerfProfiles.get().detection(), lastHardware, compact());
    }

    private static void detectAndApply() {
        lastHardware = HardwareProbe.read();
        lastVerdict = budget().explain(PerfProfiles.get().detection(), lastHardware);
        PerfTier t = lastVerdict.tier();
        ExileCore.LOGGER.info("Graphics: Auto picked {} for {} ({})", t.id(), lastHardware.describe(), String.join("; ", lastVerdict.reasons()));
        applyAuto(t, t, HardwareProbe.fingerprint(lastHardware));
    }

    /** Auto puts a tier in force around the settings the player has set by hand, and remembers both. */
    private static void applyAuto(PerfTier tier, PerfTier detected, String fingerprint) {
        Set<String> pinned = state == null ? Set.of() : ManualPins.update(state.pinned(), state.applied(), PerfSettings.now());
        if (!pinned.isEmpty()) ExileCore.LOGGER.info("Graphics: Auto leaves the player's own {} alone", pinned);
        var profiles = PerfProfiles.get();
        var profile = profiles.profile(tier);
        var world = profiles.profile(tier.min(budget().world()));
        Map<String, String> applied = PerfApplier.apply(autoProfile(profile, world), pinned);
        setState(new PerfState(true, tier, detected, fingerprint, applied, pinned));
    }

    // The view and simulation load chunks into host memory. Lighting, filtering and clouds
    // can still use a stronger GPU. Launch caps and the player's manual pins remain in force.
    static PerfProfiles.Profile autoProfile(PerfProfiles.Profile visual, PerfProfiles.Profile world) {
        return new PerfProfiles.Profile(visual.floorFps(), world.renderDistance(), world.simulationDistance(),
                visual.graphics(), visual.smoothLighting(), world.biomeBlend(), world.particles(),
                world.entityDistance(), visual.entityShadows(), visual.mipmaps(), visual.clouds(),
                visual.leaves(), visual.weather(), visual.shaders(), visual.shaderProfile());
    }

    /** The settings Auto leaves alone because the player set them. */
    public static Set<String> pinned() {
        return state == null ? Set.of() : state.pinned();
    }

    private static void setState(PerfState s) {
        state = s;
        s.save();
    }

    private static void resetWatch() {
        WATCH.reset();
        CompactPacing.reset();
        lastFrame = 0;
    }

    private static double currentLimit() { return fpsLimit(Minecraft.getInstance()); }

    private static void onFrame() {
        long now = System.nanoTime();
        Minecraft mc = Minecraft.getInstance();
        CaptureTarget.releaseIdle(now, mc.level != null, mc.screen != null);
        TransitionStorage.endFrame(now, mc.level != null && mc.player != null && mc.screen == null && mc.getOverlay() == null);
        long frame = lastFrame == 0 ? 0 : now - lastFrame;
        lastFrame = now;
        boolean auto = state != null && state.auto() && state.tier() != PerfTier.LOW;
        if (!auto && !CompactPacing.ENABLED) return;
        if (CompactPacing.ENABLED) updatePressure(mc, now);
        boolean eligible = mc.level != null && mc.player != null && mc.screen == null && !mc.isPaused()
                && mc.isWindowActive() && mc.getOverlay() == null && mc.player.isAlive();
        boolean stutter = CompactPacing.frame(frame, eligible, PerfClient::currentLimit);
        if (!eligible) lastFrame = 0;
        if (auto && (stutter || WATCH.onFrame(frame, eligible, PerfClient::activeFloor))) {
            stepDown(mc, stutter);
            resetWatch();
        }
    }

    private static double activeFloor() {
        return FpsWatch.floorUnder(PerfProfiles.get().profile(state.tier()).floorFps(),
                fpsLimit(Minecraft.getInstance()));
    }

    private static double fpsLimit(Minecraft mc) {
        int cap = CompactPacing.limit(mc.options.framerateLimit().get());
        double limit = cap >= 260 ? 0 : cap; // 260 is vanilla's "Unlimited"
        if (mc.options.enableVsync().get()) {
            int hz = mc.getWindow().getRefreshRate();
            if (hz > 0 && (limit == 0 || hz < limit)) limit = hz;
        }
        return limit;
    }

    private static void stepDown(Minecraft mc, boolean stutter) {
        PerfTier from = state.tier();
        PerfTier to = from.down();
        if (stutter) ExileCore.LOGGER.info("Graphics: repeated long frames, Auto steps down from {} to {}", from.id(), to.id());
        else ExileCore.LOGGER.info("Graphics: median {} fps under {}'s floor for a minute; Auto steps down to {}",
                String.format(Locale.ROOT, "%.1f", WATCH.lastMedianFps()), from.id(), to.id());
        applyAuto(to, state.detected(), state.fingerprint());
        SystemToast.addOrUpdate(mc.getToasts(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                Component.translatable("exile_core.graphics.stepped_down", tierName(to)),
                Component.translatable("exile_core.graphics.stepped_down.where"));
    }

    static Component tierName(PerfTier t) {
        return Component.translatable("exile_core.graphics.tier." + t.id());
    }

    private static void registerCommand(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("graphics")
                .executes(ctx -> {
                    report(ctx.getSource(), Minecraft.getInstance());
                    return 1;
                })
                .then(Commands.argument("profile", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (Choice c : Choice.values()) b.suggest(c.name().toLowerCase(Locale.ROOT));
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            String arg = StringArgumentType.getString(ctx, "profile").toUpperCase(Locale.ROOT);
                            Choice c;
                            try {
                                c = Choice.valueOf(arg);
                            } catch (IllegalArgumentException e) {
                                return 0;
                            }
                            choose(c);
                            report(ctx.getSource(), Minecraft.getInstance());
                            return 1;
                        })));
    }

    /** The /graphics command's answer, through its own source (docs/feedback.md: commands reply, nothing else does). */
    private static void report(CommandSourceStack source, Minecraft mc) {
        if (lastHardware == null) lastHardware = HardwareProbe.read();
        if (lastVerdict == null) lastVerdict = budget().explain(PerfProfiles.get().detection(), lastHardware);
        Component tiers = Component.translatable("exile_core.graphics.report",
                choice() == Choice.AUTO ? Component.translatable("exile_core.graphics.choice.auto") : tierName(tier()),
                tierName(tier()), tierName(lastVerdict.tier()), mc.getFps());
        Component why = Component.literal(lastHardware.describe() + ": " + String.join("; ", lastVerdict.reasons()));
        source.sendSuccess(() -> tiers, false);
        source.sendSuccess(() -> why, false);
        if (choice() == Choice.AUTO && !pinned().isEmpty()) {
            Component pins = Component.translatable("exile_core.graphics.report.pinned", String.join(", ", pinned()));
            source.sendSuccess(() -> pins, false);
        }
    }
}
