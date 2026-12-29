package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_core.company.client.CompanyClient;
import com.cybersicilian.exile_core.map.MapLayers;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasContents;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasFinder;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasItem;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPin;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasView;
import com.cybersicilian.exile_wilderness.world.atlas.PartySignals;
import com.cybersicilian.exile_wilderness.world.gazetteer.Gazetteer;
import com.cybersicilian.exile_wilderness.world.gazetteer.RegionReport;
import com.cybersicilian.exile_wilderness.world.places.PlaceSync;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The atlas, opened: a book lying open on a two-page spread, with every map it holds for this dimension laid edge to
 * edge across both pages as one plate. The plate has an atlas's furniture: a graduated neatline (alternate ink and
 * paper every 64 blocks, so it slides as you pan), a compass rose, a scale bar, and a title cartouche with the atlas's
 * name (rename it at an anvil), the region you stand in and what it holds. Place names are lettered at a fixed size,
 * whatever the zoom. Ground no map covers is bare page.
 *
 * Drag to pan, scroll to zoom about the cursor, Space to find yourself; the inventory key or Escape closes it. The
 * server sends every map of a held atlas (see {@code AtlasTicker}), so far sheets fill in a moment after opening.
 *
 * The places lettered on the sheets are listed beside the plate ({@link LandmarkList}, #1814), away while an entry is open.
 * Other systems' layers lie over the sheets ({@link AtlasLayers}: air, charted nests, MineTorio's tags and panels), and
 * a right-click is theirs to take as an order (a spidertron sent there, #2105).
 *
 * The paper is {@link AtlasPaper}: boards, leaves, grain and the fold's shadow, laid over the maps as well.
 *
 * Click a charted region and the plate folds onto the left page while the right page shows the region's gazetteer
 * entry ({@link GazetteerPage}, #1452); click another region to turn to its entry, or click the entry to lay the plate back across both.
 */
public final class AtlasScreen extends Screen {
    /** GUI pixels per block; powers of two keep the map's pixels square and crisp. */
    private static final float[] ZOOMS = {0.0625f, 0.125f, 0.25f, 0.5f, 1, 2, 4};
    private static final int START_ZOOM = 3;
    /** Blocks per segment of the graduated neatline, at the start; doubled or halved to stay 8 to 64 pixels long. */
    private static final int GRADUATION = 64;

    static final int PAGE = 0xFFE9DDBA;
    static final int INK = 0xFF2A1A0C;
    static final int RED_INK = 0xFFA8322A;
    static final int FADED_INK = 0xFF6A5638;
    /** A press that moves less than this many pixels before release is a click, not a drag. */
    private static final double CLICK_SLOP = 3;
    /** How long to wait for an entry before a new click may ask again, in milliseconds. */
    private static final long ASK_TIMEOUT = 5000;

    /** The hand the atlas was used from, or null for the one carried ({@link AtlasFinder}), opened by {@link AtlasKey}. */
    private final InteractionHand hand;
    private int zoom = START_ZOOM;
    private Component notice;
    private long noticeUntil;
    private int cursorX, cursorY;
    /** The block at the centre of the plate. */
    private double cx;
    private double cz;
    /** Whether the right page shows a gazetteer entry, and when it was last asked for (0 once answered). */
    private boolean entry;
    private long askedAt;
    private double pressX;
    private double pressY;
    private GazetteerPage page;
    private LandmarkList landmarks;
    /** Whether the press now held began on the landmarks, so dragging it doesn't pan the plate. */
    private boolean onList;
    private AtlasBinding binding;
    private boolean bound; // the last press bound a map: its release is not a click on the plate

    private AtlasScreen(InteractionHand hand, double x, double z) {
        super(Component.translatable("item.exile_wilderness.atlas"));
        this.hand = hand;
        this.cx = x;
        this.cz = z;
    }

    /** Opens the atlas in this hand (null: the one carried), centred on you. Called on the client only. */
    public static void open(InteractionHand hand) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.setScreen(new AtlasScreen(hand, mc.player.getX(), mc.player.getZ()));
        }
    }

    private ItemStack atlas() {
        LocalPlayer p = minecraft == null ? null : minecraft.player;
        ItemStack s = p == null ? ItemStack.EMPTY : hand == null ? AtlasFinder.find(p) : p.getItemInHand(hand);
        return s.getItem() instanceof AtlasItem ? s : ItemStack.EMPTY;
    }

    @Override
    public void tick() {
        if (atlas().isEmpty()) {
            onClose(); // put down or dropped
        }
    }

    @Override
    protected void init() {
        page = new GazetteerPage(font);
        binding = new AtlasBinding(font);
        if (landmarks == null) landmarks = new LandmarkList(font, at -> {
            cx = at.x() + 0.5;
            cz = at.z() + 0.5;
        });
    }

    @Override
    public void onClose() {
        RegionReport.clear();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- layout ----

    /** The open book's outer edge: x0, y0, x1, y1. */
    private int[] book() {
        int w = Math.min(width - 24, 460) & ~1;
        int h = Math.min(height - 30, 290);
        int x0 = (width - w) / 2;
        int y0 = (height - h) / 2 - 4;
        return new int[] {x0, y0, x0 + w, y0 + h};
    }

    /** The plate (the map's frame) inside the pages: both of them, or the left alone while an entry is open. */
    private int[] plate() {
        int[] b = book();
        int right = listing() ? listBox()[0] - 12 : b[2] - 14;
        return new int[] {b[0] + 14, b[1] + 13, entry ? (b[0] + b[2]) / 2 - 10 : right, b[3] - 15};
    }

    private boolean listing() {
        return !entry && !landmarks.isEmpty();
    }

    /** The landmarks' column, down the right page's outer edge. */
    private int[] listBox() {
        int[] b = book();
        return new int[] {b[2] - 14 - LandmarkList.WIDTH, b[1] + 14, b[2] - 14, b[3] - 14};
    }

    /** The right page's writing area, for the gazetteer entry. */
    private int[] entryBox() {
        int[] b = book();
        return new int[] {(b[0] + b[2]) / 2 + 12, b[1] + 14, b[2] - 14, b[3] - 14};
    }

    private float ppb() {
        return ZOOMS[zoom];
    }

    // ---- drawing ----

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        cursorX = mouseX;
        cursorY = mouseY;
        ItemStack atlas = atlas();
        if (atlas.isEmpty() || minecraft == null || minecraft.player == null || minecraft.level == null) {
            return;
        }
        int[] b = book();
        AtlasPaper.book(g, b);
        AtlasContents contents = AtlasItem.contents(atlas);
        String dim = minecraft.level.dimension().location().toString();
        List<AtlasContents.Sheet> sheets = new ArrayList<>();
        for (AtlasContents.Sheet s : contents.maps()) {
            if (s.dimension().equals(dim)) {
                sheets.add(s);
            }
        }
        landmarks.read(minecraft.level, sheets, AtlasPin.read(atlas));
        int[] p = plate();
        if (listing()) {
            landmarks.draw(g, listBox(), mouseX, mouseY);
        }
        g.enableScissor(p[0], p[1], p[2], p[3]);
        drawSheets(g, p, sheets);
        g.disableScissor();
        AtlasPaper.age(g, b); // the paper's grain and wear, and the fold's shadow, over the pages and the maps on them
        g.enableScissor(p[0], p[1], p[2], p[3]);
        AtlasGraticule.draw(g, font, minecraft.level.dimension().location(), p, cx, cz, ppb()); // the sextant's lines (#1790)
        MapLayers.Mark mark = AtlasLayers.plate(g, view(p), p, cx, cz, ppb(), mouseX, mouseY); // air, nests, tags (#2105)
        var photo = AtlasNames.draw(g, minecraft.level, p, sheets, cx, cz, ppb(), mouseX, mouseY); // fixed size, none over another
        List<Component> tips = AtlasSymbols.draw(g, new AtlasView(p, cx, cz, ppb()), minecraft.player,
                atlas, mouseX, mouseY, false, partialTick);
        if (listing()) {
            landmarks.highlight(g, p, cx, cz, ppb());
        }
        g.disableScissor();
        if (entry) {
            RegionReport r = RegionReport.latest();
            if (r != null) {
                askedAt = 0;
            }
            page.draw(g, entryBox(), r);
        }
        drawNeatline(g, p);
        if (mouseX >= p[0] && mouseX < p[2] && mouseY >= p[1] && mouseY < p[3]) { // the theodolite's reading (#1790)
            SurveyReadingLayer.drawReading(g, font, p, SurveyReadingLayer.reading(minecraft.level.dimension(),
                    cx + (mouseX - (p[0] + p[2]) / 2.0) / ppb(), cz + (mouseY - (p[1] + p[3]) / 2.0) / ppb()));
        }
        AtlasFurniture.rose(g, font, p[2] - 20, p[1] + 22);
        AtlasFurniture.scaleBar(g, font, p, ppb());
        drawCartouche(g, p, atlas, contents, sheets.size());
        ItemStack loose = ItemStack.EMPTY;
        if (minecraft != null && minecraft.player != null) {
            binding.refresh(minecraft.player.getInventory(), contents);
            loose = binding.draw(g, p, mouseX, mouseY);
        }
        if (sheets.isEmpty()) {
            centred(g, Component.translatable("screen.exile_wilderness.atlas.empty"), (p[0] + p[2]) / 2, (p[1] + p[3]) / 2 - 4, FADED_INK);
        }
        Component hint = notice != null && System.currentTimeMillis() < noticeUntil ? notice
                : AtlasSymbols.text(AtlasPinScreen.unlocked() ? "controls" : "controls_locked");
        g.drawCenteredString(font, hint, width / 2, b[3] + 6, 0xFFFFE6A8);
        if (listing() && photo == null) photo = landmarks.photoTarget();
        AtlasPhotos.draw(g, p, photo, mouseX);
        if (listing()) landmarks.tooltip(g, mouseX, mouseY);
        if (!loose.isEmpty()) {
            g.renderTooltip(font, loose, mouseX, mouseY);
        } else if (!tips.isEmpty()) {
            if (mark != null) tips.add(mark.label());
            g.renderComponentTooltip(font, tips, mouseX, mouseY);
        } else if (mark != null) {
            g.renderTooltip(font, mark.label(), mouseX, mouseY);
        } else if (Math.abs(mouseX - (p[2] - 20)) < 14 && Math.abs(mouseY - (p[1] + 22)) < 14) {
            g.renderTooltip(font, AtlasSymbols.text("hint"), mouseX, mouseY);
        }
    }

    /** The ground the plate shows, for the layers. */
    private MapLayers.View view(int[] p) {
        return AtlasLayers.view(minecraft.level.dimension(), cx, cz, p[2] - p[0], p[3] - p[1], ppb(), true);
    }

    /** Every sheet, coarse scales first so finer maps lie on top. Unexplored ground is see-through to the page. */
    private void drawSheets(GuiGraphics g, int[] p, List<AtlasContents.Sheet> sheets) {
        List<AtlasContents.Sheet> order = new ArrayList<>(sheets);
        order.sort(Comparator.comparingInt(AtlasContents.Sheet::scale).reversed());
        float ppb = ppb();
        float midX = (p[0] + p[2]) / 2f;
        float midY = (p[1] + p[3]) / 2f;
        MapLabels.bare = true; // the names and their icons are AtlasNames', at a fixed size
        try {
            for (AtlasContents.Sheet s : order) {
                float left = midX + (float) ((s.x() - s.half() - cx) * ppb);
                float top = midY + (float) ((s.z() - s.half() - cz) * ppb);
                float size = s.half() * 2 * ppb;
                if (left > p[2] || top > p[3] || left + size < p[0] || top + size < p[1]) {
                    continue;
                }
                MapItemSavedData data = minecraft.level.getMapData(new MapId(s.id()));
                if (data == null) {
                    continue; // not sent yet
                }
                PoseStack pose = g.pose();
                pose.pushPose();
                pose.translate(left, top, 1);
                float k = ppb * (1 << s.scale());
                pose.scale(k, k, 1);
                minecraft.gameRenderer.getMapRenderer().render(pose, g.bufferSource(), new MapId(s.id()), data, false,
                        LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
            g.flush();
        } finally {
            MapLabels.bare = false;
        }
    }

    /** A graduated neatline: inked rules with alternate ink and paper between them, one segment per 64 blocks. */
    private void drawNeatline(GuiGraphics g, int[] p) {
        int x0 = p[0] - 4;
        int y0 = p[1] - 4;
        int x1 = p[2] + 4;
        int y1 = p[3] + 4;
        float ppb = ppb();
        float midX = (p[0] + p[2]) / 2f;
        float midY = (p[1] + p[3]) / 2f;
        int grad = GRADUATION; // zoomed far out 64 blocks is a pixel or two, a flicker; zoomed in, one segment spans the plate
        while (grad * ppb < 8) {
            grad *= 2;
        }
        while (grad > 16 && grad * ppb > 64) {
            grad /= 2;
        }
        for (int x = p[0]; x < p[2]; x++) {
            if (Math.floorMod((long) Math.floor((cx + (x - midX) / ppb) / grad), 2) == 0) {
                g.fill(x, y0 + 1, x + 1, y0 + 3, INK);
                g.fill(x, y1 - 3, x + 1, y1 - 1, INK);
            }
        }
        for (int y = p[1]; y < p[3]; y++) {
            if (Math.floorMod((long) Math.floor((cz + (y - midY) / ppb) / grad), 2) == 0) {
                g.fill(x0 + 1, y, x0 + 3, y + 1, INK);
                g.fill(x1 - 3, y, x1 - 1, y + 1, INK);
            }
        }
        g.renderOutline(x0, y0, x1 - x0, y1 - y0, INK);
        g.renderOutline(p[0] - 1, p[1] - 1, p[2] - p[0] + 2, p[3] - p[1] + 2, INK);
        g.renderOutline(x0 - 2, y0 - 2, x1 - x0 + 4, y1 - y0 + 4, FADED_INK);
    }

    /** The title cartouche: the atlas's name, where you are, and what it holds. */
    private void drawCartouche(GuiGraphics g, int[] p, ItemStack atlas, AtlasContents contents, int here) {
        Component name = atlas.getHoverName();
        String region = PlaceSync.current().region();
        Component held = Component.translatable("screen.exile_wilderness.atlas.held", here, contents.maps().size());
        int w = Math.max(font.width(name) + 16, Math.max(Math.round(font.width(held) * 0.75f), Math.round(font.width(region) * 0.75f)) + 16);
        int h = region.isEmpty() ? 26 : 33;
        int x0 = p[0] + 8;
        int y0 = p[3] - 8 - h;
        g.fill(x0, y0, x0 + w, y0 + h, 0xF0E9DDBA);
        g.renderOutline(x0, y0, w, h, INK);
        g.renderOutline(x0 + 2, y0 + 2, w - 4, h - 4, FADED_INK);
        g.drawString(font, name, x0 + (w - font.width(name)) / 2, y0 + 5, INK, false);
        int y = y0 + 16;
        if (!region.isEmpty()) {
            scaled(g, Component.literal(region).getString(), x0 + w / 2, y, FADED_INK, 0.75f, true);
            y += 7;
        }
        scaled(g, held.getString(), x0 + w / 2, y, FADED_INK, 0.75f, false);
    }

    private void scaled(GuiGraphics g, String s, int centreX, int y, int colour, float scale, boolean italic) {
        Component c = italic ? Component.literal(s).withStyle(net.minecraft.ChatFormatting.ITALIC) : Component.literal(s);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(centreX - font.width(c) * scale / 2f, y, 0);
        pose.scale(scale, scale, 1);
        g.drawString(font, c, 0, 0, colour, false);
        pose.popPose();
    }

    private void centred(GuiGraphics g, Component c, int x, int y, int colour) {
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(c, 220);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), x - font.width(lines.get(i)) / 2, y + i * 10, colour, false);
        }
    }

    // ---- input ----

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        pressX = mouseX;
        pressY = mouseY;
        onList = listing() && mouseX >= listBox()[0] - 6;
        bound = button == 0 && binding.clicked(mouseX, mouseY);
        if (bound) {
            return true;
        }
        if (listing() && button == 0 && landmarks.clicked(mouseX, mouseY)) { // off the list, only lets the search go
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (bound) {
            bound = false;
            return true;
        }
        int[] at = plate();
        if (button == 2 && !onList && Math.abs(mouseX - pressX) <= CLICK_SLOP && Math.abs(mouseY - pressY) <= CLICK_SLOP) {
            ping(mouseX, mouseY);
            return true;
        }
        if (button == 1 && !onList && minecraft != null && minecraft.level != null && mouseX >= at[0] && mouseX <= at[2] && mouseY >= at[1] && mouseY <= at[3]
                && MapLayers.order(view(at), Mth.floor(cx + (mouseX - (at[0] + at[2]) / 2.0) / ppb()), Mth.floor(cz + (mouseY - (at[1] + at[3]) / 2.0) / ppb()), hasShiftDown())) {
            return true; // a spidertron sent, say (#2105)
        }
        if (onList || button != 0 || Math.abs(mouseX - pressX) > CLICK_SLOP || Math.abs(mouseY - pressY) > CLICK_SLOP) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        int[] e = entryBox();
        if (entry && mouseX >= e[0] - 8 && mouseX <= e[2] && mouseY >= e[1] && mouseY <= e[3]) {
            close();
            return true;
        }
        int[] p = plate();
        if (mouseX < p[0] || mouseX >= p[2] || mouseY < p[1] || mouseY >= p[3]) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        if (hasShiftDown() && minecraft != null && minecraft.level != null) {
            editPin(new AtlasView(p, cx, cz, ppb()), mouseX, mouseY);
            return true;
        }
        if (minecraft != null && minecraft.level != null) {
            var point = PartyInk.edgePing(new AtlasView(p, cx, cz, ppb()),
                    minecraft.level.dimension().location().toString(), minecraft.level.getGameTime(), mouseX, mouseY);
            if (point != null) {
                cx = point.x() + 0.5;
                cz = point.z() + 0.5;
                return true;
            }
        }
        if (askedAt != 0 && System.currentTimeMillis() - askedAt < ASK_TIMEOUT) {
            return true; // still surveying the last one
        }
        int bx = Mth.floor(cx + (mouseX - (p[0] + p[2]) / 2.0) / ppb());
        int bz = Mth.floor(cz + (mouseY - (p[1] + p[3]) / 2.0) / ppb());
        if (minecraft != null && minecraft.level != null && AtlasPin.charted(minecraft.level, AtlasItem.contents(atlas()), bx, bz)) {
            double keepX = cx + (mouseX - (p[0] + p[2]) / 2.0) / ppb(); // the clicked point stays under the cursor
            entry = true;
            int[] q = plate();
            cx = keepX - (mouseX - (q[0] + q[2]) / 2.0) / ppb();
            RegionReport.clear();
            askedAt = System.currentTimeMillis();
            PacketDistributor.sendToServer(new Gazetteer.Ask(bx, bz));
        }
        return true;
    }

    /** Lays the plate back across both pages, keeping the map's middle where it was on screen. */
    private void close() {
        int[] p = plate();
        double left = cx - ((p[0] + p[2]) / 2.0 - p[0]) / ppb();
        entry = false;
        int[] q = plate();
        cx = left + ((q[0] + q[2]) / 2.0 - q[0]) / ppb();
        RegionReport.clear();
        askedAt = 0;
    }

    private void ping(double mx, double my) {
        int[] p = plate();
        if (minecraft == null || minecraft.level == null || mx < p[0] || mx >= p[2] || my < p[1] || my >= p[3]) return;
        var view = new AtlasView(p, cx, cz, ppb());
        var party = PartyInk.party();
        int x = view.blockX(mx), z = view.blockZ(my);
        if (party.equals(PartySignals.NONE)) notice = AtlasSymbols.text("party_needed");
        else if (!AtlasPin.charted(minecraft.level, AtlasItem.contents(atlas()), x, z)) notice = AtlasSymbols.text("uncharted");
        else {
            var point = new AtlasPin(minecraft.level.dimension().location().toString(), x, z, "");
            PacketDistributor.sendToServer(AtlasPin.Edit.from(hand, point, "", AtlasPin.Action.PING, party));
            notice = null;
            return;
        }
        noticeUntil = System.currentTimeMillis() + 3000;
    }

    private void editPin(AtlasView view, double mx, double my) {
        var level = minecraft.level;
        String dim = level.dimension().location().toString();
        ItemStack book = atlas();
        List<AtlasPin> pins = AtlasPin.read(book);
        AtlasPin pin = view.hit(pins, dim, mx, my);
        int x = view.blockX(mx), z = view.blockZ(my);
        var shared = PartyInk.own(view, dim, mx, my);
        if (shared != null && (pin == null || !AtlasPinScreen.unlocked())) {
            PacketDistributor.sendToServer(AtlasPin.Edit.from(hand, shared.pin(), "", AtlasPin.Action.WITHDRAW, PartyInk.party()));
            return;
        }
        if (!AtlasPinScreen.unlocked()) {
            notice = AtlasSymbols.text("locked");
        } else if (pin == null && pins.size() >= AtlasPin.LIMIT) {
            notice = AtlasSymbols.text("full", AtlasPin.LIMIT);
        } else if (pin == null && !AtlasPin.charted(level, AtlasItem.contents(book), x, z)) {
            notice = AtlasSymbols.text("uncharted");
        } else {
            notice = null;
            minecraft.setScreen(new AtlasPinScreen(this, hand, pin == null ? new AtlasPin(dim, x, z, "") : pin,
                    shared != null && shared.pin().equals(pin)));
            return;
        }
        noticeUntil = System.currentTimeMillis() + 3000;
    }

    private void fitParty(LocalPlayer player) {
        double left = player.getX(), right = left, top = player.getZ(), bottom = top;
        for (var member : CompanyClient.marks()) {
            if (member.flare()) continue;
            left = Math.min(left, member.x());
            right = Math.max(right, member.x());
            top = Math.min(top, member.z());
            bottom = Math.max(bottom, member.z());
        }
        cx = (left + right) / 2;
        cz = (top + bottom) / 2;
        zoom = Math.min(START_ZOOM, AtlasView.fit(plate(), right - left, bottom - top, ZOOMS));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!onList) {
            cx -= dragX / ppb();
            cz -= dragY / ppb();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (listing() && landmarks.scrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        int next = Mth.clamp(zoom + (scrollY > 0 ? 1 : scrollY < 0 ? -1 : 0), 0, ZOOMS.length - 1);
        if (next != zoom) {
            int[] p = plate();
            double dx = mouseX - (p[0] + p[2]) / 2.0;
            double dy = mouseY - (p[1] + p[3]) / 2.0;
            double bx = cx + dx / ppb(); // keep the block under the cursor where it is
            double bz = cz + dy / ppb();
            zoom = next;
            cx = bx - dx / ppb();
            cz = bz - dy / ppb();
        }
        return true;
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        return listing() && landmarks.charTyped(ch, modifiers) || super.charTyped(ch, modifiers);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (listing() && landmarks.keyPressed(key, scan, modifiers)) {
            return true;
        }
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_P) {
            ping(cursorX, cursorY);
            return true;
        }
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_F && minecraft != null && minecraft.player != null) {
            fitParty(minecraft.player);
            return true;
        }
        if (key == InputConstants.KEY_SPACE && minecraft != null && minecraft.player != null) {
            cx = minecraft.player.getX();
            cz = minecraft.player.getZ();
            return true;
        }
        if (minecraft != null && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
