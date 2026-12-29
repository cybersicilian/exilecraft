package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile.rules.company.Company.Rank;
import com.cybersicilian.exile_core.company.CompanyNet.Verb;
import com.cybersicilian.exile_core.company.CompanyNet;
import com.cybersicilian.exile_core.company.PartyTradeNet;
import com.cybersicilian.exile_core.company.CompanyView;
import com.cybersicilian.exile_core.company.client.CompanyClient;
import com.cybersicilian.exile_core.company.client.HouseNameScreen;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BannerItem;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The Ledger's Company page (docs/companies.md): the party on the left, the house on the right, each a roll of its
 * members (name, level, rank) with what you may do under it. Click a member to act on them; slips do the rest.
 */
final class CompanySpread {
    private static final int ROW = 13, SLIP_H = 16;
    /** The member picked on each roll, by kind. */
    private static @Nullable UUID party, house;
    private static int partyPage, housePage, nearbyPage;
    private static boolean partyNearby;

    private CompanySpread() {}

    static Component tr(String key, Object... args) { return Component.translatable("exile_core.company." + key, args); }

    static void draw(LedgerCtx c) {
        CompanyView v = CompanyClient.view();
        side(c, c.lx(), Kind.PARTY, v.party(), v);
        side(c, c.rx(), Kind.HOUSE, v.house(), v);
    }

    private static void side(LedgerCtx c, int x, Kind kind, @Nullable CompanyView.Roll roll, CompanyView v) {
        int y = c.top();
        if (roll == null) {
            c.header(tr(kind == Kind.PARTY ? "party" : "house"), x, y);
            y = c.wrap(tr(kind == Kind.PARTY ? "party.none" : "house.none", key()), x, y + 20, FADED) + 6;
            if (kind == Kind.HOUSE) {
                boolean banner = holdsBanner();
                y = slip(c, x, y, tr("house.found"), banner, tr(banner ? "house.found_tip" : "house.found_need"),
                        () -> Minecraft.getInstance().setScreen(new HouseNameScreen(Verb.FOUND, "")));
            } else {
                nearby(c, x, y, c.bottom());
            }
            return;
        }
        Component title = kind == Kind.PARTY ? tr("party") : Component.literal(roll.name());
        c.header(title, x, y);
        int bannerY = y - 2;
        roll.banner().ifPresent(b -> c.g().renderItem(CompanyClient.banner(b), x + w() - 16, bannerY));
        y += 20;
        @Nullable UUID picked = kind == Kind.PARTY ? party : house;
        if (kind == Kind.PARTY) {
            if (v.ceiling() > 0 || v.cached() > 0) {
                c.hot().add(x, y - 18, w(), 16, null, List.of(tr("band.ceiling", v.ceiling()), tr("band.cached", v.cached())));
            }
            inline(c, x, y, tr(partyNearby ? "party.show_members" : "party.show_nearby"), () -> partyNearby = !partyNearby);
            y += SLIP_H + 3;
            if (partyNearby) {
                nearby(c, x, y, c.bottom() - 62);
                verbs(c, x, c.bottom() - 57, kind, roll, picked);
                return;
            }
        }
        int limit = c.bottom() - (kind == Kind.PARTY ? 78 : 59);
        int pageSize = Math.max(1, (limit - y) / ROW);
        int pages = Math.max(1, (roll.rows().size() + pageSize - 1) / pageSize);
        int page = Math.min(kind == Kind.PARTY ? partyPage : housePage, pages - 1);
        if (kind == Kind.PARTY) partyPage = page; else housePage = page;
        for (CompanyView.Row r : roll.rows().subList(page * pageSize, Math.min((page + 1) * pageSize, roll.rows().size()))) {
            boolean on = r.character().equals(picked);
            if (on) c.g().fill(x - 2, y - 2, x + w(), y + ROW - 3, 0x332A1A0A);
            boolean heir = r.character().equals(roll.heir());
            c.text(Component.literal(c.font().plainSubstrByWidth(r.name(), w() - (heir ? 110 : 70))), x, y, r.awake() ? INK : FADED);
            if (heir) c.right(tr("heir").getString(), x + w() - 70, y, GOLD);
            c.right(rank(r.rank()).getString(), x + w() - 28, y, r.rank() == Rank.MEMBER ? FADED : GOLD);
            c.right(Integer.toString(r.level()), x + w(), y, INK);
            UUID id = r.character();
            c.hot().add(x - 2, y - 2, w() + 2, ROW, () -> pick(kind, on ? null : id),
                    List.of(Component.literal(r.name()), tr(r.awake() ? "awake" : "asleep"), tr("level", r.level())));
            y += ROW;
        }
        if (pages > 1) {
            int at = x;
            if (page > 0) at = inline(c, at, y, Component.literal("‹"), () -> setPage(kind, page - 1));
            c.text(Component.literal((page + 1) + "/" + pages), at + 2, y + 4, FADED);
            if (page + 1 < pages) inline(c, at + 36, y, Component.literal("›"), () -> setPage(kind, page + 1));
        }
        verbs(c, x, c.bottom() - (kind == Kind.PARTY ? 57 : 38), kind, roll, picked);
    }

