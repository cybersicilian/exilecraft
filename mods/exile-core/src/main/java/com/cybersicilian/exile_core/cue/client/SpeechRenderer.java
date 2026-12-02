package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.scene.client.Cinematics;
import com.cybersicilian.exile_core.tongue.client.TongueText;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * The client half of {@link Words}: speech bubbles that ride over a speaker's head, and the parchment a document
 * opens on. A bubble is parchment-coloured with dark ink, wraps narrow, stays long enough to read and fades; one per
 * speaker (a new line replaces the last).
 */
public final class SpeechRenderer {
    static final int WRAP = 140, MAX_ROWS = 4, PAGE_WIDTH = 114, PAGE_ROWS = 14;
    static final int INK = 0x3A2A18, PAPER = 0xE6D5AE;
    static final long FADE_MS = 400;

    /** {@code at} is where the speaker was last seen, so a line outlives a speaker who walks off or is gone. */
    static final class Bubble {
        final List<FormattedCharSequence> rows;
        final long born, life;
        Vec3 at;

        Bubble(List<FormattedCharSequence> rows, long born, long life, Vec3 at) {
            this.rows = rows;
            this.born = born;
            this.life = life;
            this.at = at;
        }
    }

    static final Map<Integer, Bubble> LIVE = new LinkedHashMap<>();

    private SpeechRenderer() {}

    public static void init() {
        Words.onSay = SpeechRenderer::say;
        Words.onRead = SpeechRenderer::read;
        NeoForge.EVENT_BUS.addListener(SpeechRenderer::render);
    }

    static void say(Words.Say s) {
        Minecraft mc = Minecraft.getInstance();
        Entity who = mc.level == null ? null : mc.level.getEntity(s.speaker());
        if (who == null) return;
        Font font = mc.font;
        Component line = TongueText.of(s.line(), s.heard());
        List<FormattedCharSequence> rows = font.split(line, WRAP);
        if (rows.size() > MAX_ROWS) rows = new ArrayList<>(rows.subList(0, MAX_ROWS));
        int chars = line.getString().length();
        LIVE.put(s.speaker(), new Bubble(rows, System.currentTimeMillis(), Mth.clamp(1600L + chars * 55L, 2200L, 7000L), top(who, 1f)));
    }

    /** Lays the lines out onto book pages (no line split across pages) and opens them. */
    static void read(Words.Read r) {
        Minecraft mc = Minecraft.getInstance();
        List<Component> pages = new ArrayList<>();
        MutableComponent page = null;
        int used = 0;
        for (int n = 0; n < r.lines().size(); n++) {
            Component line = n < r.from() ? r.lines().get(n) : TongueText.of(r.lines().get(n), r.heard());
            int rows = Math.max(1, mc.font.split(line, PAGE_WIDTH).size());
            if (page != null && used + rows > PAGE_ROWS) {
                pages.add(page);
                page = null;
                used = 0;
            }
            if (page == null) page = Component.empty().append(line);
            else page.append("\n").append(line);
            used += rows;
        }
        if (page != null) pages.add(page);
        mc.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(pages)));
    }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || LIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            LIVE.clear();
            return;
        }
        if (Cinematics.guiHidden()) return;   // speech shows in scenes
        long now = System.currentTimeMillis();
        Camera cam = e.getCamera();
        Vec3 c = cam.getPosition();
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Iterator<Map.Entry<Integer, Bubble>> it = LIVE.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Bubble> en = it.next();
            Bubble b = en.getValue();
            long age = now - b.born;
            Entity who = mc.level.getEntity(en.getKey());
            if (age > b.life) {
                it.remove();
                continue;
            }
            if (who != null && !who.isRemoved()) b.at = top(who, pt);
            Vec3 at = b.at;
            float fade = Mth.clamp(Math.min(age, b.life - age) / (float) FADE_MS, 0f, 1f);
            pose.pushPose();
            pose.translate(at.x - c.x, at.y - c.y, at.z - c.z);
            pose.mulPose(cam.rotation());
            pose.scale(0.022f, -0.022f, 0.022f);
            bubble(pose.last().pose(), buffers, mc.font, b.rows, fade);
            pose.popPose();
        }
        buffers.endBatch();
    }

    /** Just above the speaker's head, and above the name plate if they show one. */
    static Vec3 top(Entity who, float pt) {
        return who.getPosition(pt).add(0, who.getBbHeight() + (who.isCustomNameVisible() ? 0.85 : 0.55), 0);
    }

    static void bubble(Matrix4f m, MultiBufferSource buffers, Font font, List<FormattedCharSequence> rows, float fade) {
        int ink = Math.max(8, (int) (fade * 255)) << 24 | INK;
        int paper = (int) (fade * 0xD8) << 24 | PAPER;
        float top = -rows.size() * 10f;
        // Two passes, as vanilla name tags do: the paper (with the ink under it), then the ink again with a polygon
        // offset so the paper can't cover it (one pass left the words faint behind the paper in game, #246).
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < rows.size(); i++) {
                FormattedCharSequence row = rows.get(i);
                float x = -font.width(row) / 2f;
                font.drawInBatch(row, x, top + i * 10f, ink, false, m, buffers,
                        pass == 0 ? Font.DisplayMode.NORMAL : Font.DisplayMode.POLYGON_OFFSET, pass == 0 ? paper : 0,
                        LightTexture.FULL_BRIGHT);
            }
        }
    }
}
