package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.hud.client.Bezel;
import com.cybersicilian.exile_core.ledger.Ledger;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Ledger's part of the HUD plate ({@code hud/client/HudPlate}), with no words or numbers (one-mod rule:
 * feedback is diegetic). Exact XP, levels and multipliers are the Ledger's.
 * <ul>
 *   <li><b>The skill you're training</b>: the last skill that gained XP, read by the plate as its icon and a pointer
 *       riding a scale under the plate's brass rule (brighter, with a hop, on a level-up). It is the plate's smallest
 *       piece on purpose, and it stays, dimmed, once you stop.</li>
 *   <li><b>A red bookmark</b> stands out of the plate's top edge while a level-up draft waits, fluttering for a
 *       few seconds when one becomes free.</li>
 *   <li><b>A quill</b> beside it for a moment when a note is written.</li>
 * </ul>
 */
public final class LedgerHud {
    static final long SHOW_MS = 3500, LEVEL_MS = 6000, REMIND_MS = 8000, NOTE_MS = 4000, FADE_MS = 600;
    static final int IDLE_ALPHA = 140;
    static final int LEVEL = 0xFFFFD27A, RIBBON = 0xFF8A2A22, PAPER = 0xFFEADCB8, INK = 0xFF8C785A;

    /** One skill's recent gains, merged. */
    static final class Line {
        final Skill skill;
        long amount;
        int level;
        float fraction, multiplier;
        boolean leveled;
        long until;

        Line(Skill skill) { this.skill = skill; }
    }

    /** The skill you're training: the last one gained, kept after it goes quiet. Null until the first gain. */
    static Line training;
    static Ledger.Hud hud = Ledger.Hud.EMPTY;
    static long remindUntil, noteUntil;
    /** A note was written and the Notes page has not been opened since: the inventory ribbon shows a quill dot. */
    static boolean notesUnread;

    /** Stand-in icons per skill until the Ledger's skill sprites land (#218): {@code ledger/skill/<id>} wins when present. */
    static final Map<Skill, Item> ICONS = new HashMap<>();

    static {
        ICONS.put(Skill.MINING, Items.IRON_PICKAXE);
        ICONS.put(Skill.LOGGING, Items.IRON_AXE);
        ICONS.put(Skill.FARMING, Items.WHEAT);
        ICONS.put(Skill.HUSBANDRY, Items.LEAD);
        ICONS.put(Skill.FORAGING, Items.SWEET_BERRIES);
        ICONS.put(Skill.HUNTING, Items.LEATHER);
        ICONS.put(Skill.FISHING, Items.FISHING_ROD);
        ICONS.put(Skill.EXPLORATION, Items.COMPASS);
        ICONS.put(Skill.TRADE, Items.GOLD_NUGGET); // a coin, not the emerald: emeralds are a gem, never money
        ICONS.put(Skill.AGILITY, Items.FEATHER);
        ICONS.put(Skill.SMITHING, Items.ANVIL);
        ICONS.put(Skill.GUNSMITHING, Items.TRIPWIRE_HOOK);
        ICONS.put(Skill.ENGINEERING, Items.PISTON);
        ICONS.put(Skill.ARCANA, Items.AMETHYST_SHARD);
        ICONS.put(Skill.ENCHANTING, Items.ENCHANTED_BOOK);
        ICONS.put(Skill.ALCHEMY, Items.GLASS_BOTTLE);
        ICONS.put(Skill.COOKING, Items.BREAD);
        ICONS.put(Skill.CONSTRUCTION, Items.BRICKS);
        ICONS.put(Skill.TAILORING, Items.STRING);
        ICONS.put(Skill.GEMCUTTING, Items.DIAMOND);
        ICONS.put(Skill.WARRIOR, Items.IRON_SWORD);
        ICONS.put(Skill.SENTINEL, Items.SHIELD);
        ICONS.put(Skill.ARCHERY, Items.BOW);
        ICONS.put(Skill.GUNNERY, Items.FIRE_CHARGE);
        ICONS.put(Skill.CHANNELING, Items.BLAZE_ROD);
        ICONS.put(Skill.WARDING, Items.GLISTERING_MELON_SLICE);
        ICONS.put(Skill.SUMMONING, Items.BONE);
        ICONS.put(Skill.PERFORMANCE, Items.GOAT_HORN);
        ICONS.put(Skill.THROWING, Items.TRIDENT);
        ICONS.put(Skill.SIEGECRAFT, Items.TNT);
    }

    private LedgerHud() {}

    // ---- State, fed by LedgerClient's packet hooks -------------------------------------------------------------

    static void gain(Ledger.Gain g) {
        long now = System.currentTimeMillis();
        Line line = training;
        if (line == null || line.skill != g.skillOf() || line.until <= now) line = new Line(g.skillOf());
        line.amount += g.amount();
        line.level = g.level();
        line.fraction = g.fraction();
        line.multiplier = g.multiplier();
        line.leveled |= g.leveled();
        line.until = now + (line.leveled ? LEVEL_MS : SHOW_MS);
        training = line;
    }

