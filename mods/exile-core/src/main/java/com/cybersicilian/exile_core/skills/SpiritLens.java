package com.cybersicilian.exile_core.skills;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;

/** Client rendering only, bounded to the capture action even if a third-party task aborts. */
public final class SpiritLens {
    private SpiritLens() {}
    private static long expires;
    public static void begin() {
        if (FightSync.clientHas(OddJobsWaveNinePerks.SPIRIT_PHOTOGRAPHY))
            expires = net.minecraft.Util.getMillis()+3000;
    }
    public static void end() { expires = 0; }
    public static boolean visible(LivingEntity subject) {
        return expires != 0 && subject.isInvisible() && exposing(subject);
    }

    public static boolean exposing(net.minecraft.world.entity.Entity subject) {
        if (expires == 0 || net.minecraft.Util.getMillis() >= expires || subject.isSpectator()) return false;
        var camera = Minecraft.getInstance().getCameraEntity();
        return camera != null && subject != camera && camera.distanceToSqr(subject)<=24*24;
    }
}
