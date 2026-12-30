package com.cybersicilian.exile_core.scene.client;

import com.cybersicilian.exile_core.killcam.client.KillCamClient;
import javax.annotation.Nullable;
import net.minecraft.world.level.BlockGetter;

/**
 * The one place the camera is taken from the player: {@code mixin/KillCamCameraMixin} asks here every frame. A scene
 * wins over a kill cam (a scene stops any kill cam when it starts); with neither, the player keeps their view.
 */
public final class CameraDirector {
    private CameraDirector() {}

    @Nullable
    public static KillCamClient.Pose pose(BlockGetter level, float partialTick) {
        KillCamClient.Pose scene = SceneClient.cameraPose(level, partialTick);
        if (scene != null) return scene;
        var kill = KillCamClient.pose(level, partialTick);
        return kill != null ? kill : DreamView.pose(level);
    }
}