    static void hud(Ledger.Hud h) {
        boolean more = h.drafts() > hud.drafts();
        if (more && h.waiting()) remindUntil = System.currentTimeMillis() + REMIND_MS;
        hud = h;
    }

    /** A place was discovered and the Places page has not been opened since. */
    static boolean placesUnread;

    static void noted(Ledger.Noted n) {
        noteUntil = System.currentTimeMillis() + NOTE_MS;
        sealed = false;
        if (n.place()) placesUnread = true;
        else notesUnread = true;
    }

    /** Called when the Ledger shows its Notes page. */
    static void notesRead() { notesUnread = false; }

    /** Called when the Ledger shows its Places page. */
    static void placesRead() { placesUnread = false; }

    /** The Leads changed and the Leads page has not been opened since. */
    static boolean leadsUnread;
    /** The last change closed a lead: the quill's slip carries a red seal. */
    static boolean sealed;

    static void led(Ledger.Led l) {
        noteUntil = System.currentTimeMillis() + NOTE_MS;
        leadsUnread = true;
        sealed = !l.small();
    }

    /** Called when the Ledger shows its Leads page. */
    static void leadsRead() { leadsUnread = false; }

    // ---- Drawing, called by the plate --------------------------------------------------------------------------

    /** What the plate shows for the skill you're training: {@code alpha} is full while it's gaining, dimmed after. */
    public record Training(Skill skill, float fraction, boolean levelled, int alpha) {}

    /** The skill you're training now, or null before the first gain. */
    public static Training training(long now) {
        Line l = training;
        if (l == null) return null;
        boolean live = l.until > now;
        int alpha = Math.max(IDLE_ALPHA, Math.round(255 * Mth.clamp((l.until - now) / (float) FADE_MS, 0f, 1f)));
        return new Training(l.skill, l.fraction, live && l.leveled, alpha);
    }

    /** A hop for a fresh level-up, 0..2 pixels. */
    public static int hop(Training t, long now) {
        return t.levelled() ? Math.round(Math.abs(Mth.sin((now % 700) / 700f * Mth.PI)) * 2) : 0;
    }

    /** What stands above the plate whose top left is x, top and which is {@code w} wide. */
    public static void renderAbove(GuiGraphics g, int x, int top, int w, long now) {
        if (hud.waiting()) bookmark(g, x + w - 12, top, now < remindUntil ? now : -1);
        if (now < noteUntil) quill(g, x + w - 27, top, Math.round(255 * Mth.clamp((noteUntil - now) / (float) FADE_MS, 0f, 1f)));
    }

    /** A skill's {@code size} x {@code size} icon: its Ledger sprite when the resource pack has one, else a stand-in item. */
    public static void skillIcon(GuiGraphics g, Skill skill, int x, int y, int size) {
        ResourceLocation sprite = LedgerScreen.sprite("skill/" + skill.id());
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16f, size / 16f, 1f);
        if (Bezel.hasSprite(sprite)) g.blitSprite(sprite, 0, 0, 16, 16);
        else g.renderItem(new ItemStack(ICONS.getOrDefault(skill, Items.BOOK)), 0, 0);
        g.pose().popPose();
    }

    /** The Ledger's red bookmark standing out of the plate's top edge; it sways while {@code flutterAt} >= 0. */
    static void bookmark(GuiGraphics g, int x, int top, long flutterAt) {
        int bx = x + (flutterAt >= 0 ? Math.round(Mth.sin((flutterAt % 1600) / 1600f * Mth.TWO_PI)) : 0);
        g.fill(bx, top - 7, bx + 6, top + 2, RIBBON);
        g.fill(bx, top - 9, bx + 2, top - 7, RIBBON);       // the notched end
        g.fill(bx + 4, top - 9, bx + 6, top - 7, RIBBON);
        g.fill(bx + 2, top - 5, bx + 4, top - 3, LEVEL);    // a brass eyelet
    }

    /** A slip of paper with a quill, standing out of the plate's top edge. */
    static void quill(GuiGraphics g, int x, int top, int alpha) {
        if (alpha <= 8) return;
        int qy = top - 9;
        g.fill(x, qy + 2, x + 8, top + 1, Bezel.fade(PAPER, alpha));
        g.fill(x + 1, qy + 5, x + 7, qy + 6, Bezel.fade(INK, alpha));
        g.fill(x + 1, qy + 7, x + 5, qy + 8, Bezel.fade(INK, alpha));
        for (int i = 0; i < 5; i++) g.fill(x + 6 + i, qy + 4 - i, x + 7 + i, qy + 5 - i, Bezel.fade(0xFFF4E8C8, alpha));
        if (sealed) g.fill(x + 1, qy + 8, x + 4, qy + 11, Bezel.fade(0xFF8A2A1A, alpha));   // a lead closed: a dab of red wax
    }
}
