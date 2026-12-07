package com.cybersicilian.exile_core.hints.client;

import com.cybersicilian.exile.rules.hints.Hint;
import com.cybersicilian.exile_core.cue.client.TellRenderer;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.hints.HintTip;
import com.cybersicilian.exile_core.process.Process;
import com.cybersicilian.exile_core.process.client.Processes;
import com.cybersicilian.exile_core.scene.client.Cinematics;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * The cards a diegetic process is taught on (Ian, 2026-12-02: "show in game tooltips for the first time the player
 * encounters them", "I'd like them to appear in space", "visible to everyone"). A card is a dusk tooltip standing in
 * the world: over the block it tells of, over a creature's head, or, for your own lesson with no thing of its own,
 * standing where it first appears, a little right of the crosshair (others see that one over your head). Every card
 * stays put in the world (Ian, 2026-12-04: "Tooltips aren't remaining anchored in space"); your own is stood before
 * you again only once you have walked off without it. It turns to face you and keeps one size on screen however far
 * it is, like a tooltip. It counts its reading time only while it is in view and no screen is open, then fades; the
 * Ledger's Diary keeps the line, and its foot names the How-to key that stands it again ({@link HowToKey}). One card
 * per thing at a time; the next waits.
 */
public final class HintCards {
    static final int WRAP = 150, PAD = 5, ROW = 10, TITLE_GAP = 4, FOOT_GAP = 3, KEY_PAD = 2;
    static final long FADE_MS = 300, GIVE_UP_MS = 120_000;
    /** Seen when the thing is within this angle of the view's centre and this many blocks. */
    static final double IN_VIEW_COS = Math.cos(Math.toRadians(38)), IN_VIEW_FAR = 20;
    /** Pixels-to-blocks per block of distance, so a row stays about the same height on screen at any range. */
    static final float SCALE_PER_BLOCK = 0.0024f;
    /** Your own lesson first stands this far before your eyes and this far to the right, in blocks. */
    static final double FLOAT_AHEAD = 2.2, FLOAT_RIGHT = 0.85, FLOAT_DOWN = 0.15;
    /** Walked this far from your own unread lesson, out of sight, and it stands before you again. */
    static final double LEFT_BEHIND = 6;

    /** One card: its words laid out, how long it wants to be read, and how long it has been. */
    static final class Card {
        final HintTip.Anchor at;
        final String text;
        final FormattedCharSequence title;
        List<FormattedCharSequence> rows;
        /** The foot: the How-to key, and what it does; null when the key is unbound. */
        final FormattedCharSequence key, again;
        int width;
        /** The process the card teaches, if it is one; and the step lit on its strip, 0 for none yet. */
        final Process process;
        int lit;
        final long readMs, born;
        long shownMs, doneAt = -1;
        Vec3 pos;
        /** Your own lesson, stood in the world where it first appeared. */
        boolean stood;

        Card(HintTip tip, Font font, long now) {
            at = tip.where().at();
            text = tip.text();
            Component name = tip.where().title();
            title = name.getString().isBlank() ? null : name.getVisualOrderText();
            Component line = Component.translatable(tip.text());
            ClientLevel level = Minecraft.getInstance().level;
            Optional<Process> process = Processes.forCard(tip.text(),
                    at.kind() == HintTip.Kind.BLOCK && level != null ? level.getBlockState(at.pos()) : null);
            this.process = process.orElse(null);
            rows = process.map(p -> stepped(font, p, 0)).orElseGet(() -> font.split(line, WRAP));
            boolean bound = !HowToKey.KEY.isUnbound();
            key = bound ? HowToKey.KEY.getTranslatedKeyMessage().getVisualOrderText() : null;
            again = bound ? Component.translatable(HowToKey.canWatch(this.process)   // hold H plays its scene (#2544)
                    ? "hint.exile_core.card.again_watch" : "hint.exile_core.card.again").getVisualOrderText() : null;
            width = measure(font);
            readMs = Hint.readingMillis(Hint.words(process.map(HintCards::allWords).orElse(line.getString())));
            born = now;
        }

        int measure(Font font) {
            int widest = Math.max(title == null ? 0 : font.width(title), rows.stream().mapToInt(font::width).max().orElse(0));
            return key == null ? widest : Math.max(widest, footWidth(font));
        }

        /**
         * The step strip (docs/diegetic-tells.md, layer 3): a card by a block lights the step that block says is next
         * (TellRenderer.step, mapped by the registry's {@code "lit"}). The lit step holds until the block tells another,
         * so glancing off the block never flips the card back to the full list.
         */
        void relight(Font font) {
            if (process == null || at.kind() != HintTip.Kind.BLOCK) return;
            String told = TellRenderer.step(at.pos());
            int n = told == null ? lit : process.litStep(told);
            if (n == lit) return;
            lit = n;
            rows = stepped(font, process, n);
            width = measure(font);
        }

        /**
         * A process's card (docs/processes.md): its goal, then its steps numbered, so a player halfway through can see
         * what comes next. The prose card it replaces stays in the Diary. With a step lit, the steps fold to a strip of
         * their numbers, done ones dim and the current one gold, and only that step is in words.
         */
        static List<FormattedCharSequence> stepped(Font font, Process p, int lit) {
            List<FormattedCharSequence> out = new ArrayList<>(font.split(p.goal().copy().withStyle(ChatFormatting.ITALIC), WRAP));
            if (lit > 0) {
                out.add(strip(p.steps(), lit));
                List<FormattedCharSequence> lines = font.split(p.step(lit), WRAP - font.width("   "));
                FormattedCharSequence indent = Component.literal("   ").getVisualOrderText();
                for (int i = 0; i < lines.size(); i++) {
                    FormattedCharSequence lead = i == 0 ? Component.literal(lit + ". ").withStyle(ChatFormatting.GOLD).getVisualOrderText() : indent;
                    out.add(FormattedCharSequence.composite(lead, lines.get(i)));
                }
                return out;
            }
            FormattedCharSequence indent = Component.literal("   ").getVisualOrderText();
            for (int n = 1; n <= p.steps(); n++) {
                List<FormattedCharSequence> lines = font.split(p.step(n), WRAP - font.width("   "));
                for (int i = 0; i < lines.size(); i++) {
                    FormattedCharSequence lead = i == 0 ? Component.literal(n + ". ").withStyle(ChatFormatting.GOLD).getVisualOrderText() : indent;
                    out.add(FormattedCharSequence.composite(lead, lines.get(i)));
                }
            }
            return out;
        }

        /** The strip: each step's number, done ones dim, the current one gold and underlined, the rest plain. */
        static FormattedCharSequence strip(int steps, int lit) {
            net.minecraft.network.chat.MutableComponent row = Component.empty();
            for (int n = 1; n <= steps; n++) {
                if (n > 1) row.append(Component.literal(" \u00b7 ").withStyle(ChatFormatting.DARK_GRAY));
                Component num = Component.literal(String.valueOf(n));
                row.append(num.copy().withStyle(n < lit ? new ChatFormatting[] {ChatFormatting.DARK_GRAY}
                        : n == lit ? new ChatFormatting[] {ChatFormatting.GOLD, ChatFormatting.UNDERLINE} : new ChatFormatting[] {ChatFormatting.GRAY}));
            }
            return row.getVisualOrderText();
        }

        int footWidth(Font font) { return font.width(key) + KEY_PAD * 2 + 4 + font.width(again); }

        int height() { return rows.size() * ROW + (title == null ? 0 : ROW + TITLE_GAP) + (key == null ? 0 : ROW + FOOT_GAP); }

        float alpha(long now) {
            float in = Mth.clamp(shownMs / (float) FADE_MS, 0f, 1f);
            return doneAt < 0 ? in : in * Mth.clamp(1f - (now - doneAt) / (float) FADE_MS, 0f, 1f);
        }
    }

    /** The cards per thing, the first showing and the rest waiting their turn. */
    static final Map<HintTip.Anchor, Deque<Card>> CARDS = new LinkedHashMap<>();
    private static ClientLevel lastLevel;
    private static long lastFrame;

    private HintCards() {}

    public static void init() {
        ExileHints.onTip = HintCards::arrive;
        NeoForge.EVENT_BUS.addListener(HintCards::render);
    }

    /** Everything a process's card says, to time its reading. */
    private static String allWords(Process p) {
        StringBuilder b = new StringBuilder(p.goal().getString());
        for (int n = 1; n <= p.steps(); n++) b.append(' ').append(p.step(n).getString());
        return b.toString();
    }

    /** The process of the newest card still standing, for hold H (#2631); null when no process card stands. */
    @javax.annotation.Nullable
    static Process standing() {
        Process newest = null;
        for (Deque<Card> queue : CARDS.values()) {
            Card c = queue.peekFirst();
            if (c != null && c.process != null && c.doneAt < 0) newest = c.process;
        }
        return newest;
    }

    static void arrive(HintTip tip) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Deque<Card> queue = CARDS.computeIfAbsent(tip.where().at().thing(), k -> new ArrayDeque<>());
        // called back (H) while it still stands or waits there: it stays one card
        for (Card c : queue) if (c.text.equals(tip.text()) && c.doneAt < 0) return;
        queue.add(new Card(tip, mc.font, System.currentTimeMillis()));
    }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis(), dt = Mth.clamp(now - lastFrame, 0, 250);
        lastFrame = now;
        if (mc.level != lastLevel || mc.player == null) {
            CARDS.clear();
            lastLevel = mc.level;
        }
        if (CARDS.isEmpty() || mc.player == null || mc.options.hideGui || Cinematics.guiHidden()) return;
        Camera cam = e.getCamera();
        Vec3 eye = cam.getPosition(), look = new Vec3(cam.getLookVector());
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        List<Card> draw = new ArrayList<>();
        for (Iterator<Deque<Card>> it = CARDS.values().iterator(); it.hasNext(); ) {
            Deque<Card> queue = it.next();
            Card c = queue.peekFirst();
            if (c == null || now - c.born > GIVE_UP_MS || (c.doneAt >= 0 && now - c.doneAt > FADE_MS)) {
                queue.pollFirst();
                if (queue.isEmpty()) it.remove();
                continue;
            }
            place(c, mc, pt);
            c.relight(mc.font);
            Vec3 to = c.pos.subtract(eye);
            boolean seen = to.length() <= IN_VIEW_FAR && to.normalize().dot(look) >= IN_VIEW_COS;
            // your own lesson, walked away from unread: it stands before you again next frame
            if (!seen && c.stood && c.doneAt < 0 && to.length() > LEFT_BEHIND) c.stood = false;
            if (!seen && c.doneAt < 0) continue;
            if (mc.screen == null && c.doneAt < 0) {
                c.shownMs += dt;
                if (c.shownMs >= c.readMs) c.doneAt = now;
            }
            draw.add(c);
        }
        if (draw.isEmpty()) return;
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Card c : draw) {
            float s = Mth.clamp((float) c.pos.distanceTo(eye) * SCALE_PER_BLOCK, 0.004f, 0.06f);
            boolean centred = c.at.kind() == HintTip.Kind.ENTITY && c.at.entity() == mc.player.getId();
            pose.pushPose();
            pose.translate(c.pos.x - eye.x, c.pos.y - eye.y, c.pos.z - eye.z);
            pose.mulPose(cam.rotation());
            pose.scale(s, -s, s);
            card(pose.last().pose(), buffers, mc.font, c, centred ? -c.height() / 2f : -c.height(), c.alpha(now));
            pose.popPose();
        }
    }

    /**
     * Puts the card where its thing is now. Your own lesson, in first person, is stood once before your eyes and a
     * little right, and stays there in the world: it no longer follows your view.
     */
    private static void place(Card c, Minecraft mc, float pt) {
        switch (c.at.kind()) {
            case BLOCK -> c.pos = Vec3.atBottomCenterOf(c.at.pos()).add(0, 1.25, 0);
            case ENTITY -> {
                if (c.stood) return;
                Entity who = mc.level.getEntity(c.at.entity());
                if (who == mc.player && mc.options.getCameraType().isFirstPerson()) {
                    c.pos = beforeEyes(mc, pt);
                    c.stood = true;
                } else if (who != null && !who.isRemoved()) {
                    c.pos = who.getPosition(pt).add(0, who.getBbHeight() + (who.isCustomNameVisible() ? 0.9 : 0.6), 0);
                } else if (c.pos == null) {
                    c.pos = Vec3.atBottomCenterOf(c.at.pos()).add(0, 2.2, 0);
                }
            }
            case FREE -> {
                if (c.pos == null) c.pos = beforeEyes(mc, pt);
            }
        }
    }

    /** A little before your eyes, right of the crosshair and below it. */
    private static Vec3 beforeEyes(Minecraft mc, float pt) {
        Vec3 view = mc.player.getViewVector(pt), right = view.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-4 ? Vec3.ZERO : right.normalize();
        return mc.player.getEyePosition(pt).add(view.scale(FLOAT_AHEAD)).add(right.scale(FLOAT_RIGHT)).add(0, -FLOAT_DOWN, 0);
    }

    /**
     * A tooltip card in the world: the dusk ground, a gilt frame with a diamond at each corner, the thing's name over a
     * rule and the line under it, and at its foot the How-to key in a key cap with "again" beside it. Drawn through
     * walls, the ground first and the words on it after.
     */
    static void card(Matrix4f m, MultiBufferSource.BufferSource buffers, Font font, Card c, float top, float fade) {
        float half = c.width / 2f + PAD, y0 = top - PAD, y1 = top + c.height() + PAD - 2, left = -c.width / 2f;
        float foot = top + c.height() - ROW;
        int ground = DuskArt.argb(Dusk.PANEL, (int) (fade * 0xF0)), gilt = DuskArt.argb(Dusk.GILT, (int) (fade * 255));
        VertexConsumer back = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        quad(back, m, -half, y0, half, y1, ground);
        quad(back, m, -half, y0, half, y0 + 1, gilt);
        quad(back, m, -half, y1 - 1, half, y1, gilt);
        quad(back, m, -half, y0, -half + 1, y1, gilt);
        quad(back, m, half - 1, y0, half, y1, gilt);
        for (float cx : new float[]{-half, half}) for (float cy : new float[]{y0, y1}) quad(back, m, cx - 1.5f, cy - 1.5f, cx + 1.5f, cy + 1.5f, gilt);
        float y = top;
        if (c.title != null) quad(back, m, -half + PAD, y + ROW + TITLE_GAP / 2f - 1, half - PAD, y + ROW + TITLE_GAP / 2f, DuskArt.argb(Dusk.LINE, (int) (fade * 255)));
        float capRight = c.key == null ? left : left + font.width(c.key) + KEY_PAD * 2;
        if (c.key != null) {
            quad(back, m, left, foot - 2, capRight, foot + 9, DuskArt.argb(Dusk.GILT_DIM, (int) (fade * 255)));
            quad(back, m, left + 1, foot - 1, capRight - 1, foot + 8, DuskArt.argb(Dusk.SLOT, (int) (fade * 255)));
        }
        buffers.endBatch(RenderType.textBackgroundSeeThrough());
        int alpha = Math.max(8, (int) (fade * 255));
        if (c.title != null) {
            text(font, buffers, m, c.title, -font.width(c.title) / 2f, y, DuskArt.argb(Dusk.HEADING, alpha));
            y += ROW + TITLE_GAP;
        }
        for (FormattedCharSequence row : c.rows) {
            text(font, buffers, m, row, left, y, DuskArt.argb(Dusk.TEXT, alpha));
            y += ROW;
        }
        if (c.key != null) {
            text(font, buffers, m, c.key, left + KEY_PAD, foot, DuskArt.argb(Dusk.HEADING, alpha));
            text(font, buffers, m, c.again, capRight + 4, foot, DuskArt.argb(Dusk.MUTED, alpha));
        }
        buffers.endBatch();
    }

    private static void text(Font font, MultiBufferSource buffers, Matrix4f m, FormattedCharSequence row, float x, float y, int argb) {
        font.drawInBatch(row, x, y, argb, false, m, buffers, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
    }

    private static void quad(VertexConsumer out, Matrix4f m, float x0, float y0, float x1, float y1, int argb) {
        out.addVertex(m, x0, y0, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x0, y1, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x1, y1, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x1, y0, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }
}
