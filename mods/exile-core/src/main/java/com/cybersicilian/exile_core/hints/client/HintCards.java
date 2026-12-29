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
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.glfw.GLFW;

/**
 * The cards a diegetic process is taught on (Ian, 2026-12-02: "show in game tooltips for the first time the player
 * encounters them", "I'd like them to appear in space", "visible to everyone"). A card is a dusk tooltip standing in
 * the world: over the block it tells of, over a creature's head, or, for your own lesson with no thing of its own,
 * standing where it first appears, a little right of the crosshair (others see that one over your head). Every card
 * stays put in the world (Ian, 2026-12-04: "Tooltips aren't remaining anchored in space"); your own is stood before
 * you again only once you have walked off without it. It turns to face you and keeps one size on screen however far
 * it is, like a tooltip. It counts its reading time only while it is in view and no screen is open, then fades; the
 * Ledger's Diary keeps the line, and the card nearest the crosshair shows the How-to key to close it ({@link HowToKey}). One card
 * per thing at a time; the next waits.
 */
public final class HintCards {
    static final int WRAP = 150, PAD = 5, ROW = 10, TITLE_GAP = 4, FOOT_GAP = 3, KEY_PAD = 2;
    /** The picture strip: each step's icon in a slot this wide, the strip's row this much taller than a text row. */
    static final int STRIP_ICON = 12, STRIP_STEP = 15, STRIP_EXTRA = 5;
    /** A step's icon in place of its number, at the head of its first line. */
    static final int LEAD_ICON = 9;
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
        final CardHit hit = new CardHit();
        final HintTip.Anchor at;
        final String text;
        final FormattedCharSequence title;
        List<FormattedCharSequence> rows;
        /** The foot: the How-to key, and what it does; null when the key is unbound. */
        final FormattedCharSequence key, close;
        int width;
        /** The process the card teaches, if it is one; and the step lit on its strip, 0 for none yet. */
        final Process process;
        int lit;
        /** Each step's icon, from step 1 (EMPTY where a step has none); empty for a process without icons. */
        final List<ItemStack> icons;
        /** Row index to the step whose icon leads that row; the row the picture strip stands in, -1 for none. */
        Map<Integer, Integer> rowStep = Map.of();
        int stripAt = -1;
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
            icons = this.process == null ? List.of() : stepIcons(this.process);
            if (this.process != null) lay(stepped(font, this.process, 0, icons));
            else rows = font.split(line, WRAP);
            boolean bound = !HowToKey.KEY.isUnbound();
            key = bound ? HowToKey.KEY.getTranslatedKeyMessage().getVisualOrderText() : null;
            close = bound ? Component.translatable(HowToKey.canWatch(this.process)   // hold H plays its scene (#2544)
                    ? "hint.exile_core.card.close_watch" : "hint.exile_core.card.close").getVisualOrderText() : null;
            width = measure(font);
            readMs = Hint.readingMillis(Hint.words(process.map(HintCards::allWords).orElse(line.getString())));
            born = now;
        }

        void lay(Layout l) {
            rows = l.rows();
            rowStep = l.rowStep();
            stripAt = l.stripAt();
        }

        int measure(Font font) {
            int widest = Math.max(title == null ? 0 : font.width(title), rows.stream().mapToInt(font::width).max().orElse(0));
            if (stripAt >= 0) widest = Math.max(widest, process.steps() * STRIP_STEP);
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
            lay(stepped(font, process, n, icons));
            width = measure(font);
        }

        /**
         * A process's card (docs/process-registry.md): its goal, then its steps, so a player halfway through can see what
         * comes next. Each step is led by its icon where the registry gives one (icons before words), else by its
         * number. With a step lit, the steps fold to a strip, done ones dim and the current one framed in gilt, and only
         * that step is in words: a strip of the steps' icons when every step has one, else of their numbers.
         */
        static Layout stepped(Font font, Process p, int lit, List<ItemStack> icons) {
            List<FormattedCharSequence> out = new ArrayList<>(font.split(p.goal().copy().withStyle(ChatFormatting.ITALIC), WRAP));
            Map<Integer, Integer> rowStep = new java.util.HashMap<>();
            int stripAt = -1;
            if (lit > 0) {
                boolean pictured = icons.size() >= p.steps() && icons.stream().limit(p.steps()).noneMatch(ItemStack::isEmpty);
                if (pictured) stripAt = out.size();
                out.add(pictured ? FormattedCharSequence.EMPTY : strip(p.steps(), lit));
                step(font, p, lit, icons, out, rowStep);
                return new Layout(out, rowStep, stripAt);
            }
            for (int n = 1; n <= p.steps(); n++) step(font, p, n, icons, out, rowStep);
            return new Layout(out, rowStep, stripAt);
        }

        /** Step {@code n}'s lines, led by its icon (the row noted in {@code rowStep}) or its gold number. */
        private static void step(Font font, Process p, int n, List<ItemStack> icons, List<FormattedCharSequence> out,
                                 Map<Integer, Integer> rowStep) {
            FormattedCharSequence indent = Component.literal("   ").getVisualOrderText();
            boolean pictured = n <= icons.size() && !icons.get(n - 1).isEmpty();
            List<FormattedCharSequence> lines = font.split(p.step(n), WRAP - font.width("   "));
            for (int i = 0; i < lines.size(); i++) {
                FormattedCharSequence lead = i > 0 || pictured ? indent
                        : Component.literal(n + ". ").withStyle(ChatFormatting.GOLD).getVisualOrderText();
                if (i == 0 && pictured) rowStep.put(out.size(), n);
                out.add(FormattedCharSequence.composite(lead, lines.get(i)));
            }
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

        int footWidth(Font font) { return font.width(key) + KEY_PAD * 2 + 4 + font.width(close); }

        int height() {
            return rows.size() * ROW + (stripAt >= 0 ? STRIP_EXTRA : 0) + (title == null ? 0 : ROW + TITLE_GAP)
                    + (key == null ? 0 : ROW + FOOT_GAP);
        }

        float alpha(long now) {
            float in = Mth.clamp(shownMs / (float) FADE_MS, 0f, 1f);
            return doneAt < 0 ? in : in * Mth.clamp(1f - (now - doneAt) / (float) FADE_MS, 0f, 1f);
        }
    }

    /** A card's rows, the row each step icon leads, and the row its picture strip stands in (-1 for none). */
    record Layout(List<FormattedCharSequence> rows, Map<Integer, Integer> rowStep, int stripAt) {}

    /** A process's step icons, from step 1, EMPTY where a step names none or names nothing loaded. */
    static List<ItemStack> stepIcons(Process p) {
        if (p.icons().isEmpty()) return List.of();
        List<ItemStack> out = new ArrayList<>();
        for (int n = 1; n <= p.steps(); n++) {
            String id = p.icon(n);
            out.add(id.isEmpty() ? ItemStack.EMPTY : Processes.icon(id).orElse(ItemStack.EMPTY));
        }
        return out;
    }

    /** The cards per thing, the first showing and the rest waiting their turn. */
    static final Map<HintTip.Anchor, Deque<Card>> CARDS = new LinkedHashMap<>();
    private static final Deque<Card> drawn = new ArrayDeque<>();
    private static ClientLevel lastLevel;
    @javax.annotation.Nullable private static Card focused;
    private static long lastFrame;

    private HintCards() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            syncLevel(null);
            lastFrame = 0;
        });
        ExileHints.onTip = HintCards::arrive;
        NeoForge.EVENT_BUS.addListener(HintCards::render);
        // Cancel before vanilla can turn the press into an attack, including a held mining action.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (InputEvent.MouseButton.Pre e) -> {
            if (e.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT || e.getAction() != GLFW.GLFW_PRESS) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.mouseHandler.isMouseGrabbed() && click(mc, 0, 0)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, (ScreenEvent.MouseButtonPressed.Pre e) -> {
            if (e.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT || !(e.getScreen() instanceof ChatScreen chat)) return;
            if (click(Minecraft.getInstance(), (float) (2 * e.getMouseX() / chat.width - 1),
                    (float) (1 - 2 * e.getMouseY() / chat.height))) e.setCanceled(true);
        });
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

    /** A tip can arrive before the first render of a new level. Retire only the previous level's cards. */
    private static void syncLevel(ClientLevel level) {
        if (lastLevel == level) return;
        focused = null;
        drawn.clear();
        CARDS.clear();
        lastLevel = level;
    }

    @javax.annotation.Nullable
    static Card focused() { return focused; }

    private static boolean click(Minecraft mc, float x, float y) {
        if (drawn.isEmpty() || mc.level != lastLevel || mc.player == null || mc.getOverlay() != null
                || mc.options.hideGui || Cinematics.guiHidden()) return false;
        // A later card covers earlier cards, including their close buttons.
        for (var it = drawn.descendingIterator(); it.hasNext(); ) {
            Card card = it.next();
            switch (card.hit.at(x, y)) {
                case OUTSIDE -> { }
                case BODY -> { return false; }
                case CLOSE -> {
                    dismiss(card);
                    return true;
                }
            }
        }
        return false;
    }

    /** Close only the selected card. A queued successor gets its own turn. */
    static void dismiss(Card card) {
        HintTip.Anchor anchor = card.at.thing();
        Deque<Card> queue = CARDS.get(anchor);
        if (queue == null || queue.peekFirst() != card) return;
        queue.removeFirst();
        drawn.remove(card);
        if (queue.isEmpty()) CARDS.remove(anchor);
        if (focused == card) focused = null;
    }

    /** Distance to the projected card centre in screen-height units. Offscreen cards must not steal recall. */
    static float distanceSquared(Vector4f clip, float halfWidth, float halfHeight, float aspect) {
        if (clip.w <= 0 || Math.abs(clip.x) > clip.w + halfWidth || Math.abs(clip.y) > clip.w + halfHeight)
            return Float.POSITIVE_INFINITY;
        float x = clip.x * aspect / clip.w, y = clip.y / clip.w;
        return x * x + y * y;
    }

    static void arrive(HintTip tip) {
        Minecraft mc = Minecraft.getInstance();
        syncLevel(mc.level);
        if (mc.level == null) return;
        Deque<Card> queue = CARDS.computeIfAbsent(tip.where().at().thing(), k -> new ArrayDeque<>());
        // called back (H) while it still stands or waits there: it stays one card
        for (Card c : queue) if (c.text.equals(tip.text()) && c.doneAt < 0) return;
        Card card = new Card(tip, mc.font, System.currentTimeMillis());
        // two cards that teach one process show the same steps: one is enough
        if (card.process != null) for (Card c : queue) if (c.process == card.process && c.doneAt < 0) return;
        queue.add(card);
    }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis(), dt = Mth.clamp(now - lastFrame, 0, 250);
        lastFrame = now;
        drawn.clear();
        focused = null;
        syncLevel(mc.level);
        if (CARDS.isEmpty() || mc.level == null || mc.player == null || mc.options.hideGui || Cinematics.guiHidden()) return;
        Camera cam = e.getCamera();
        Vec3 eye = cam.getPosition(), look = new Vec3(cam.getLookVector());
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float closest = Float.POSITIVE_INFINITY;
        Matrix4f projection = e.getProjectionMatrix();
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
            // A block card rises from its anchor. A personal card is centred on it.
            float s = scale(to.length());
            Vector4f centre = new Vector4f((float) to.x, (float) to.y, (float) to.z, 1).mul(e.getModelViewMatrix());
            if (!centred(c, mc)) centre.y += s * c.height() / 2f;
            float distance = distanceSquared(centre.mul(projection), (c.width / 2f + PAD) * s * projection.m00(),
                    (c.height() / 2f + PAD) * s * projection.m11(), projection.m11() / projection.m00());
            if (distance < closest) {
                closest = distance;
                focused = c;
            }
            if (c.alpha(now) > 0) drawn.addLast(c);
        }
        if (drawn.isEmpty()) return;
        boolean chat = mc.screen instanceof ChatScreen;
        boolean pointing = chat || (mc.screen == null && mc.mouseHandler.isMouseGrabbed());
        float x = chat ? (float) (2 * mc.mouseHandler.xpos() / mc.getWindow().getScreenWidth() - 1) : 0;
        float y = chat ? (float) (1 - 2 * mc.mouseHandler.ypos() / mc.getWindow().getScreenHeight()) : 0;
        Matrix4f view = new Matrix4f(projection).mul(e.getModelViewMatrix());
        Matrix4f clip = new Matrix4f();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Card c : drawn) {
            float s = scale(c.pos.distanceTo(eye));
            pose.pushPose();
            pose.translate(c.pos.x - eye.x, c.pos.y - eye.y, c.pos.z - eye.z);
            pose.mulPose(cam.rotation());
            pose.scale(s, -s, s);
            Matrix4f m = pose.last().pose();
            float top = centred(c, mc) ? -c.height() / 2f : -c.height();
            c.hit.project(view.mul(m, clip), c.width / 2f + PAD, top - PAD, top + c.height() + PAD - 2);
            card(m, buffers, mc.font, c, top, c.alpha(now), pointing && c.hit.at(x, y) == CardHit.Part.CLOSE);
            pose.popPose();
        }
    }

    private static float scale(double distance) {
        return Mth.clamp((float) distance * SCALE_PER_BLOCK, 0.004f, 0.06f);
    }

    private static boolean centred(Card c, Minecraft mc) {
        return c.at.kind() == HintTip.Kind.ENTITY && c.at.entity() == mc.player.getId();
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
     * rule and the line under it, and at its foot the focused card’s close prompt. Drawn through
     * walls, the ground first and the words on it after.
     */
    static void card(Matrix4f m, MultiBufferSource.BufferSource buffers, Font font, Card c, float top, float fade, boolean hover) {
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
        closeButton(back, m, half, y0, fade, hover);
        float y = top;
        if (c.title != null) quad(back, m, -half + PAD, y + ROW + TITLE_GAP / 2f - 1, half - PAD, y + ROW + TITLE_GAP / 2f, DuskArt.argb(Dusk.LINE, (int) (fade * 255)));
        boolean prompt = c == focused && c.key != null;
        float capRight = c.key == null ? left : left + font.width(c.key) + KEY_PAD * 2;
        if (prompt) {
            quad(back, m, left, foot - 2, capRight, foot + 9, DuskArt.argb(Dusk.GILT_DIM, (int) (fade * 255)));
            quad(back, m, left + 1, foot - 1, capRight - 1, foot + 8, DuskArt.argb(Dusk.SLOT, (int) (fade * 255)));
        }
        float rowsTop = top + (c.title == null ? 0 : ROW + TITLE_GAP), stripY = rowsTop + c.stripAt * ROW;
        if (c.stripAt >= 0) {
            // a slot per step; the current one framed in gilt
            for (int n = 1; n <= c.process.steps(); n++) {
                float x = left + (n - 1) * STRIP_STEP;
                if (n == c.lit) quad(back, m, x - 1, stripY - 1, x + STRIP_ICON + 3, stripY + STRIP_ICON + 3, gilt);
                quad(back, m, x, stripY, x + STRIP_ICON + 2, stripY + STRIP_ICON + 2, DuskArt.argb(Dusk.SLOT, (int) (fade * 255)));
            }
        }
        buffers.endBatch(RenderType.textBackgroundSeeThrough());
        int alpha = Math.max(8, (int) (fade * 255));
        if (c.title != null) {
            text(font, buffers, m, c.title, -font.width(c.title) / 2f, y, DuskArt.argb(Dusk.HEADING, alpha));
            y += ROW + TITLE_GAP;
        }
        for (int i = 0; i < c.rows.size(); i++) {
            text(font, buffers, m, c.rows.get(i), left, y, DuskArt.argb(Dusk.TEXT, alpha));
            Integer lead = c.rowStep.get(i);
            if (lead != null) icon(m, buffers, c.icons.get(lead - 1), left, y - 1, LEAD_ICON);
            y += ROW + (i == c.stripAt ? STRIP_EXTRA : 0);
        }
        if (c.stripAt >= 0) {
            for (int n = 1; n <= c.process.steps(); n++) icon(m, buffers, c.icons.get(n - 1), left + (n - 1) * STRIP_STEP + 1, stripY + 1, STRIP_ICON);
        }
        if (prompt) {
            text(font, buffers, m, c.key, left + KEY_PAD, foot, DuskArt.argb(Dusk.HEADING, alpha));
            text(font, buffers, m, c.close, capRight + 4, foot, DuskArt.argb(Dusk.MUTED, alpha));
        }
        buffers.endBatch();
        if (c.stripAt >= 0 && c.lit > 1) {
            // the steps already done, dimmed under a veil of the card's ground
            VertexConsumer veil = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
            for (int n = 1; n < c.lit; n++) {
                float x = left + (n - 1) * STRIP_STEP;
                quad(veil, m, x, stripY, x + STRIP_ICON + 2, stripY + STRIP_ICON + 2, DuskArt.argb(Dusk.PANEL, (int) (fade * 0xA0)));
            }
            buffers.endBatch(RenderType.textBackgroundSeeThrough());
        }
    }

    /** The upper-right frame stud doubles as the close button. Invert and enlarge it when aimed at. */
    private static void closeButton(VertexConsumer back, Matrix4f m, float x, float y, float fade, boolean hover) {
        int alpha = (int) (fade * 255);
        int gold = DuskArt.argb(hover ? Dusk.GILT_HI : Dusk.GILT, alpha);
        int dark = DuskArt.argb(Dusk.SLOT, alpha);
        int r = CardHit.RADIUS + (hover ? 1 : 0);
        quad(back, m, x - r, y - r, x + r, y + r, hover ? dark : gold);
        quad(back, m, x - r + 1, y - r + 1, x + r - 1, y + r - 1, hover ? gold : dark);
        for (int i = -3; i <= 3; i++) {
            quad(back, m, x + i - 0.8f, y + i - 0.8f, x + i + 0.8f, y + i + 0.8f, hover ? dark : gold);
            if (i != 0) quad(back, m, x + i - 0.8f, y - i - 0.8f, x + i + 0.8f, y - i + 0.8f, hover ? dark : gold);
        }
    }

    /** An item drawn flat on the card, {@code size} pixels square, its top-left at (x, y) in the card's pixels. */
    private static void icon(Matrix4f m, MultiBufferSource buffers, ItemStack stack, float x, float y, float size) {
        if (stack.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        PoseStack ps = new PoseStack();
        ps.last().pose().set(m);
        ps.translate(x + size / 2f, y + size / 2f, 0);
        ps.scale(size, -size, size);   // the card's y runs down; an item's model runs up
        mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                ps, buffers, mc.level, 0);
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
