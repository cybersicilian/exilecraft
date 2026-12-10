package com.cybersicilian.exile_core.music.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.music.ExileMusic;
import com.cybersicilian.exile_core.music.MusicLayer;
import com.cybersicilian.exile_core.scene.client.SceneClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/**
 * Plays the tracks the server pushes ({@link ExileMusic}): the highest layer's latest track loops, and a change hands
 * over as the layers say ({@link MusicLayer}: a crossfade into a place, a one-second cut under a boss, a fade out). While
 * it plays, and for the breath after a place, event or boss ends, vanilla's music is held off through
 * {@link SelectMusicEvent}. A scene with its own music cue plays it, so the director steps aside while one runs; a
 * scene without one (a boss's reveal, on the boss's track) leaves the director playing.
 *
 * <p>What must be heard over the score ducks it ({@link ExileMusic#duck}): the deepest hold counts, the music dips
 * quickly and comes back slowly, and a fading track ducks with the rest.
 *
 * <p>#1256 so far: layers, hand-overs and ducking. Gaps, beds and sections from cue sheets follow.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class MusicDirector {
    /** No ground music for this long after a place, event or boss ends ({@code score-and-scenes.md} "Breath"). */
    private static final int BREATH = 90 * 20;
    /** How often a track that stopped on its own (a sound engine reload) may be started again. */
    private static final int RETRY = 100;
    /** How fast the duck goes down and comes back up, in dB a tick: a tell's dip lands within its first two ticks. */
    private static final float DIP_DB = 2f, RISE_DB = 0.5f;

    private static FadingMusic playing;
    private static ExileMusic.Wanted now;
    private static final List<FadingMusic> leaving = new ArrayList<>();
    private static int breath;
    private static int retry;
    private static float ducked;

    private MusicDirector() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            stopAll();
            return;
        }
        SoundManager sounds = mc.getSoundManager();
        leaving.removeIf(FadingMusic::isStopped);
        duck();
        if (retry > 0) {
            retry--;
        }
        ExileMusic.Wanted want = SceneClient.scored() ? null : ExileMusic.clientWanted();
        if (want != null && !silent(want) && sounds.getSoundEvent(want.track()) == null) {
            want = null; // no sound for it yet: leave vanilla's music be
        }
        if (want != null && SceneClient.sounding(want.track())) {
            want = null; // a scene's cue of this very track plays on: let it finish, then loop it from the top
        }
        int asked = ExileMusic.takeClientFade();
        if (want != null && now != null && want.track().equals(now.track())) {
            now = want; // the same track, perhaps on another layer now: keep it going
            if (!silent(want) && !sounds.isActive(playing) && retry == 0) {
                playing = start(sounds, want, 0);
                retry = RETRY;
            }
            return;
        }
        if (now != null) {
            if (playing != null) {
                playing.fadeOut(outgoing(want, asked));
                leaving.add(playing);
            }
            if (want == null && now.layer().breath) {
                breath = BREATH;
            }
            playing = null;
            now = null;
        }
        if (want == null) {
            if (breath > 0) {
                breath--;
            }
            return;
        }
        mc.getMusicManager().stopPlaying();
        playing = silent(want) ? null : start(sounds, want, want.layer().fadeIn);
        now = want;
    }

    /** Eases the music toward the deepest duck held this tick and scales every track of ours by it. */
    private static void duck() {
        float target = ExileMusic.tickClientDuck();
        ducked = target > ducked ? Math.min(target, ducked + DIP_DB) : Math.max(target, ducked - RISE_DB);
        float scale = (float) Math.pow(10, -ducked / 20);
        if (playing != null) {
            playing.duck(scale);
        }
        leaving.forEach(m -> m.duck(scale));
    }

    /** Whether {@code want} is {@link ExileMusic#SILENCE}: held like a track, with nothing to play. */
    private static boolean silent(ExileMusic.Wanted want) {
        return want.track().equals(ExileMusic.SILENCE);
    }

    /** How fast the track now playing goes when {@code want} replaces it (null: nothing does). */
    private static int outgoing(ExileMusic.Wanted want, int asked) {
        if (SceneClient.scored()) {
            return MusicLayer.SCENE.cutIn;
        }
        if (want != null && (want.layer().above(now.layer()) || want.layer() == now.layer())) {
            return want.layer().cutIn;
        }
        return asked >= 0 ? asked : now.layer().fadeOut;
    }

    private static FadingMusic start(SoundManager sounds, ExileMusic.Wanted want, int fadeIn) {
        FadingMusic m = new FadingMusic(want.track(), fadeIn);
        m.duck((float) Math.pow(10, -ducked / 20));
        sounds.play(m);
        return m;
    }

    @SubscribeEvent
    static void select(SelectMusicEvent e) {
        if (now != null || breath > 0) { // a held silence keeps vanilla's music off too
            e.setMusic(null);
        }
    }

    @SubscribeEvent
    static void leave(ClientPlayerNetworkEvent.LoggingOut e) {
        ExileMusic.clientClear();
        stopAll();
    }

    private static void stopAll() {
        if (playing != null) {
            playing.fadeOut(0);
        }
        leaving.forEach(m -> m.fadeOut(0));
        leaving.clear();
        playing = null;
        now = null;
        breath = 0;
        ducked = 0f;
    }
}
