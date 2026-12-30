package com.cybersicilian.exile_core.scene.client;

import com.cybersicilian.exile_core.killcam.client.KillCamClient;
import com.cybersicilian.exile_core.skills.FightSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/** Move only the view. The body, interaction reach and server position stay in bed. */
public final class DreamView {
    private DreamView() {}

    public static boolean active() {
        var p = Minecraft.getInstance().player;
        return p != null && p.isSleeping() && FightSync.clientHas("napping.dream_walk") && Screen.hasAltDown();
    }

    @Nullable
    static KillCamClient.Pose pose(BlockGetter level) {
        var mc = Minecraft.getInstance();
        if (level != mc.level || !active()) return null;
        var bed = mc.player.getSleepingPos().orElse(null);
        if (bed == null) return null;
        var w = mc.getWindow();
        float turn = (float)(360*mc.mouseHandler.xpos()/Math.max(1,w.getScreenWidth()));
        double height = Math.clamp(1-mc.mouseHandler.ypos()/Math.max(1,w.getScreenHeight()),0,1);
        float pitch = (float)(10+height*72);
        var at = bed.getCenter().subtract(Vec3.directionFromRotation(pitch,turn).scale(4+28*height));
        return new KillCamClient.Pose(at,turn,pitch);
    }
}
