package com.cybersicilian.exile_core.music.client;

import com.cybersicilian.exile_core.client.optional.OptionalParts;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.music.ExileMusic;
import com.cybersicilian.exile_core.music.MusicLayer;
import com.cybersicilian.exile_core.scene.client.SceneClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.Holder;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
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
 * <p>With exile/ambient, ground pieces play once and the local bed fills the pause before the next.
 *
 * <p>Inside a fight a hand-over waits for the bar (#1256): while a boss's track with a cue sheet plays
 * ({@link CueSheets}), a phase's section or anything pushed over it starts on that track's next bar line, one bar
 * at most, and a phase change crossfades over one beat. A hard stop (the killing blow) never waits.
 *
 * <p>Death takes the music with it: everything fades over two seconds, nothing plays while the player is down, and
 * the breath after they stand again is a minute.
 *
 * <p>Every hand-over is written to the log as one line ({@link #trace}; at INFO with {@code -Dexile.music.trace=true},
 * else DEBUG), and the last of them are kept for a test or a tour to read.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class MusicDirector {
    /** No ground music for this long after a place, event or boss ends ({@code score-and-scenes.md} "Breath"). */
    private static final int BREATH = 90 * 20;
    /** After a death: the music is gone in two seconds, and stays away a minute once the player stands again. */
    private static final int DEATH_FADE = 40, DEATH_BREATH = 60 * 20;
    /** How many hand-overs {@link #trace} keeps. */
    private static final int TRACE_KEPT = 64;
    private static final boolean TRACE_LOUD = Boolean.getBoolean("exile.music.trace");
    /** How often a track that stopped on its own (a sound engine reload) may be started again. */
    private static final int RETRY = 100;
    /** How fast the duck goes down and comes back up, in dB a tick: a tell's dip lands within its first two ticks. */
    private static final float DIP_DB = 2f, RISE_DB = 0.5f;

    private static FadingMusic playing;
    private static ExileMusic.Wanted now;
    private static final List<FadingMusic> leaving = new ArrayList<>();
    private static int breath;
    private static boolean scene;
    private static int retry;
    private static float ducked;
    /** Ticks this director has run (not while paused): what a track's bars are counted on. */
    private static long clock;
    /** {@link #clock} when the track now playing sounded its first beat. */
    private static long startedAt;
    /** A hand-over waiting for the bar: the track it goes to, and the {@link #clock} tick of the bar line. */
    private static net.minecraft.resources.ResourceLocation waitingFor;
    private static long handAt;
    private static int waitedFade = -1;
    private static boolean died;
    private static final java.util.ArrayDeque<String> TRACE = new java.util.ArrayDeque<>();

    private MusicDirector() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        if (mc.level == null) {
            stopAll();
            return;
        }
        clock++;
        SoundManager sounds = mc.getSoundManager();
        leaving.removeIf(m -> m.isStopped() || !sounds.isActive(m));
        duck();
        if (retry > 0) {
            retry--;
        }
        var sting = ExileMusic.takeSting();
        boolean enabled = mc.player != null;
        boolean ambient = enabled && AmbientScore.INSTALLED;
        // the soundtrack switched off (OptionalParts): our tracks fade out and vanilla's music comes back
        ExileMusic.Wanted want = SceneClient.scored() || !OptionalParts.soundtrack() ? null : ExileMusic.clientWanted();
        if (!enabled) want = null;
        if (want != null && !silent(want) && sounds.getSoundEvent(want.track()) == null) {
            want = ExileMusic.clientWanted(t -> sounds.getSoundEvent(t) != null);
        }
        boolean scored = SceneClient.scored();
        boolean boss = want != null && want.layer() == MusicLayer.BOSS;
        if (!scored && boss && SceneClient.musicPlaying()) SceneClient.stopMusic();
        boolean cue = scored || SceneClient.musicPlaying();
        if (breath > 0) breath--;
        if (!enabled) breath = 0;
        else if (scene && !cue) breath = BREATH;
        scene = cue;
        boolean ended = playing != null && retry == 0 && !sounds.isActive(playing);
        if (cue) {
            want = null;
        } else if (ambient && !boss && sting != null && sounds.getSoundEvent(sting) != null) {
            want = new ExileMusic.Wanted(MusicLayer.SCENE, sting);
        } else if (ambient && !boss && now != null && now.layer() == MusicLayer.SCENE && !ended) {
            want = now;
        } else if (ambient) {
            if (now != null && now.layer().breath && (want == null || !want.layer().breath)) {
                breath = now.layer() == MusicLayer.SCENE ? 60 * 20 : BREATH;
            }
            want = AmbientScore.route(mc, want, now, ended, breath);
        }
        int asked = ExileMusic.takeClientFade();
        boolean dead = mc.player != null && mc.player.isDeadOrDying();
        if (dead) {
            died = true;
            want = null;
            asked = DEATH_FADE;
        } else if (died) {
            died = false;
            breath = DEATH_BREATH;
        }
        if (waitsForBar(sounds, want, asked)) {
            if (!want.track().equals(waitingFor)) {
                waitingFor = want.track();
                handAt = clock + CueSheets.of(now.track()).toNextBar(clock - startedAt);
                waitedFade = -1;
            }
            if (asked >= 0) waitedFade = asked;
            if (clock < handAt) return; // what plays runs on to its bar line
            if (asked < 0) asked = waitedFade;
        }
        boolean onTheBar = waitingFor != null && want != null && want.track().equals(waitingFor);
        waitingFor = null;
        if (want != null && now != null && want.track().equals(now.track())) {
            now = want; // the same track, perhaps on another layer now: keep it going
            if (!silent(want) && !sounds.isActive(playing) && retry == 0) {
                playing = start(sounds, want, 0, false);
                retry = RETRY;
            }
            return;
        }
        // One beat's crossfade between the sections of one track (a boss's phases), on its bar line.
        int beat = onTheBar && now != null && CueSheets.sameTrack(now.track(), want.track())
                ? (int) Math.max(1, Math.round(CueSheets.of(now.track()).beatTicks())) : -1;
        if (now != null) {
            int out = beat > 0 ? beat : outgoing(want, asked);
            trace(name(now) + " -> " + (want == null ? "nothing" : name(want)) + ": out over " + out + " ticks"
                    + (onTheBar ? ", on the bar" : "") + (want == null && now.layer().breath ? ", then the breath" : ""));
            if (playing != null) {
                playing.fadeOut(out);
                leaving.add(playing);
            }
            if (enabled && !ambient && want == null && now.layer().breath) {
                breath = BREATH;
            }
            playing = null;
            now = null;
        }
        if (want == null) {
            return;
        }
        mc.getMusicManager().stopPlaying();
        int in = beat > 0 ? beat : want.layer().fadeIn;
        trace("start " + name(want) + (silent(want) ? " (held silence)" : ": in over " + in + " ticks"));
        playing = silent(want) ? null : start(sounds, want, in, true);
        now = want;
    }

    /**
     * Whether the hand-over to {@code want} waits for the bar line of what plays: a fight's track with a cue sheet
     * is playing, and what replaces it is another section of the fight or something pushed over it. Never for a hard
     * stop, a track ending with nothing above it, or the same track going on.
     */
    private static boolean waitsForBar(SoundManager sounds, ExileMusic.Wanted want, int asked) {
        if (want == null || now == null || playing == null || asked == 0 || silent(want)) return false;
        if (now.layer() != MusicLayer.BOSS || want.layer() != MusicLayer.BOSS && !want.layer().above(MusicLayer.BOSS)) return false;
        if (want.track().equals(now.track()) || !sounds.isActive(playing)) return false;
        return CueSheets.of(now.track()) != null;
    }

    private static String name(ExileMusic.Wanted w) {
        return w.layer() + " " + w.track();
    }

    /** One line of what the director did, to the log and to the kept list ({@link #traced}). */
    private static void trace(String what) {
        String line = "t" + clock + " " + what;
        if (TRACE_LOUD) ExileCore.LOGGER.info("[music] {}", line);
        else ExileCore.LOGGER.debug("[music] {}", line);
        TRACE.addLast(line);
        while (TRACE.size() > TRACE_KEPT) TRACE.removeFirst();
    }

    /** The last hand-overs, oldest first: what changed to what, how fast, and whether it waited for the bar. */
    public static List<String> traced() {
        return List.copyOf(TRACE);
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
        if (asked == 0) return 0;
        if (SceneClient.scored()) {
            return MusicLayer.SCENE.cutIn;
        }
        if (want != null && (want.layer().above(now.layer()) || want.layer() == now.layer())) {
            return want.layer().cutIn;
        }
        return asked >= 0 ? asked : now.layer().fadeOut;
    }

    private static FadingMusic start(SoundManager sounds, ExileMusic.Wanted want, int fadeIn, boolean opening) {
        boolean once = AmbientScore.INSTALLED && (want.layer() == MusicLayer.GROUND || want.layer() == MusicLayer.SCENE);
        var track = want.track();
        if (AmbientScore.INSTALLED && want.layer() == MusicLayer.BOSS && sectioned(track)) {
            var intro = track.withSuffix(".intro");
            var loop = track.withSuffix(".phase1");
            if (sounds.getSoundEvent(intro) != null && sounds.getSoundEvent(loop) != null) {
                track = opening ? intro : loop;
                once = opening;
            }
        }
        FadingMusic m = new FadingMusic(track, fadeIn, !once);
        startedAt = clock;
        retry = RETRY;
        m.duck((float) Math.pow(10, -ducked / 20));
        sounds.play(m);
        return m;
    }

    /**
     * Whether a boss's track opens on its own {@code intro} before it loops {@code phase1}: its cue sheet names both
     * sections; for a track cut before sheets were read, the old list ({@link AmbientScore#sectioned}).
     */
    private static boolean sectioned(net.minecraft.resources.ResourceLocation track) {
        CueSheets.Sheet sheet = CueSheets.section(track).isEmpty() ? CueSheets.of(track) : null;
        if (sheet != null) return sheet.sections().contains("intro") && sheet.sections().contains("phase1");
        return AmbientScore.sectioned(track);
    }

    @SubscribeEvent
    static void select(SelectMusicEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TitleScreen && AmbientScore.INSTALLED
                && mc.getSoundManager().getSoundEvent(ExileMusic.track("F01")) != null) {
            var title = SoundEvent.createVariableRangeEvent(ExileMusic.track("F01"));
            e.setMusic(new Music(Holder.direct(title), 0, 0, true));
        } else if (now != null || breath > 0 || SceneClient.scored()) { // a held silence keeps vanilla's music off too
            e.setMusic(null);
        }
    }

    @SubscribeEvent
    static void leave(ClientPlayerNetworkEvent.LoggingOut e) {
        ExileMusic.clientClear();
        SceneClient.stopMusic();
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
        scene = false;
        retry = 0;
        waitingFor = null;
        waitedFade = -1;
        died = false;
        AmbientScore.reset();
    }
}
