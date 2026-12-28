package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import static com.cybersicilian.exile_core.ledger.client.LedgerClient.blueprints;
import com.mojang.authlib.GameProfile;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.progress.client.ActCardClient;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

/** Home → Multiblocks. One line per family, with the actual server layouts behind the size and mirror controls. */
final class MultiblocksPage {
    private static final int ROW = 13;
    private static ResourceLocation bookmark;
    private static int savedLayer;
    private int askedAct = -1;
    private List<FrameGuide> machines, personal;
    private boolean preview, sharing;
    private int offerIndex;
    private final ListSearch<GameProfile> recipients = new ListSearch<>(tr("frames.find_player"), GameProfile::getName, 1);

    ListSearch<?> activeSearch() { return sharing ? recipients : search; }

    static boolean unlocked() {
        return blueprints != null && ActCardClient.current() >= ConstructionOrders.firstAct() && FrameProjection.available();
    }

    static void focus(ResourceLocation id) {
        bookmark = id;
        savedLayer = 0;
    }

    private static boolean custom(FrameGuide f) { return blueprints != null && blueprints.personal(f.id()); }
    private List<Family> families;
    private Family selected;
    private FrameDiagram diagram;
    private int layer;
    final ListSearch<Family> search = new ListSearch<>(tr("frames.search"),
            f -> f.name.getString() + " " + f.use.getString() + " " + tr("processes.act", f.act).getString(), 1);

    record Family(Component name, Component use, int act, List<FrameGuide> sizes, Map<ResourceLocation, FrameGuide> mirrors) {
        static Family of(List<FrameGuide> variants) {
            FrameGuide title = variants.getFirst();
            if (custom(title)) return new Family(Component.literal(title.family()), tr("frames.personal"), title.act(), variants, Map.of());
            Map<ResourceLocation, FrameGuide> mirrors = new LinkedHashMap<>();
            List<FrameGuide> sizes = new ArrayList<>();
            for (FrameGuide row : variants) {
                String path = row.id().getPath();
                if (path.endsWith("_mirrored")) {
                    ResourceLocation base = row.id().withPath(path.substring(0, path.length() - "_mirrored".length()));
                    if (variants.stream().anyMatch(v -> v.id().equals(base))) {
                        mirrors.put(base, row);
                        continue;
                    }
                }
                sizes.add(row);
            }
            sizes.sort(Comparator.comparingInt(f -> f.width() * f.depth() * f.height()));
            FrameGuide first = sizes.getFirst();
            String ns = first.id().getNamespace(), group = first.family();
            String words = Character.toUpperCase(group.charAt(0)) + group.substring(1).replace('_', ' ');
            Component name = Component.translatableWithFallback(ns + ".multiblock." + group,
                    Component.translatableWithFallback(ns + ".multiblock." + first.id().getPath(), words).getString());
            Component use = Component.translatableWithFallback(ns + ".multiblock.use." + group, tr("frames.unknown").getString());
            return new Family(name, use, first.act(), sizes, mirrors);
        }
    }

    void accept(List<FrameGuide> rows) {
        machines = rows;
        if (unlocked() && blueprints.designs() == null) return;
        personal = unlocked() ? blueprints.designs() : List.of();
        Map<String, List<FrameGuide>> groups = new LinkedHashMap<>();
        for (FrameGuide row : personal) groups.put(row.id().toString(), List.of(row));
        for (FrameGuide row : rows) {
            groups.computeIfAbsent(row.id().getNamespace() + ":" + row.family(), key -> new ArrayList<>()).add(row);
        }
        families = groups.values().stream().map(Family::of)
                .sorted(Comparator.<Family, Boolean>comparing(f -> !custom(f.sizes.getFirst()))
                        .thenComparing(Comparator.comparingInt(Family::act).reversed())
                        .thenComparing(f -> f.name.getString())).toList();
        search.reread();
        selected = null;
        diagram = null;
        for (Family f : families) for (FrameGuide size : f.sizes) {
            FrameGuide mirror = f.mirrors.get(size.id());
            if (size.id().equals(bookmark) || mirror != null && mirror.id().equals(bookmark)) {
                select(f, size.id().equals(bookmark) ? size : mirror, savedLayer);
                return;
            }
        }
    }

    private void select(Family family, FrameGuide size, int y) {
        selected = family;
        bookmark = size.id();
        savedLayer = y;
        diagram = null;
        if (custom(size)) size = blueprints.resolve(size.id());
        if (size == null) return;
        diagram = new FrameDiagram(size);
        savedLayer = layer = Math.clamp(y, 0, size.height() - 1);
    }

