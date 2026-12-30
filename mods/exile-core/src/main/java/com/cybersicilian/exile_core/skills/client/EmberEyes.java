package com.cybersicilian.exile_core.skills.client;

import com.cybersicilian.exile_core.skills.BlockSense;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.NoticePerks;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector4f;

/** Project the actual heat sources into the HUD. Solid walls never hide or shift their positions. */
public final class EmberEyes {
    private static final int LIMIT = 32;
    private static final int[] X = new int[LIMIT], Y = new int[LIMIT];
    private static int count;
    private static long refresh;
    private static List<BlockPos> sources = List.of();
    private static java.lang.ref.WeakReference<ClientLevel> world = new java.lang.ref.WeakReference<>(null);
    private EmberEyes() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EmberEyes::project);
        NeoForge.EVENT_BUS.addListener(EmberEyes::draw);
    }

    private static void project(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        count = 0;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui || mc.screen != null
                || !FightSync.clientHas(NoticePerks.EMBER_EYES)) return;
        int range = NoticePerks.EMBER_REACH;
        var at = mc.player.blockPosition();
        if (world.get() != mc.level || mc.level.getGameTime() >= refresh) {
            world = new java.lang.ref.WeakReference<>(mc.level);
            refresh = mc.level.getGameTime() + 10;
            sources = BlockSense.near(mc.level,at,range,NoticePerks::ember,LIMIT);
        }
        var camera = event.getCamera().getPosition();
        var clip = new Vector4f();
        for (var pos : sources) {
            if (pos.distSqr(at)>range*range || !mc.level.hasChunkAt(pos)
                    || !NoticePerks.ember(mc.level.getBlockState(pos))) continue;
            clip.set((float)(pos.getX()+.5-camera.x),(float)(pos.getY()+.5-camera.y),(float)(pos.getZ()+.5-camera.z),1)
                    .mul(event.getModelViewMatrix()).mul(event.getProjectionMatrix());
            if (clip.w<=0 || Math.abs(clip.x)>clip.w || Math.abs(clip.y)>clip.w) continue;
            X[count] = Math.round((1+clip.x/clip.w)*mc.getWindow().getGuiScaledWidth()/2);
            Y[count++] = Math.round((1-clip.y/clip.w)*mc.getWindow().getGuiScaledHeight()/2);
        }
    }

    private static void draw(RenderGuiEvent.Post event) {
        var g = event.getGuiGraphics();
        for (int i=0; i<count; i++) {
            int x=X[i], y=Y[i];
            g.fill(x-3,y-3,x+4,y+4,0x38FF630D);
            g.fill(x-2,y-1,x+3,y+2,0xDDAD350A);
            g.fill(x-1,y-3,x+2,y+3,0xEDFFAD36);
            g.fill(x,y-1,x+1,y+2,0xFFFFF6C1);
        }
        count=0;
    }
}