    private static void setPage(Kind kind, int page) { if (kind == Kind.PARTY) partyPage = page; else housePage = page; }

    /** The same six-block reach as the gesture; the server checks it again when clicked. */
    private static void nearby(LedgerCtx c, int x, int y, int bottom) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || y + ROW * 2 > bottom) return;
        var players = mc.level.players().stream()
                .filter(p -> p != mc.player && !p.isSpectator() && mc.player.distanceToSqr(p) <= 36)
                .sorted(java.util.Comparator.comparingDouble(p -> mc.player.distanceToSqr(p))).toList();
        if (players.isEmpty()) return;
        c.text(tr("party.nearby"), x, y, FADED);
        y += ROW;
        int pageSize = Math.max(1, (bottom - y - SLIP_H) / ROW);
        int pages = (players.size() + pageSize - 1) / pageSize;
        nearbyPage = Math.min(nearbyPage, pages - 1);
        for (var player : players.subList(nearbyPage * pageSize, Math.min((nearbyPage + 1) * pageSize, players.size()))) {
            Component label = tr("party.reach", player.getName());
            c.text(Component.literal(c.font().plainSubstrByWidth(label.getString(), w())), x, y, INK);
            c.hot().add(x, y - 2, w(), ROW, () -> PacketDistributor.sendToServer(new CompanyNet.ReachParty(player.getId())),
                    List.of(tr("party.reach_tip")));
            y += ROW;
        }
        if (pages > 1) {
            int page = nearbyPage, at = x;
            if (page > 0) at = inline(c, at, y, Component.literal("‹"), () -> nearbyPage = page - 1);
            c.text(Component.literal((page + 1) + "/" + pages), at + 2, y + 4, FADED);
            if (page + 1 < pages) inline(c, at + 36, y, Component.literal("›"), () -> nearbyPage = page + 1);
        }
    }

    /** The slips under a roll: for the member picked (rank allowing), then the company's own. */
    private static void verbs(LedgerCtx c, int x, int y, Kind kind, CompanyView.Roll roll, @Nullable UUID picked) {
        int at = x;
        CompanyView.Row target = picked == null ? null
                : roll.rows().stream().filter(r -> r.character().equals(picked)).findFirst().orElse(null);
        UUID me = CompanyClient.view().self();
        if (kind == Kind.PARTY) {
            if (target != null && target.awake() && !target.character().equals(me)) {
                inline(c, x, y, tr("trade.title"), () -> PacketDistributor.sendToServer(
                        new PartyTradeNet.Action(target.character(), PartyTradeNet.Action.REQUEST, -1, 0)));
            }
            y += SLIP_H + 3;
            if (target != null && roll.leads() && !target.character().equals(me)) {
                at = inline(c, x, y, tr("verb.hand_lead"), () -> confirm(kind, Verb.PROMOTE, picked, target.name()));
                inline(c, at, y, tr("verb.expel"), () -> confirm(kind, Verb.EXPEL, picked, target.name()));
            }
            inline(c, x, y + SLIP_H + 3, tr("verb.leave"), () -> confirm(kind, Verb.LEAVE, null, roll.name()));
            return;
        }
        if (target != null && roll.leads() && !target.character().equals(me)) {
            boolean lead = kind == Kind.PARTY || target.rank() == Rank.OFFICER;
            at = inline(c, at, y, tr(lead ? "verb.hand_lead" : "verb.raise"), () -> {
                if (lead) confirm(kind, Verb.PROMOTE, picked, target.name()); else act(kind, Verb.PROMOTE, picked);
            });
            if (target.rank() == Rank.OFFICER) at = inline(c, at, y, tr("verb.lower"), () -> act(kind, Verb.DEMOTE, picked));
            if (kind == Kind.HOUSE) {
                boolean named = target.character().equals(roll.heir());
                at = inline(c, at, y, tr(named ? "verb.unname_heir" : "verb.name_heir"), () -> act(kind, Verb.HEIR, picked));
            }
        }
        if (target != null && roll.mine().above(target.rank()) && roll.mine() != Rank.MEMBER) {
            at = inline(c, at, y, tr("verb.expel"), () -> confirm(kind, Verb.EXPEL, picked, target.name()));
        }
        y += SLIP_H + 3;
        at = x;
        at = inline(c, at, y, tr("verb.leave"), () -> confirm(kind, Verb.LEAVE, null, roll.name()));
        if (kind == Kind.HOUSE && roll.leads()) {
            at = inline(c, at, y, tr("verb.restyle"), () -> Minecraft.getInstance().setScreen(new HouseNameScreen(Verb.RESTYLE, roll.name())));
            at = inline(c, at, y, tr("verb.disband"), () -> confirm(kind, Verb.DISBAND, null, roll.name()));
            // The house's succession law (#3110): each click moves to the next, LEADER, HEIR, ELDEST.
            var laws = com.cybersicilian.exile.rules.company.Company.Succession.values();
            var next = laws[(roll.law().ordinal() + 1) % laws.length];
            Component law = tr("law", tr("law." + roll.law().name().toLowerCase(java.util.Locale.ROOT)));
            inline(c, at, y, law, () -> CompanyClient.act(kind, Verb.LAW, null, next.name()));
        }
    }

    private static void act(Kind kind, Verb verb, @Nullable UUID target) {
        CompanyClient.act(kind, verb, target, "");
        pick(kind, null);
    }

    /** Recheck the server's current permissions on confirmation, not when the slip is drawn. */
    private static void confirm(Kind kind, Verb verb, @Nullable UUID target, String name) {
        Minecraft mc = Minecraft.getInstance();
        Screen parent = mc.screen;
        Component subject = verb == Verb.LEAVE && kind == Kind.PARTY ? tr("party") : Component.literal(name);
        mc.setScreen(new ConfirmScreen(yes -> {
            mc.setScreen(parent);
            if (yes) act(kind, verb, target);
        }, tr("confirm." + verb.name().toLowerCase(java.util.Locale.ROOT), subject), tr("confirm.detail")));
    }

    private static void pick(Kind kind, @Nullable UUID id) {
        if (kind == Kind.PARTY) party = id;
        else house = id;
    }

    /** A paper slip with {@code label} at {@code x, y}; returns where the next one goes. */
    private static int inline(LedgerCtx c, int x, int y, Component label, Runnable click) {
        int bw = c.font().width(label) + 12;
        LedgerInk.slip(c.g(), x, y, bw, SLIP_H, true);
        c.text(label, x + 6, y + 4, INK);
        c.hot().add(x, y, bw, SLIP_H, click, List.of(label));
        return x + bw + 4;
    }

    /** A slip on a line of its own, lit when it may be used, with its tooltip; returns the line under it. */
    private static int slip(LedgerCtx c, int x, int y, Component label, boolean on, Component tip, Runnable click) {
        int bw = c.font().width(label) + 12;
        LedgerInk.slip(c.g(), x, y, bw, SLIP_H, on);
        c.text(label, x + 6, y + 4, on ? INK : FADED);
        c.hot().add(x, y, bw, SLIP_H, on ? click : null, List.of(tip));
        return y + SLIP_H + 4;
    }

    private static Component rank(Rank r) { return tr("rank." + r.name().toLowerCase(java.util.Locale.ROOT)); }

    private static boolean holdsBanner() {
        var p = Minecraft.getInstance().player;
        return p != null && (p.getMainHandItem().getItem() instanceof BannerItem || p.getOffhandItem().getItem() instanceof BannerItem);
    }

    private static Component key() { return LedgerClient.OPEN.getTranslatedKeyMessage(); }
}
