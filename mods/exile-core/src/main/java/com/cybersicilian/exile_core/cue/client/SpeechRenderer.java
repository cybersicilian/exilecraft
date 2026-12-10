package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.music.ExileMusic;
import com.cybersicilian.exile_core.scene.client.Cinematics;
import com.cybersicilian.exile_core.tongue.client.TongueText;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.client.renderer.RenderType;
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
 * opens on. A bubble is a dusk panel with cream words, wraps narrow, stays long enough to read and fades; one per
 * speaker (a new line replaces the last).
 */
public final class SpeechRenderer {
    static final int WRAP = 140, MAX_ROWS = 4, PAGE_WIDTH = 114, PAGE_ROWS = 14;
    static final int PANEL_ALPHA = 0xEC, PAD = 4, ROW = 10;
    /** How far in front of their panel the words are drawn, in the bubble's pixels. */
    static final float WORDS_NEARER = 0.2f;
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
        long life = Mth.clamp(1600L + chars * 55L, 2200L, 7000L);
        LIVE.put(s.speaker(), new Bubble(rows, System.currentTimeMillis(), life, top(who, 1f)));
        // a line is only sent within earshot, so every bubble speaks near you: the music dips under it while it shows
        ExileMusic.clientDuck("exile_core:say/" + s.speaker(), ExileMusic.VOICE_DB, (int) (life / 50L));
    }

    /** Lays the lines out onto book pages (no line split across pages) and opens them. */
    static void read(Words.Read r) {
        Minecraft mc = Minecraft.getInstance();
        if (r.sheet()) {
            List<Component> lines = new ArrayList<>();
            for (int n = 0; n < r.lines().size(); n++) {
                lines.add(r.plainAt(n) ? r.lines().get(n) : TongueText.written(r.lines().get(n), r.heard()));
            }
            mc.setScreen(new LetterScreen(lines));
            return;
        }
        List<Component> pages = new ArrayList<>();
        MutableComponent page = null;
        int used = 0;
        for (int n = 0; n < r.lines().size(); n++) {
            Component line = r.plainAt(n) ? r.lines().get(n) : TongueText.written(r.lines().get(n), r.heard());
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

    /**
     * A dusk panel with a gilt hairline, and the words over it. The words stand a little nearer the eye than the panel:
     * a font's own background is drawn in front of its glyphs, and a polygon offset alone can't bring them back through
     * it within about four blocks, which left dark ink under the paper there.
     */
    static void bubble(Matrix4f m, MultiBufferSource buffers, Font font, List<FormattedCharSequence> rows, float fade) {
        float half = rows.stream().mapToInt(font::width).max().orElse(0) / 2f + PAD;
        float words = -rows.size() * ROW, top = words - PAD, bottom = PAD - 1;
        int line = DuskArt.argb(Dusk.LINE, (int) (fade * 255));
        VertexConsumer panel = buffers.getBuffer(RenderType.textBackground());
        quad(panel, m, -half, top, half, bottom, DuskArt.argb(Dusk.PANEL, (int) (fade * PANEL_ALPHA)));
        quad(panel, m, -half, top - 1, half, top, line);
        quad(panel, m, -half, bottom, half, bottom + 1, line);
        quad(panel, m, -half - 1, top, -half, bottom, line);
        quad(panel, m, half, top, half + 1, bottom, line);
        Matrix4f near = new Matrix4f(m).translate(0, 0, WORDS_NEARER);
        int ink = DuskArt.argb(Dusk.TEXT, Math.max(8, (int) (fade * 255)));
        for (int i = 0; i < rows.size(); i++) {
            FormattedCharSequence row = rows.get(i);
            font.drawInBatch(row, -font.width(row) / 2f, words + i * ROW, ink, false, near, buffers,
                    Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        }
    }

    private static void quad(VertexConsumer out, Matrix4f m, float x0, float y0, float x1, float y1, int argb) {
        out.addVertex(m, x0, y0, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x0, y1, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x1, y1, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x1, y0, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }
}