    void draw(LedgerCtx c) {
        if (askedAct != ActCardClient.current()) {
            askedAct = ActCardClient.current();
            machines = null;
            families = null;
            if (unlocked()) blueprints.refresh();
            PacketDistributor.sendToServer(new FrameGuide.Ask());
        }
        int x = c.lx();
        if (machines != null && unlocked() && personal != blueprints.designs()) accept(machines);
        c.header(LedgerScreen.label(Spread.MULTIBLOCKS), x);
        if (families == null) {
            c.text(tr("opening"), x, c.top() + 22, FADED);
            return;
        }
        if (sharing && diagram != null && unlocked() && blueprints.canShare()) {
            drawRecipients(c, diagram.frame);
            detail(c);
            return;
        }
        sharing = false;
        c.right(Integer.toString(families.size()), x + w(), c.top() + 2, FADED);
        int top = c.top() + 20;
        if (unlocked()) {
            int half = w() / 3;
            button(c, x, top, half - 2, tr("frames.capture"), "capture_tip", FrameProjection.waiting() ? null : () -> {
                FrameProjection.clear();
                blueprints.capture();
            });
            boolean bench = blueprints.atBench();
            button(c, x + half, top, half - 2, tr(bench ? "frames.new" : "frames.bench"), "draft_tip",
                    bench ? () -> blueprints.draft(null) : null);
            button(c, x + 2 * half, top, half - 2, tr("frames.paste"), "paste_tip", blueprints::paste);
            top += 17;
            if (!blueprints.offers().isEmpty()) top = drawOffer(c, x, top, blueprints.offers());
        }
        if (blueprints != null && blueprints.status() != null)
            top = c.wrap(blueprints.status(), x, top, RED_INK) + 3;
        int y = search.draw(c.g(), c.font(), x, top, w(), families, List.of(), c.hot());
        List<Family> rows = search.kept();
        if (rows.isEmpty()) {
            c.text(tr("frames.empty"), x, y, FADED);
            return;
        }
        if (selected == null || !rows.contains(selected)) {
            Family first = rows.getFirst();
            select(first, first.sizes.getFirst(), 0);
        }
        int fit = Math.max(1, (c.bottom() - y - 13) / ROW);
        int from = search.scroll().from(rows.size(), fit, x, y, w(), c.bottom() - y);
        for (int i = from; i < Math.min(rows.size(), from + fit); i++, y += ROW) {
            Family f = rows.get(i);
            boolean on = f == selected;
            if (on) c.g().fill(x, y - 2, x + w(), y + ROW - 2, PAPER_SHADE);
            c.text(Component.literal(on ? "▶" : "·"), x + 2, y, on ? RED_INK : FADED);
            c.text(Component.literal(c.font().plainSubstrByWidth(f.name.getString(), w() - 80)), x + 12, y, on ? RED_INK : INK);
            if (f.sizes.size() > 1) c.right("×" + f.sizes.size(), x + w() - 46, y, BRASS_DARK);
            c.right(custom(f.sizes.getFirst()) ? "◆" : tr("processes.act", f.act).getString(), x + w() - 3, y, FADED);
            c.hot().add(x, y - 2, w(), ROW, () -> { if (!on) select(f, f.sizes.getFirst(), 0); }, List.of(f.name, f.use));
        }
        search.scroll().arrows(c.g(), c.font(), x + 5, c.bottom() - 10, fit, c.hot());
        if (diagram == null) select(selected, selected.sizes.getFirst(), savedLayer);
        if (diagram == null) c.text(tr("opening"), c.rx(), c.top() + 20, FADED);
        else detail(c);
    }

    private int drawOffer(LedgerCtx c, int x, int y, List<LedgerBlueprints.Offer> offers) {
        offerIndex = Math.floorMod(offerIndex, offers.size());
        var offer = offers.get(offerIndex);
        Component title = tr("frames.incoming", offer.from(), offer.name());
        c.text(Component.literal(c.font().plainSubstrByWidth(title.getString(), w())), x, y, BRASS_DARK);
        c.hot().add(x, y, w(), 10, null, List.of(title));
        y += 11;
        boolean copy = blueprints.personal(offer.design());
        int slot = (w() - (offers.size() > 1 ? 58 : 0)) / 2;
        button(c, x, y, slot - 2, tr(copy ? "frames.save_copy" : "frames.open_offer"),
                copy ? "save_copy_tip" : "open_offer_tip", () -> blueprints.answer(offer.token(), true));
        button(c, x + slot, y, slot - 2, tr("frames.decline"), "decline_tip", () -> blueprints.answer(offer.token(), false));
        if (offers.size() > 1) button(c, x + slot * 2, y, 56, Component.literal((offerIndex + 1) + "/" + offers.size() + " ▶"),
                "next_offer", () -> offerIndex++);
        return y + 17;
    }

