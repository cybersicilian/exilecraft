package com.cybersicilian.exile_core.music.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * One music track that fades in when it starts and fades out when told, then stops itself; the director's
 * duck ({@link #duck}) scales whatever its fade has reached. Its pitch eases toward {@link MusicDetune}'s (#2379).
 */
final class FadingMusic extends AbstractTickableSoundInstance {
    private float gain;
    private float step;
    private float duck = 1f;

    FadingMusic(ResourceLocation track, int fadeIn, boolean repeat) {
        super(SoundEvent.createVariableRangeEvent(track), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
        looping = repeat;
        delay = 0;
        relative = true;
        attenuation = Attenuation.NONE;
        gain = fadeIn <= 0 ? 1f : 0f;
        step = fadeIn <= 0 ? 0f : 1f / fadeIn;
        volume = gain;
    }

    /** Scales the track by {@code duck} (1 is full), on top of its fade. */
    void duck(float duck) {
        this.duck = duck;
        volume = gain * duck;
    }

    /** Fades out over {@code ticks} (0 stops it now). */
    void fadeOut(int ticks) {
        if (ticks <= 0 || gain <= 0f) {
            stop();
        } else {
            step = -gain / ticks;
        }
    }

    @Override
    public void tick() {
        gain = Math.max(0f, Math.min(1f, gain + step));
        volume = gain * duck;
        pitch += (MusicDetune.target() - pitch) * MusicDetune.EASE;
        if (step < 0 && gain <= 0f) {
            stop();
        }
    }

    /** It starts at nothing and fades in, so it must start silent rather than be skipped. */
    @Override
    public boolean canStartSilent() {
        return true;
    }
}
