package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile_core.character.BoonVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.FlawVerbs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;

/** What the local character's traits do to its own eyes and ears: a diver's and a nearsighted one's sight, a deafened ear. */
final class CharacterSenses {
    /** A nearsighted character's fog: where it starts and where it is solid, in blocks. */
    static final float BLUR_NEAR = 20, BLUR_FAR = 48;
    /** How far a diver sees under water. */
    static final float CLEAR_WATER = 96;
    static final double DEAF_PAST = 8;

    private CharacterSenses() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(CharacterSenses::onFog);
        NeoForge.EVENT_BUS.addListener(CharacterSenses::onSound);
    }

    private static boolean has(String verb) {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && Characters.has(p, verb);
    }

    private static void onFog(ViewportEvent.RenderFog e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        if (e.getType() == FogType.WATER && has(BoonVerbs.DIVER)) {
            e.setNearPlaneDistance(-8);
            e.setFarPlaneDistance(Math.max(e.getFarPlaneDistance(), CLEAR_WATER));
            e.setCanceled(true);
        } else if (e.getType() == FogType.NONE && has(FlawVerbs.NEARSIGHTED) && !p.isScoping()) {
            e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(), BLUR_NEAR));
            e.setFarPlaneDistance(Math.min(e.getFarPlaneDistance(), BLUR_FAR));
            e.setCanceled(true);
        }
    }

    /** Foes further off than a deafened ear hears are silent; a sound with no place in the world is left alone. */
    private static void onSound(PlaySoundEvent e) {
        SoundInstance s = e.getSound();
        if (s == null || s.getSource() != SoundSource.HOSTILE || s.isRelative() || !has(FlawVerbs.POWDER_DEAF)) return;
        if (Minecraft.getInstance().player.distanceToSqr(s.getX(), s.getY(), s.getZ()) > DEAF_PAST * DEAF_PAST) e.setSound(null);
    }
}