    private void drawRecipients(LedgerCtx c, FrameGuide frame) {
        int x = c.lx(), top = c.top() + 20;
        button(c, x, top, 52, tr("frames.back"), "back_tip", () -> sharing = false);
        c.text(tr("frames.pick_player"), x + 58, top + 3, INK);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;
        var connection = mc.getConnection();
        var online = connection.getListedOnlinePlayers().stream().map(info -> info.getProfile())
                .filter(p -> !p.getId().equals(mc.player.getUUID()) && !mc.getPlayerSocialManager().shouldHideMessageFrom(p.getId()))
                .sorted(Comparator.comparing(GameProfile::getName, String.CASE_INSENSITIVE_ORDER)).toList();
        var players = new ArrayList<>(online);
        for (GameProfile p : blueprints.offlineRecipients()) {
            if (connection.getPlayerInfo(p.getId()) == null && !mc.getPlayerSocialManager().shouldHideMessageFrom(p.getId()))
                players.add(p);
        }
        int y = recipients.draw(c.g(), c.font(), x, top + 19, w(), players, List.of(), c.hot());
        var rows = recipients.kept();
        if (rows.isEmpty()) c.text(tr("frames.no_players"), x, y, FADED);
        int fit = Math.max(1, (c.bottom() - y - 13) / ROW);
        int from = recipients.scroll().from(rows.size(), fit, x, y, w(), c.bottom() - y);
        for (int i = from; i < Math.min(rows.size(), from + fit); i++, y += ROW) {
            GameProfile player = rows.get(i);
            if (c.mouseX() >= x && c.mouseX() < x + w() && c.mouseY() >= y - 2 && c.mouseY() < y + ROW - 2)
                c.g().fill(x, y - 2, x + w(), y + ROW - 2, PAPER_SHADE);
            boolean offline = connection.getPlayerInfo(player.getId()) == null;
            String action = tr(offline ? "frames.queue_offer" : "frames.send_offer").getString();
            String name = (offline ? "○ " : "● ") + player.getName();
            c.text(Component.literal(c.font().plainSubstrByWidth(name, w() - c.font().width(action) - 12)), x + 3, y, INK);
            c.right(action, x + w() - 3, y, BRASS_DARK);
            c.hot().add(x, y - 2, w(), ROW, () -> {
                blueprints.share(frame.id(), player.getId());
                sharing = false;
            }, List.of(tr(offline ? "frames.queue_offer_tip" : "frames.send_offer_tip", selected.name, player.getName())));
        }
        recipients.scroll().arrows(c.g(), c.font(), x + 5, c.bottom() - 10, fit, c.hot());
    }

    private void detail(LedgerCtx c) {
        FrameGuide f = diagram.frame;
        int x = c.rx(), end = x + w();
        c.header(selected.name, x);
        FrameProjection.receipt(c, f);
        int y = c.wrap(selected.use, x, c.top() + 20, INK) + 5;
        if (unlocked() && !custom(f)) {
            y = c.wrap(tr(f.formed() ? "frames.strike" : "frames.controller"), x, y, BRASS_DARK) + 2;
        }
        boolean mirrored = selected.mirrors.containsValue(f);
        FrameGuide standard = mirrored ? selected.sizes.stream().filter(s -> selected.mirrors.get(s.id()) == f)
                .findFirst().orElseThrow() : f;
        int at = selected.sizes.indexOf(standard);
        FrameGuide base = selected.sizes.get(at), mirror = selected.mirrors.get(base.id());
        int sizeWidth = mirror == null ? w() : w() - 86;
        Component size = tr("frames.size", f.width(), f.depth(), f.height());
        stepper(c, x, y, sizeWidth, size, at, selected.sizes.size(), i -> {
            FrameGuide choice = selected.sizes.get(i);
            select(selected, mirrored ? selected.mirrors.getOrDefault(choice.id(), choice) : choice, 0);
        });
        if (mirror != null) button(c, end - 82, y, 82, tr(mirrored ? "frames.mirrored" : "frames.normal"),
                "mirror", () -> select(selected, mirrored ? base : mirror, layer));
        y += 17;
        stepper(c, x, y, w(), tr("frames.layer", layer + 1, f.height()), layer, f.height(), i -> {
            preview = false;
            savedLayer = layer = i;
        });
        boolean tools = unlocked();
        if (!tools || !preview || !f.complete() || !blueprints.preview(c, f, y + 15, c.bottom() - 32))
            diagram.draw(c, layer, y + 15, c.bottom() - 32);
        if (tools) {
            boolean share = blueprints.canShare();
            int slots = (custom(f) ? 3 : 2) + (share ? 1 : 0);
            int slot = w() / slots, row = c.bottom() - 31;
            button(c, x, row, slot - 2, tr(preview ? "frames.layers" : "frames.preview"), "preview_tip",
                    f.complete() || preview ? () -> preview = !preview : null);
            button(c, x + slot, row, slot - 2, tr("frames.export"), "export_tip",
                    f.complete() ? () -> blueprints.export(f, selected.name) : null);
            if (custom(f)) button(c, x + slot * 2, row, slot - 2, tr("frames.edit"), "draft_tip",
                    blueprints.atBench() ? () -> blueprints.draft(f.id()) : null);
            if (share) button(c, x + slot * (slots - 1), row, slot - 2, tr(sharing ? "frames.back" : "frames.share"),
                    sharing ? "back_tip" : "share_tip", () -> {
                        sharing = !sharing;
                        if (sharing) {
                            recipients.reread();
                            blueprints.requestRecipients();
                        }
                    });
        } else c.text(tr(f.formed() ? "frames.strike" : "frames.controller"), x, c.bottom() - 31, BRASS_DARK);
        actions(c, f);
    }

