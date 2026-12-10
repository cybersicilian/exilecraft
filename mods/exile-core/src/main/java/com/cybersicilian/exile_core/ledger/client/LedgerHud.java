package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.hud.client.Bezel;
import com.cybersicilian.exile_core.ledger.Ledger;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * The Ledger's part of the HUD plate ({@code hud/client/HudPlate}), with no words or numbers (one-mod rule:
 * feedback is diegetic). The skills you're training ({@link SkillRows}) and the levels you gain ({@link LevelBanner})
 * are the exceptions Ian asked for, fed from here.
 * <ul>
 *   <li><b>A red heart</b> to the crown's diamond while a level-up draft waits, beating for a few seconds when one
 *       becomes free.</li>
 *   <li><b>A quill</b> for a moment when a note is written.</li>
 * </ul>
 */
public final class LedgerHud {
    static final long EARNED_MS = 2000, REMIND_MS = 8000, NOTE_MS = 4000, FADE_MS = 600;
    static final int PAPER = 0xFFEADCB8, INK = 0xFF8C785A;

    static Ledger.Hud hud = Ledger.Hud.EMPTY;
    static long remindUntil, noteUntil, levelledAt;
    /** A note was written and the Diary has not been opened since: the inventory's button shows a pale gem. */
    static boolean notesUnread;

    private LedgerHud() {}

    // ---- State, fed by LedgerClient's packet hooks -------------------------------------------------------------

    static void gain(Ledger.Gain g) {
        SkillRows.gain(g);
        if (!g.leveled()) return;
        levelledAt = System.currentTimeMillis();
        LevelBanner.skill(g.skillOf(), g.level());
    }

    /** Your character's level, 0 until the server has said. */
    public static int characterLevel() { return hud.level(); }

    /** All the server last said for the HUD: the multipliers, the level, the drafts waiting. */
    public static Ledger.Hud state() { return hud; }

    /** How far your character is toward the next level, 0..1 (the crown's level spine). */
    public static float characterProgress() { return hud.progress(); }

    static void hud(Ledger.Hud h) {
        boolean more = h.drafts() > hud.drafts();
        // a higher level right after a skill's is earned; one without is another character's or a login
        if (hud.level() > 0 && h.level() > hud.level() && System.currentTimeMillis() - levelledAt < EARNED_MS) LevelBanner.character(h.level());
        if (more && h.waiting()) remindUntil = System.currentTimeMillis() + REMIND_MS;
        hud = h;
    }

    /** A place was discovered and the Places page has not been opened since. */
    static boolean placesUnread;

    static void noted(Ledger.Noted n) {
        noteUntil = System.currentTimeMillis() + NOTE_MS;
        if (n.place()) placesUnread = true;
        else notesUnread = true;
    }

    /** Called when the Ledger shows its Diary. */
    static void notesRead() { notesUnread = false; }

    /** Called when the Ledger shows its Places page. */
    static void placesRead() { placesUnread = false; }

    // ---- Drawing, called by the plate --------------------------------------------------------------------------

    /** Whether a level-up draft waits: the crown's diamond shows it, beating while it is fresh. */
    public static boolean draftWaiting() { return hud.waiting(); }

    public static boolean draftFresh(long now) { return now < remindUntil; }

    /** The quill for a moment after a note is written, standing on {@code top}. */
    public static void quillAbove(GuiGraphics g, int x, int top, long now) {
        if (now < noteUntil) quill(g, x, top, Math.round(255 * Mth.clamp((noteUntil - now) / (float) FADE_MS, 0f, 1f)));
    }

    /** A skill's icon at {@code size} x {@code size}. */
    public static void skillIcon(GuiGraphics g, Skill skill, int x, int y, int size) {
        g.blitSprite(LedgerScreen.sprite("skill/" + skill.id()), x, y, size, size);
    }

    /** A slip of paper with a quill, standing out of the plate's top edge. */
    static void quill(GuiGraphics g, int x, int top, int alpha) {
        if (alpha <= 8) return;
        int qy = top - 9;
        g.fill(x, qy + 2, x + 8, top + 1, Bezel.fade(PAPER, alpha));
        g.fill(x + 1, qy + 5, x + 7, qy + 6, Bezel.fade(INK, alpha));
        g.fill(x + 1, qy + 7, x + 5, qy + 8, Bezel.fade(INK, alpha));
        for (int i = 0; i < 5; i++) g.fill(x + 6 + i, qy + 4 - i, x + 7 + i, qy + 5 - i, Bezel.fade(0xFFF4E8C8, alpha));
    }
}
