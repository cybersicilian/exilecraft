package com.cybersicilian.exile_core.lockpick.client;

import com.cybersicilian.exile.rules.lockpick.PickSession.Feel;
import com.cybersicilian.exile_core.lockpick.LockPicking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * The client half of lockpicking (#1431): opens and feeds {@link LockPickScreen} and plays what the pick feels; starts
 * the client's view of locks ({@link LockSightClient}) and the padlocks drawn on them ({@link PadlockRenderer}, #1449).
 */
public final class LockPickClient {
    private LockPickClient() {}

    public static void init() {
        LockPicking.onView = LockPickClient::onView;
        LockSightClient.init();
        PadlockRenderer.init();
    }

    private static void onView(LockPicking.View v) {
        Minecraft mc = Minecraft.getInstance();
        LockPickScreen open = mc.screen instanceof LockPickScreen s ? s : null;
        if (v.state() == LockPicking.PICKING && open == null) {
            mc.setScreen(new LockPickScreen(v));
            return;
        }
        if (open != null) open.update(v);
        if (v.state() == LockPicking.PICKING || v.state() == LockPicking.OPENED || v.state() == LockPicking.BROKE) feel(v.feel(), v.state());
    }

    /** What a lift sounds like through the pick: a spring's tick, a pin's grind, a set's click, the pins falling. */
    static void feel(Feel feel, int state) {
        SoundEvent sound;
        float pitch;
        if (state == LockPicking.BROKE) {
            sound = SoundEvents.ITEM_BREAK; pitch = 1.4f;
        } else switch (feel) {
            case SPRING -> { sound = SoundEvents.NOTE_BLOCK_HAT.value(); pitch = 1.9f; }
            case STIFF -> { sound = SoundEvents.TRIPWIRE_ATTACH; pitch = 1.7f; }
            case FALSE_SET -> { sound = SoundEvents.GRINDSTONE_USE; pitch = 2f; }   // Spool Sense only
            case CLICK -> { sound = SoundEvents.TRIPWIRE_CLICK_ON; pitch = 1.9f; }
            case OVERSET, SLIP -> { sound = SoundEvents.CHAIN_FALL; pitch = 1.3f; }
            case OPEN -> { sound = SoundEvents.IRON_TRAPDOOR_OPEN; pitch = 1.5f; }
            default -> { return; }
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }
}
