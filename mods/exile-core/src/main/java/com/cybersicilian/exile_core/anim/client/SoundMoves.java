package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.anim.Moves;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Sounds as moments (docs/animation.md): many actions already tell the client by a sound (a misfire's click, a
 * shield's clang, a bite, a howl), some from mods we never compile against. A sound registered here that plays at the
 * local player fires its {@link Moves} moment, so the body answers with no new packet. Register at client setup.
 */
public final class SoundMoves {
    /** How near the local player's feet a sound must play to be theirs, in blocks. */
    static final double NEAR = 2.5;

    private record Cue(String moment, Predicate<LocalPlayer> when) {}

    private static final Map<ResourceLocation, List<Cue>> CUES = new HashMap<>();
    private static boolean listening;

    private SoundMoves() {}

    /** The sound event {@code sound}, played at the local player while {@code when} holds, fires {@code moment}. */
    public static synchronized void on(ResourceLocation sound, String moment, Predicate<LocalPlayer> when) {
        CUES.computeIfAbsent(sound, k -> new ArrayList<>()).add(new Cue(moment, when));
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(SoundMoves::onSound);
        }
    }

    public static void on(ResourceLocation sound, String moment) {
        on(sound, moment, p -> true);
    }

    private static void onSound(PlaySoundEvent e) {
        SoundInstance s = e.getOriginalSound();
        if (s == null) return;
        List<Cue> cues = CUES.get(s.getLocation());
        if (cues == null) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || p.distanceToSqr(s.getX(), s.getY(), s.getZ()) > NEAR * NEAR) return;
        for (Cue c : cues) if (c.when().test(p)) Moves.moment(c.moment());
    }
}
