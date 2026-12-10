package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.num;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.character.CharacterTags;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.ledger.Trait;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.purse.client.PurseClient;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Self page: who you are on the left (your portrait beside your species, background and level, then what you are as
 * a table of traits), and what you have made of yourself on the right: the vessels taken in, your best skills, the body's
 * Resonance and the purse at the foot (#1503: tables, not prose; Ian, 2026-12-02: "need some love").
 */
final class SelfPage {
    private static final int RES_H = 16, PURSE_H = 18, PHOTO_W = 84, PHOTO_H = 112, ROW = 14, TRAIT = 18, SKILL = 18;
    private static final int GREEN = 0xFF3E6A2A, TAG = 16;
    private int resSeen = -1, resDelta;
    private long resUntil;

    void draw(LedgerCtx c, Runnable toDraft, Consumer<Skill> toSkill) {
        LedgerView.Self s = c.view().character();
        left(c, s, toDraft);
        int y = attributes(c, s, c.rx(), c.top()) + 6, foot = c.bottom() - PURSE_H;
        best(c, c.rx(), y, foot - RES_H - 4, toSkill);
        resonance(c, c.rx(), foot - RES_H);
        purse(c, c.rx(), foot);
    }

    // ---- Who you are -----------------------------------------------------------------------------------------

    private void left(LedgerCtx c, LedgerView.Self s, Runnable toDraft) {
        LocalPlayer p = Minecraft.getInstance().player;
        int x = c.lx(), y = c.top() + 20;
        c.header(Component.literal(p == null ? "" : Characters.name(p)), x);
        c.g().blitSprite(LedgerScreen.sprite("photo"), x, y, PHOTO_W, PHOTO_H);
        if (p != null) portrait(c.g(), p, x + PHOTO_W / 2, y + PHOTO_H / 2, 42, c.mouseX(), c.mouseY());
        int tx = x + PHOTO_W + 10, tw = w() - PHOTO_W - 10, ty = y + 4;
        if (!s.species().isEmpty()) ty = fact(c, "self.species", s.species(), tx, ty, tw, List.of(Component.literal(s.speciesText())));
        if (s.background() != null) ty = fact(c, "self.background", s.background(), tx, ty, tw, List.of(tr("trait", s.kit())));
        ty = fact(c, "self.level", Integer.toString(s.level()), tx, ty, tw, List.of(tr("character_how")));
        ty = xpBar(c, s, tx, ty, tw) + 6;
        if (s.drafts() > 0) {
            Component go = tr("drafts_waiting", s.drafts());
            LedgerInk.slip(c.g(), tx, ty, tw, 16, true);
            LedgerInk.text(c.g(), c.font(), go, tx + 5, ty + 4, GOLD);
            c.hot().add(tx, ty, tw, 16, toDraft, List.of(tr("to_draft")));
        }
        y = tags(c, s.tags(), x, y + PHOTO_H + 8);
        if (s.background() == null) backgrounds(c, x, y);
        else traits(c, s.traits(), x, y);
    }

    /** A line of the table beside the portrait: what it is, and what it is for you. Returns the y under it. */
    private static int fact(LedgerCtx c, String key, String value, int x, int y, int width, List<Component> tip) {
        Component label = tr(key);
        LedgerInk.text(c.g(), c.font(), label, x, y, FADED);
        int room = width - c.font().width(label) - 6;
        c.right(c.font().plainSubstrByWidth(value, room), x + width, y, INK);
        c.g().fill(x, y + 10, x + width, y + 11, PAPER_EDGE);
        c.hot().add(x, y - 1, width, ROW - 2, null, tip);
        return y + ROW;
    }

    /**
     * The dialogue tags you carry (#2116), as a row of pictures (each the picture of the pick that gave it): the tag's
     * name and that pick on hover. Returns the y under them.
     */
    private static int tags(LedgerCtx c, List<CharacterTags.Shown> tags, int x, int y) {
        if (tags.isEmpty()) return y;
        int per = Math.max(1, (w() + 2) / (TAG + 2));
        for (int i = 0; i < tags.size(); i++) {
            CharacterTags.Shown t = tags.get(i);
            int ix = x + i % per * (TAG + 2), iy = y + i / per * (TAG + 2);
            LedgerInk.trait(c.g(), t.icon(), ix, iy);
            c.hot().add(ix, iy, TAG, TAG, null, List.of(Component.literal("[" + t.name() + "]").withStyle(ChatFormatting.GOLD),
                    tr("self.tag_from", t.from()), tr("self.tag_text").copy().withStyle(ChatFormatting.GRAY)));
        }
        return y + (tags.size() + per - 1) / per * (TAG + 2) + 4;
    }

    /** The way to the next character level; returns the y under it. */
    static int xpBar(LedgerCtx c, LedgerView.Self s, int x, int y, int width) {
        boolean capped = s.to() <= s.from();
        LedgerInk.bar(c.g(), x, y, width, 5, capped ? 1f : (float) ((s.xp() - s.from()) / (s.to() - s.from())), RESONANT);
        c.hot().add(x, y - 2, width, 8, null, List.of(capped ? tr("character_max")
                        : tr("character_xp", num(s.xp() - s.from()), num(s.to() - s.from()), s.level() + 1),
                tr("character_how").copy().withStyle(ChatFormatting.GRAY)));
        return y + 5;
    }

    /**
     * What you are, each with its icon: a gain marked up and a price down, its words on hover; a flaw bought off is struck
     * out. More than the column holds runs on in a second.
     */
    private static void traits(LedgerCtx c, List<Trait> traits, int x, int y) {
        if (traits.isEmpty()) return;
        LedgerInk.header(c.g(), c.font(), tr("self.traits"), x, y);
        y += 20;
        int rows = Math.max(1, (c.bottom() - y) / TRAIT);
        boolean two = traits.size() > rows;
        int width = two ? (w() - 6) / 2 : w();
        for (int i = 0; i < Math.min(traits.size(), rows * 2); i++) {
            trait(c, traits.get(i), x + i / rows * (width + 6), y + i % rows * TRAIT, width);
        }
    }

    private static void trait(LedgerCtx c, Trait t, int x, int y, int width) {
        LedgerInk.trait(c.g(), t.icon(), x, y);
        c.g().blitSprite(LedgerScreen.sprite(t.gain() ? "mark/gain" : "mark/price"), x + 20, y + 5, 7, 6);
        int room = width - 30;
        if (t.buyable()) {
            Component buy = tr("buy_flaw");
            int bw = c.font().width(buy);
            LedgerInk.text(c.g(), c.font(), buy, x + width - bw, y + 4, GOLD);
            c.hot().add(x + width - bw, y + 3, bw, 10, () -> c.send().accept(Ledger.Action.FLAW, ""), List.of(tr("buy_flaw_tip")));
            room -= bw + 4;
        }
        MutableComponent name = Component.literal(t.name());
        MutableComponent shown = Component.literal(c.font().plainSubstrByWidth(t.name(), room));
        if (t.off()) shown.withStyle(ChatFormatting.STRIKETHROUGH);
        LedgerInk.text(c.g(), c.font(), shown, x + 30, y + 4, t.off() ? FADED : t.gain() ? GREEN : RED_INK);
        if (!t.text().isEmpty()) c.hot().add(x, y, width, TRAIT - 1, null, List.of(
                name.withStyle(t.gain() ? ChatFormatting.GREEN : ChatFormatting.RED), Component.literal(t.text())));
    }

    /** No background yet: the list to choose from, each one's head start, kit and flaw on hover. */
    private static void backgrounds(LedgerCtx c, int x, int y) {
        c.text(tr("choose_background"), x, y, GOLD);
        y += 11;
        for (LedgerView.BackgroundLine b : c.view().backgrounds()) {
            if (y > c.bottom() - 10) break;
            c.text(Component.literal("• " + b.name()), x, y, INK);
            String[] head = b.headStart().split(",");   // none listed: they are drawn at random
            c.hot().add(x, y - 1, w(), 10, () -> c.send().accept(Ledger.Action.BACKGROUND, b.id()), List.of(
                    Component.literal(b.name()).withStyle(ChatFormatting.GOLD),
                    head.length > 1 ? tr("head_start", skillName(head[0]), skillName(head[1])) : tr("head_start_drawn"),
                    tr("trait", b.trait()).copy().withStyle(ChatFormatting.GREEN),
                    tr("flaw", b.flaw()).copy().withStyle(ChatFormatting.RED),
                    tr("choose_once").copy().withStyle(ChatFormatting.GRAY)));
            y += 10;
        }
    }

    /**
     * You, as the inventory draws you, at the height a Human is drawn whatever your species', looking toward the pointer.
     * The inventory's own way in clips to screen units, which the Ledger's canvas is not drawn in, so this poses you itself.
     */
    private static void portrait(GuiGraphics g, LocalPlayer p, int cx, int cy, int perBlock, int mx, int my) {
        float across = (float) Math.atan((cx - mx) / 40f), up = (float) Math.atan((cy - 30 - my) / 40f);
        Quaternionf pose = new Quaternionf().rotateZ(Mth.PI), camera = new Quaternionf().rotateX(up * 20f * Mth.DEG_TO_RAD);
        pose.mul(camera);
        float body = p.yBodyRot, yaw = p.getYRot(), pitch = p.getXRot(), headO = p.yHeadRotO, head = p.yHeadRot;
        p.yBodyRot = 180f + across * 20f;
        p.setYRot(180f + across * 40f);
        p.setXRot(-up * 20f);
        p.yHeadRot = p.getYRot();
        p.yHeadRotO = p.getYRot();
        InventoryScreen.renderEntityInInventory(g, cx, cy, perBlock / p.getScale(), new Vector3f(0, p.getBbHeight() / 2f, 0), pose, camera, p);
        p.yBodyRot = body;
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.yHeadRotO = headO;
        p.yHeadRot = head;
    }

    // ---- What you have made of yourself ----------------------------------------------------------------------

    /** The attribute table in icons and figures: a row each, its picks and what they give in all, the words on hover
     * (docs/feedback.md § Icons before words); returns the y under it. */
    private static int attributes(LedgerCtx c, LedgerView.Self s, int x, int y) {
        c.header(tr("attributes"), x);
        y += 20;
        int picksX = x + 18, givesX = x + 46;
        c.text(tr("attr_col.picks"), picksX, y, FADED);
        c.text(tr("attr_col.gives"), givesX, y, FADED);
        y += 10;
        c.g().fill(x, y, x + w(), y + 1, PAPER_EDGE);
        y += 4;
        for (Attribute a : Attribute.values()) {
            Component name = Component.translatable("exile_core.attribute." + a.id());
            Component gives = switch (a) {
                case VITALITY -> tr("attr_gives.vitality", s.limbBonus());
                case STAMINA -> tr("attr_gives.stamina", s.stamina(), s.carry());
                case FOCUS -> tr("attr_gives.focus", s.mana());
            };
            LedgerInk.attribute(c.g(), a, x, y);
            c.right(Integer.toString(s.attributes()[a.ordinal()]), picksX + 16, y + 4, INK);
            LedgerInk.gains(c.g(), c.font(), a, s.limbBonus(), s.stamina(), s.carry(), s.mana(), givesX, y, INK);
            c.hot().add(x, y, w(), 16, null, List.of(name.copy().withStyle(ChatFormatting.GOLD), tr("attribute." + a.id()),
                    tr("attr_col.gives").copy().append(": ").append(gives).withStyle(ChatFormatting.GRAY)));
            y += 17;
        }
        return y;
    }

    /** Your best skills, as many as there is room for: icon, name, the way to the next level, and the level; each opens its page. */
    private static void best(LedgerCtx c, int x, int y, int bottom, Consumer<Skill> toSkill) {
        List<LedgerView.SkillPage> best = c.view().skills().stream().sorted(Comparator.comparingInt(LedgerView.SkillPage::level)
                .thenComparingDouble(LedgerView.SkillPage::fraction).reversed()).toList();
        if (best.isEmpty()) return;
        LedgerInk.header(c.g(), c.font(), tr("self.best"), x, y);
        y += 19;
        for (LedgerView.SkillPage p : best) {
            if (y + SKILL > bottom) break;
            LedgerInk.skill(c.g(), p.skill(), x, y);
            LedgerInk.text(c.g(), c.font(), SkillPages.skillName(p.skill()), x + 20, y + 1, INK);
            c.right(Integer.toString(p.level()), x + w() - 2, y + 4, INK);
            LedgerInk.bar(c.g(), x + 20, y + 11, w() - 44, 3, p.fraction(), RESONANT);
            c.hot().add(x, y, w(), SKILL - 1, () -> toSkill.accept(p.skill()), List.of(tr("draft.open_skill", SkillPages.skillName(p.skill()))));
            y += SKILL;
        }
    }

    /**
     * The body's Resonance (#284), held over capacity in Resonant blue above the purse, read from {@link ResonancePool}
     * (the client's synced bar). A change while the Ledger is open is pencilled beside it for a few seconds and fades,
     * the way the HUD's gain ticker does. Nothing is drawn when no mod holds a bar.
     */
    private void resonance(LedgerCtx c, int x, int y) {
        var player = Minecraft.getInstance().player;
        int have = ResonancePool.amount(player), cap = ResonancePool.capacity(player);
        if (cap <= 0) return;
        long now = System.currentTimeMillis();
        if (resSeen >= 0 && have != resSeen) {
            resDelta = (now < resUntil ? resDelta : 0) + have - resSeen;
            resUntil = now + 3000;
        }
        resSeen = have;
        c.text(tr("resonance"), x, y, RESONANT);
        c.right(have + " / " + cap, x + w() - 2, y, RESONANT);
        LedgerInk.bar(c.g(), x, y + 10, w(), 3, have / (float) cap, RESONANT);
        if (now < resUntil && resDelta != 0) {
            int alpha = (int) Mth.clamp((resUntil - now) / 3000f * 255, 40, 255);
            String note = (resDelta > 0 ? "+" : "") + resDelta;
            c.g().drawString(c.font(), note, x + c.font().width(tr("resonance")) + 4, y,
                    (alpha << 24) | (resDelta > 0 ? RESONANT : RED_INK) & 0xFFFFFF, false);
        }
        c.hot().add(x, y - 1, w(), RES_H - 2, null, List.of(tr("resonance_tip").copy().withStyle(ChatFormatting.GRAY)));
    }

    /** The coin purse, diamonds first (#217): each count written beside its coin, never over it. */
    private static void purse(LedgerCtx c, int x, int y) {
        int width = w(), cell = (width - 4) / 4;
        long[] counts = PurseClient.counts();
        c.g().fill(x, y, x + width, y + PURSE_H, PurseClient.LEATHER_DARK);
        c.g().fill(x + 1, y + 1, x + width - 1, y + PURSE_H - 1, PurseClient.LEATHER);
        for (int i = 0; i < 4; i++) {
            int kind = 3 - i, cx = x + 2 + i * cell;
            ItemStack coin = Purse.coin(Purse.Kind.values()[kind], 1);
            if (coin.isEmpty()) continue;
            boolean none = counts[kind] == 0;
            c.g().renderItem(coin, cx, y + 1);
            if (none) c.g().fill(cx, y + 1, cx + 16, y + 17, 0x88402A18);
            String n = c.font().plainSubstrByWidth(counts[kind] > 99_999 ? "99,999+" : num(counts[kind]), cell - 20);
            c.g().drawString(c.font(), n, cx + 18, y + 5, none ? 0xFF8A7560 : 0xFFFFF0D0, false);
        }
        c.hot().add(x, y, width, PURSE_H, null,
                List.of(Component.translatable("exile_core.purse.title", PurseClient.format(Purse.ClientState.copper()))));
    }

    private static Component skillName(String id) { return com.cybersicilian.exile_core.skills.SkillTable.name(id); }
}