    private void actions(LedgerCtx c, FrameGuide f) {
        int x = c.rx(), y = c.bottom() - 15;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (FrameProjection.waiting()) {
            c.text(tr("frames.sending"), x, y, BRASS_DARK);
            return;
        }
        boolean active = FrameProjection.active();
        boolean drones = FrameProjection.available() && askedAct >= ConstructionOrders.firstAct();
        int width = (w() - (active ? 20 : 0)) / (drones ? 2 : 1);
        button(c, x, y, width - 2, tr("frames.project"), "aim", () -> FrameProjection.begin(diagram));
        x += width;
        if (active) {
            button(c, x, y, 17, Component.literal("×"), "clear", FrameProjection::clear);
            x += 20;
        }
        if (drones) {
            boolean pinned = FrameProjection.pinned(f);
            button(c, x, y, width - 2, tr(pinned ? "frames.send" : "frames.build"),
                    !f.complete() ? "missing" : pinned ? "send_tip" : "build_tip",
                    f.complete() ? () -> FrameProjection.build(diagram) : null);
        }
    }

    boolean scroll(double delta) {
        if (diagram == null || delta == 0) return false;
        preview = false;
        savedLayer = layer = Math.clamp(layer - (int) Math.signum(delta), 0, diagram.frame.height() - 1);
        return true;
    }

    private static void stepper(LedgerCtx c, int x, int y, int width, Component text, int at, int count,
                                java.util.function.IntConsumer pick) {
        if (count > 1) {
            button(c, x, y, 19, Component.literal("◀"), "previous", at > 0 ? () -> pick.accept(at - 1) : null);
            button(c, x + width - 19, y, 19, Component.literal("▶"), "next", at + 1 < count ? () -> pick.accept(at + 1) : null);
        }
        c.text(text, x + (width - c.font().width(text)) / 2, y + 2, INK);
    }

    private static void button(LedgerCtx c, int x, int y, int width, Component label, String tip, Runnable click) {
        boolean hover = c.mouseX() >= x && c.mouseX() < x + width && c.mouseY() >= y && c.mouseY() < y + 13;
        c.g().fill(x, y, x + width, y + 13, hover && click != null ? PAPER_EDGE : PAPER_SHADE);
        LedgerInk.outline(c.g(), x, y, width, 13, click == null ? PAPER_EDGE : BRASS_DARK);
        c.text(label, x + (width - c.font().width(label)) / 2, y + 3, click == null ? FADED : INK);
        Component help = tr("frames." + tip);
        boolean aim = tip.equals("aim"), build = tip.equals("build_tip");
        List<Component> lines = aim || build
                ? List.of(tr(aim ? "frames.pin" : "frames.confirm", LedgerClient.OPEN.getTranslatedKeyMessage()), help)
                : List.of(help);
        if (tip.equals("capture_tip")) lines = List.of(tr("frames.capture_keys", LedgerClient.OPEN.getTranslatedKeyMessage()), help);
        c.hot().add(x, y, width, 13, click, lines);
    }
}
