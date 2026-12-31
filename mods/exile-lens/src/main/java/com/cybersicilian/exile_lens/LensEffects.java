package com.cybersicilian.exile_lens;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.commands.Commands;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Opt-in adapter for private effects-only shoots. No tour, camera, settings,
 * network command or world mutation is required. No listener when disabled.
 */
final class LensEffects {
    private static final String ROOT = System.getProperty(LensCaptureClock.PROPERTY);
    private static volatile LensCaptureClock.Take active;
    private static LensCaptureClock clock;
    private static Exception failure;
    private long next;
    private boolean online;

    static void install() {
        if (enabled()) NeoForge.EVENT_BUS.register(new LensEffects());
    }

    static boolean enabled() { return ROOT != null; }

    private static void checkMix(Minecraft mc) throws IOException {
        var options = mc.options;
        if (options.getSoundSourceVolume(SoundSource.MUSIC) != 0
                || options.getSoundSourceVolume(SoundSource.RECORDS) != 0
                || !(options.getSoundSourceVolume(SoundSource.MASTER) > 0)
                || !(options.getSoundSourceVolume(SoundSource.BLOCKS) > 0))
            throw new IOException("Mute music and records and enable master and blocks in the private instance");
    }

    private static LensCaptureClock session(Minecraft mc) throws IOException {
        if (failure != null) throw new IOException("Capture disabled for this process", failure);
        if (clock == null) {
            var process = ProcessHandle.current();
            var start = process.info().startInstant().orElseThrow(() -> new IOException("Unknown process start"));
            clock = LensCaptureClock.claim(ROOT, System.getenv("XDG_CONFIG_HOME"), System.getenv("ALSOFT_DRIVERS"),
                    mc.gameDirectory.toPath(), start.toEpochMilli(), process.pid());
        }
        return clock;
    }

    static LensCaptureClock.Take open(Minecraft mc, Path dir, String name, int fps) throws IOException {
        if (!enabled()) return null;
        checkMix(mc);
        if (mc.player == null || mc.level == null) throw new IOException("Join the private game before recording");
        var take = session(mc).open(dir, name, fps, System.nanoTime());
        active = take;
        return take;
    }

    static void detach(LensCaptureClock.Take take) {
        if (take == active) active = null;
    }

    @SubscribeEvent
    public void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        if (failure != null || mc.player == null || mc.level == null || now < next) return;
        next = now + 100_000_000L;
        try {
            var capture = session(mc);
            if (active == null) {
                capture.observe(now);
                if (!online && capture.moving()) {
                    online = true;
                    ExileLens.LOGGER.info("Exile Lens: Wave mixer advancing");
                }
            } else {
                checkMix(mc);
                active.anchor(now, "MIX", "-");
            }
        } catch (IOException | RuntimeException ex) {
            failure = ex;
            if (active != null) {
                active.failed(ex);
                LensRecorder.stop();
            }
            ExileLens.LOGGER.error("Exile Lens: rejected effects capture", ex);
        }
    }

    @SubscribeEvent
    public void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        if (active != null) LensRecorder.stop();
    }

    private static boolean excluded(SoundInstance sound) {
        return sound.getSource() == SoundSource.MUSIC || sound.getSource() == SoundSource.RECORDS
                || LensCaptureClock.musical(sound.getLocation().getPath());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void filter(PlaySoundEvent event) {
        var sound = event.getSound();
        if (sound != null && excluded(sound)) event.setSound(null);
    }

    @SubscribeEvent
    public void effect(PlaySoundSourceEvent event) { dispatch(event.getSound()); }

    @SubscribeEvent
    public void streaming(PlayStreamingSourceEvent event) { dispatch(event.getSound()); }

    private static void dispatch(SoundInstance sound) {
        var take = active;
        if (take == null || sound == null) return;
        take.sound(System.nanoTime(), excluded(sound) ? "REJECT" : "FX",
                sound.getLocation() + " " + sound.getSource().name() + " " + sound.getVolume() + " " + sound.getPitch());
    }

    /** The regular @record and @mark steps work too. Keep hands-on sessions
     * independent of tour setup, in particular flight and graphics settings. */
    @SubscribeEvent
    public void commands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("lens")
            .then(Commands.literal("record").then(Commands.argument("take", StringArgumentType.word())
                .executes(ctx -> {
                    String name = StringArgumentType.getString(ctx, "take");
                    if (!LensCaptureClock.valid(name, 30) || (LensRecorder.recording() && !name.equals("stop"))) return 0;
                    LensRecorder.command(Minecraft.getInstance(), name);
                    return LensRecorder.recording() || name.equals("stop") ? 1 : 0;
                })))
            .then(Commands.literal("mark").then(Commands.argument("label", StringArgumentType.greedyString())
                .executes(ctx -> {
                    if (!LensRecorder.recording()) return 0;
                    LensRecorder.mark(StringArgumentType.getString(ctx, "label"));
                    return 1;
                }))));
    }
}
