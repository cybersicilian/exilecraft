package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import static com.cybersicilian.exile_core.ledger.client.LedgerClient.blueprints;
import com.mojang.authlib.GameProfile;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.form.FrameDrawings;
import com.cybersicilian.exile_core.multiblock.form.RetrofitPlans;
import com.cybersicilian.exile_core.progress.client.ActCardClient;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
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
    private static boolean isometric;
    private boolean stock;
    final YardPage yard = new YardPage();
    private BlueprintCamera viewport;
    private FrameIsometric model;
    private final BlueprintFolders folders = new BlueprintFolders();
    private boolean sharing, organizeWhenLoaded;
    private int offerIndex;
    private final ListSearch<GameProfile> recipients = new ListSearch<>(tr("frames.find_player"), GameProfile::getName, 1);

    ListSearch<?> activeSearch() { return sharing ? recipients : folders.open() ? folders.search : search; }

    static boolean unlocked() {
        return blueprints != null && ActCardClient.current() >= ConstructionOrders.firstAct() && FrameProjection.available();
    }

    static void focus(ResourceLocation id) {
        bookmark = id;
        savedLayer = 0;
    }

    private String requestedFamily;
    private boolean missingPlan;

    void openFamily(String family) {
        requestedFamily = family;
        search.find("");
        search.focus(false);
        folders.showAll();
        missingPlan = sharing = organizeWhenLoaded = stock = isometric = false;
        yard.close();
    }

    private static boolean custom(FrameGuide f) { return blueprints != null && blueprints.personal(f.id()); }
    private List<Family> families;
    private final Map<ResourceLocation, FrameGuide> modular = new LinkedHashMap<>();
    private FrameChange change;
    private Map<ResourceLocation,com.cybersicilian.exile_core.multiblock.form.MountBook.Kit> routes = Map.of();
    private int route;
    private com.cybersicilian.exile_core.multiblock.form.PanelGrade grade;

    void mounts(Map<ResourceLocation,com.cybersicilian.exile_core.multiblock.form.MountBook.Kit> kits) {
        routes = kits;
        if (diagram != null && !kits.isEmpty()) refit();
    }

    private void refit() {
        diagram = diagram.refit(FittingRoute.of(routes.get(diagram.frame.id()),route,grade));
    }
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
            if (RetrofitPlans.is(first.id())) {
                Component host = FrameDiagram.nameOf(first.family());
                if (RetrofitPlans.post(first.id())) {
                    var label=Component.translatableWithFallback("exile_core.ledger.frames.posts","%s • Service Posts",host);
                    return new Family(label,ServicePostNotes.hint(first.family()),first.act(),sizes,mirrors);
                }
                var name = Component.translatableWithFallback("exile_core.ledger.frames.rails", "%s • Rails", host);
                var use = Component.translatableWithFallback("exile_core.ledger.frames.retrofit",
                        "Build the machine first. Aim at its controller to fit the rails.");
                return new Family(name, use, first.act(), sizes, mirrors);
            }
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
        modular.clear();
        for (FrameGuide row : rows) {
            if (FrameDrawings.modular(row.id())) {
                modular.put(FrameDrawings.original(row.id()), row);
                continue;
            }
            String group=row.id().getNamespace() + ":" + row.family() + (RetrofitPlans.post(row.id()) ? "/service" : "");
            groups.computeIfAbsent(group,key -> new ArrayList<>()).add(row);
        }
        families = groups.values().stream().map(Family::of)
                .sorted(Comparator.<Family, Boolean>comparing(f -> !custom(f.sizes.getFirst()))
                        .thenComparing(Comparator.comparingInt(Family::act).reversed())
                        .thenComparing(f -> f.name.getString())).toList();
        search.reread();
        selected = null;
        diagram = null;
        if (bookmark == null) return;
        var target = FrameDrawings.original(bookmark);
        for (Family f : families) for (FrameGuide size : f.sizes) {
            FrameGuide mirror = f.mirrors.get(size.id());
            if (size.id().equals(target) || mirror != null && mirror.id().equals(target)) {
                var choice = size.id().equals(target) ? size : mirror;
                select(f, drawing(choice, FrameDrawings.modular(bookmark)), savedLayer);
                return;
            }
        }
    }

    private FrameGuide drawing(FrameGuide standard, boolean framed) {
        return framed ? modular.getOrDefault(standard.id(), standard) : standard;
    }

    private void select(Family family, FrameGuide size, int y) {
        yard.close();
        missingPlan = false;
        if (selected != null && family != selected) { route = 0; grade = null; }
        selected = family;
        bookmark = size.id();
        savedLayer = y;
        diagram = null;
        cancelDrag();
        if (custom(size)) size = blueprints.resolve(size.id());
        if (size == null) return;
        diagram = new FrameDiagram(size,null,FittingRoute.of(routes.get(size.id()),route,grade));
        change = FrameChange.of(modular.get(FrameDrawings.original(size.id())));
        model = null;
        if (organizeWhenLoaded) {
            organizeWhenLoaded = false;
            if (custom(size)) folders.show(size);
        }
        savedLayer = layer = Math.clamp(y, 0, size.height() - 1);
    }

    void draw(LedgerCtx c) {
        viewport = null;
        if (askedAct != ActCardClient.current()) {
            askedAct = ActCardClient.current();
            yard.accept(List.of());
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
        boolean filing = unlocked() && blueprints.canFile();
        if (filing && folders.open()) {
            folders.draw(c, personal, () -> search.scroll().home());
            if (diagram != null) detail(c);
            return;
        }
        folders.close();
        if (sharing && diagram != null && unlocked() && blueprints.canShare()) {
            drawRecipients(c, diagram.frame);
            detail(c);
            return;
        }
        sharing = false;
        int top = c.top() + 20;
        if (unlocked()) {
            boolean sheets = blueprints.schematics();
            int tools = sheets ? 4 : 3;
            int slot = filing ? 90 / tools : w() / tools;
            BlueprintInk.CAPTURE.button(c, x, top, slot - 2, false, FrameProjection.waiting() ? null : () -> {
                FrameProjection.clear();
                blueprints.capture();
            });
            BlueprintInk.BENCH.button(c, x + slot, top, slot - 2, false, blueprints.atBench() ? () -> blueprints.draft(null) : null);
            BlueprintInk.PASTE.button(c, x + 2 * slot, top, slot - 2, false, blueprints::paste);
            if (sheets) button(c, x + 3 * slot, top + 1, slot - 2, Component.literal("↓"), "read_sheet", blueprints::readSheet);
            if (filing) folders.filters(c, x + tools * slot + 3, top + 1, w() - tools * slot - 3, () -> search.scroll().home());
            top += 20;
            if (!blueprints.offers().isEmpty()) top = drawOffer(c, x, top, blueprints.offers());
        }
        if (blueprints != null && blueprints.status() != null)
            top = c.wrap(blueprints.status(), x, top, RED_INK) + 3;
        var visible = filing ? families.stream().filter(f -> folders.includes(f.sizes.getFirst())).toList() : families;
        int y = search.draw(c.g(), c.font(), x, top, w(), visible, List.of(), c.hot());
        List<Family> rows = search.kept();
        c.right(Integer.toString(rows.size()), x + w(), c.top() + 2, FADED);
        if (rows.isEmpty()) {
            c.text(tr("frames.empty"), x, y, FADED);
            return;
        }
        int fit = Math.max(1, (c.bottom() - y - 13) / ROW);
        if (requestedFamily != null) {
            // Resolve only against the current server listing, after both machine and personal rows arrive.
            var match = rows.stream().filter(f -> {
                FrameGuide first = f.sizes.getFirst();
                return !custom(first) && requestedFamily.equals(first.id().getNamespace() + ":" + first.family());
            }).findFirst();
            requestedFamily = null;
            if (match.isPresent()) {
                Family family = match.get();
                select(family, family.sizes.getFirst(), 0);
                search.scroll().reveal(rows.indexOf(family), fit);
            } else {
                selected = null;
                diagram = null;
                missingPlan = true;
            }
        }
        if (!missingPlan && (selected == null || !rows.contains(selected))) {
            Family first = rows.getFirst();
            select(first, first.sizes.getFirst(), 0);
        }
        int from = search.scroll().from(rows.size(), fit, x, y, w(), c.bottom() - y);
        for (int i = from; i < Math.min(rows.size(), from + fit); i++, y += ROW) {
            Family f = rows.get(i);
            boolean on = f == selected;
            if (on) c.g().fill(x, y - 2, x + w(), y + ROW - 2, PAPER_SHADE);
            c.text(Component.literal(on ? "▶" : "·"), x + 2, y, on ? RED_INK : FADED);
            FrameGuide first = f.sizes.getFirst();
            boolean tagged = filing && custom(first);
            int labelX = tagged ? 26 : 12;
            c.text(Component.literal(c.font().plainSubstrByWidth(f.name.getString(), w() - (tagged ? 114 : 80))),
                    x + labelX, y, on ? RED_INK : INK);
            if (tagged) {
                BlueprintFolders.row(c, first.id(), x, y, () -> {
                    organizeWhenLoaded = true;
                    select(f, first, on ? layer : 0);
                });
            } else {
                if (f.sizes.size() > 1) c.right("×" + f.sizes.size(), x + w() - 46, y, BRASS_DARK);
                c.right(custom(first) ? "◆" : tr("processes.act", f.act).getString(), x + w() - 3, y, FADED);
            }
            c.hot().add(x + (tagged ? 24 : 0), y - 2, w() - (tagged ? 39 : 0), ROW,
                    () -> {
                        organizeWhenLoaded = false;
                        if (!on) select(f, first, 0);
                    }, List.of(f.name, f.use));
        }
        search.scroll().arrows(c.g(), c.font(), x + 5, c.bottom() - 10, fit, c.hot());
        if (missingPlan) {
            c.wrap(tr("frames.unavailable"), c.rx(), c.top() + 20, RED_INK);
            return;
        }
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
            var info = connection.getPlayerInfo(player.getId());
            boolean offline = info == null;
            var skin = offline ? DefaultPlayerSkin.get(player.getId()) : info.getSkin();
            PlayerFaceRenderer.draw(c.g(), skin.texture(), x + 2, y - 1, 10);
            c.text(Component.literal(player.getName()), x + 17, y, offline ? FADED : INK);
            c.right(offline ? "○" : "●", x + w() - 19, y, offline ? FADED : BRASS_DARK);
            c.right("▶", x + w() - 3, y, BRASS_DARK);
            c.hot().add(x, y - 2, w(), ROW, () -> {
                blueprints.share(frame.id(), player.getId());
                sharing = false;
            }, List.of(tr(offline ? "frames.queue_offer" : "frames.send_offer"), tr(offline ? "frames.queue_offer_tip" : "frames.send_offer_tip", selected.name, player.getName())));
        }
        recipients.scroll().arrows(c.g(), c.font(), x + 5, c.bottom() - 10, fit, c.hot());
    }

    private void detail(LedgerCtx c) {
        FrameGuide f = diagram.frame;
        int x = c.rx(), end = x + w();
        Component heading = c.font().width(selected.name) * 1.25f > w() - 20
                ? Component.literal(c.font().plainSubstrByWidth(selected.name.getString(), (int) ((w() - 20) / 1.25f)))
                : selected.name;
        c.header(heading, x);
        if (!yard.open()) FrameProjection.receipt(c, f);
        int y = c.top() + 20;
        var original = FrameDrawings.original(f.id());
        boolean framed = FrameDrawings.modular(f.id());
        var service = custom(f) ? null : yard.match(f);
        if (service != null) {
            BlueprintInk.YARD.button(c,end-18,y,18,yard.open(),() -> {
                cancelDrag();
                yard.toggle(f,service);
            });
            if (yard.open()) {
                yard.draw(c,y);
                return;
            }
        }
        if (!custom(f)) {
            var use = Component.translatableWithFallback(original.getNamespace() + ".multiblock.use." + original.getPath(),
                    selected.use.getString());
            if (service == null) y = c.wrap(use, x, y, INK) + 4;
            else y = Math.max(y+18,LedgerInk.wrap(c.g(),c.font(),use,x,y,w()-22,INK)+4);
        }
        var match = FrameVariantSelection.find(selected.sizes, selected.mirrors, f, row -> FrameDrawings.original(row.id()));
        if (match == null) {
            // A library refresh may have removed the row while its diagram was open.
            selected = null;
            diagram = null;
            model = null;
            cancelDrag();
            return;
        }
        boolean mirrored = match.mirrored();
        int at = match.index();
        FrameGuide base = selected.sizes.get(at), mirror = selected.mirrors.get(base.id());
        int sizeWidth = w() - (mirror == null ? 0 : 27);
        if (change != null) {
            sizeWidth -= 27;
            FrameGuide standard = mirrored ? mirror : base;
            change.button(c, x + sizeWidth + 3, y - 1, framed,
                    () -> select(selected, drawing(standard, !framed), layer));
        }
        Component size = tr("frames.size", f.width(), f.depth(), f.height());
        if (RetrofitPlans.is(f.id())) {
            String direction = RetrofitPlans.facingName(f.id());
            if (direction.equals("down") || direction.equals("up") || selected.sizes.size() > 1)
                size = Component.literal(switch (direction) { case "down" -> "↓ "; case "up" -> "↑ "; default -> "↔ "; }).append(size);
        }
        stepper(c, x, y, sizeWidth, size, at, selected.sizes.size(), i -> {
            FrameGuide choice = selected.sizes.get(i);
            select(selected, drawing(mirrored ? selected.mirrors.getOrDefault(choice.id(), choice) : choice, framed), 0);
        });
        if (mirror != null) BlueprintInk.MIRROR.button(c, end - 24, y - 1, 24, mirrored,
                () -> select(selected, drawing(mirrored ? base : mirror, framed), layer));
        y += 16;
        if (diagram.fittings != null) {
            diagram.fittings.controls(c,y,i -> { route = i; refit(); },i -> {
                grade = com.cybersicilian.exile_core.multiblock.form.PanelGrade.values()[i];
                refit();
            });
            y += 17;
        }
        BlueprintInk.GRID.button(c, x, y, 18, !stock && !isometric, () -> {
            stock = false;
            cancelDrag();
            isometric = false;
        });
        BlueprintInk.ISO.button(c, x + 20, y, 18, !stock && isometric, () -> {
            stock = false;
            isometric = true;
        });
        BlueprintInk.STOCK.button(c, x + 40, y, 18, stock, () -> {
            cancelDrag();
            stock = true;
        });
        int top = y + 18, bottom = c.bottom() - (unlocked() ? 20 : 17);
        if (stock) {
            c.text(tr("frames.stock"), x + 62, y + 4, INK);
            if (unlocked() && blueprints.schematics() && !RetrofitPlans.is(f.id()))
                button(c, end - 58, y + 1, 58, tr("frames.sheet"), "write_sheet",
                        f.complete() ? () -> blueprints.writeSheet(f) : null);
            diagram.materials.draw(c, top, bottom);
        } else if (isometric) {
            if (model == null) model = new FrameIsometric(f);
            viewport = model.camera;
            viewport.layout(x, top, w(), bottom - top);
            cameraTools(c, x, y + 1, f.height());
            model.draw(c, top, bottom);
        } else {
            stepper(c, x + 62, y + 1, w() - 62, tr("frames.layer", layer + 1, f.height()), layer, f.height(),
                    i -> savedLayer = layer = i);
            diagram.draw(c, layer, top, bottom);
        }
        actions(c, f);
    }

    private void cameraTools(LedgerCtx c, int x, int y, int layers) {
        var camera = viewport;
        int end = x + w(), left = camera.trackLeft(), right = camera.trackRight();
        button(c, x + 61, y, 19, Component.literal("◀"), "turn_left", () -> camera.rotate(-90));
        button(c, x + 82, y, 19, Component.literal("▶"), "turn_right", () -> camera.rotate(90));
        button(c, left - 21, y, 19, Component.literal("▼"), "peel", camera.visible() > 1 ? () -> camera.step(-1) : null);
        button(c, right + 3, y, 19, Component.literal("▲"), "restore", camera.visible() < layers ? () -> camera.step(1) : null);
        String label = (model.simplified() ? "≈ " : "") + camera.visible() + " / " + layers;
        c.text(Component.literal(label), (left + right - c.font().width(label)) / 2, y, INK);
        c.g().fill(left, y + 10, right + 1, y + 12, PAPER_EDGE);
        c.g().fill(left, y + 10, camera.thumb() + 1, y + 12, BRASS_DARK);
        c.g().fill(camera.thumb() - 1, y + 9, camera.thumb() + 2, y + 13, RED_INK);
        if (!camera.dragging()) c.hot().add(left, y, right - left + 1, 13, null,
                List.of(tr(model.simplified() ? "frames.overview" : "frames.isometric"), tr("frames.scrub")));
        button(c, end - 44, y, 44, Component.literal("⌂ " + Math.round(camera.zoom() * 100) + "%"), "reset_view", camera::reset);
    }

    BlueprintCamera viewport() { return viewport; }

    void cancelDrag() {
        if (viewport != null) viewport.cancel();
        viewport = null;
    }

    private void actions(LedgerCtx c, FrameGuide f) {
        int x = c.rx(), y = c.bottom() - 15;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (FrameProjection.waiting()) {
            c.text(tr("frames.sending"), x, y, BRASS_DARK);
            return;
        }
        boolean active = FrameProjection.active(), tools = unlocked();
        boolean share = tools && blueprints.canShare();
        boolean edit = tools && custom(f), organize = edit && blueprints.canFile();
        boolean export = tools && !RetrofitPlans.is(f.id());
        int count = 1 + (active ? 1 : 0) + (tools ? 1 : 0) + (export ? 1 : 0) + (edit ? 1 : 0) + (organize ? 1 : 0) + (share ? 1 : 0);
        int slot = w() / count;
        var original = FrameDrawings.original(f.id());
        Component hint = custom(f) || RetrofitPlans.is(f.id()) ? selected.use : Component.translatableWithFallback(
                original.getNamespace() + ".multiblock.finish." + original.getPath(),
                tr(f.formed() ? "frames.strike" : "frames.controller").getString());
        c.hot().add(x, c.top(), w() - 24, 16, null, List.of(selected.name, hint));
        if (organize) {
            BlueprintInk.FOLDER.button(c, x, y, slot - 2, folders.open(), () -> {
                sharing = false;
                if (folders.open()) folders.close();
                else folders.show(f);
            });
            x += slot;
        }
        if (edit) {
            BlueprintInk.EDIT.button(c, x, y, slot - 2, false, blueprints.atBench() ? () -> blueprints.draft(f.id()) : null);
            x += slot;
        }
        if (export) {
            BlueprintInk.EXPORT.button(c, x, y, slot - 2, false, f.complete() ? () -> blueprints.export(f, selected.name) : null);
            x += slot;
        }
        if (share) {
            BlueprintInk.SHARE.button(c, x, y, slot - 2, sharing, () -> {
                folders.close();
                sharing = !sharing;
                if (sharing) {
                    recipients.reread();
                    blueprints.requestRecipients();
                }
            });
            x += slot;
        }
        BlueprintInk.HOLOGRAM.button(c, x, y, slot - 2, false, () -> FrameProjection.begin(diagram));
        x += slot;
        if (active) {
            button(c, x, y + 1, slot - 2, Component.literal("×"), "clear", FrameProjection::clear);
            x += slot;
        }
        if (tools) {
            boolean pinned = FrameProjection.pinned(f);
            if (!f.complete()) button(c, x, y + 1, slot - 2, Component.literal("!"), "missing", null);
            else (pinned ? BlueprintInk.PIN : BlueprintInk.DRONES).button(c, x, y, slot - 2, false, () -> FrameProjection.build(diagram));
        }
    }

    boolean scroll(double x, double y, double delta, boolean shift) {
        if (diagram == null || delta == 0) return false;
        if (yard.open()) return yard.scroll(delta,shift);
        if (stock) return diagram.materials.scroll.scrolled(x, y, delta);
        if (isometric) {
            if (viewport != null) viewport.scroll(x, y, delta, shift);
            return true; // Never turn the page while zooming across the edge.
        }
        savedLayer = layer = Math.clamp(layer - (int) Math.signum(delta), 0, diagram.frame.height() - 1);
        return true;
    }

    static void stepper(LedgerCtx c, int x, int y, int width, Component text, int at, int count,
                                java.util.function.IntConsumer pick) {
        if (count > 1) {
            button(c, x, y, 19, Component.literal("◀"), "previous", at > 0 ? () -> pick.accept(at - 1) : null);
            button(c, x + width - 19, y, 19, Component.literal("▶"), "next", at + 1 < count ? () -> pick.accept(at + 1) : null);
        }
        int gap = count > 1 ? 20 : 0;
        fitted(c,x+gap,y,Math.max(1,width-2*gap),text,INK);
    }

    static void button(LedgerCtx c, int x, int y, int width, Component label, String tip, Runnable click) {
        boolean hover = c.mouseX() >= x && c.mouseX() < x + width && c.mouseY() >= y && c.mouseY() < y + 13;
        c.g().fill(x, y, x + width, y + 13, hover && click != null ? PAPER_EDGE : PAPER_SHADE);
        LedgerInk.outline(c.g(), x, y, width, 13, click == null ? PAPER_EDGE : BRASS_DARK);
        c.text(label, x + (width - c.font().width(label)) / 2, y + 3, click == null ? FADED : INK);
        var lines = List.of(tr("frames." + tip));
        c.hot().add(x, y, width, 13, click, lines);
    }

    static void fitted(LedgerCtx c,int x,int y,int width,Component value,int ink) {
        int pixels = Math.max(1,c.font().width(value));
        float k = Math.min(1f,width/(float)pixels);
        c.g().pose().pushPose();
        c.g().pose().translate(x+(width-pixels*k)/2,y+2+(1-k)*4,0);
        c.g().pose().scale(k,k,1);
        c.text(value,0,0,ink);
        c.g().pose().popPose();
    }
}
