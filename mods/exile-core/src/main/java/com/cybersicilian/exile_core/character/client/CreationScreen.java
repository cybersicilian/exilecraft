package com.cybersicilian.exile_core.character.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile.rules.Naming;
import com.cybersicilian.exile.rules.character.Folk;
import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.character.CharacterNet.Line;
import com.cybersicilian.exile_core.client.perf.CoversWorld;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The sleeper's file (docs/characters.md, The creation sheet), laid out as a party-RPG character creator: page tabs
 * across the top (Species, Class, Background, Traits, Look, Clothes; the Class page is the data's backgrounds, the
 * Background page its origins, the life before the pod), the page's choices on the left (the Traits page's a
 * {@link TraitTable} of icons), the sleeper itself in the middle
 * on its pod's plinth (drag to turn), and its character sheet on the right (icons and names; hovering any entry
 * writes it out in a tooltip),
 * with the name. Everything starts filled in, so Wake works from any page; Next walks the pages in order, and Roll all
 * draws a whole sleeper at random.
 */
final class CreationScreen extends Screen implements CoversWorld {
    static final int LEATHER_DARK = 0xFF1E120A;
    private static final int MARGIN = 20, GUTTER = 10, TAB_H = 16;
    /** A hover tooltip's inks, light enough for its dark card, and how wide it folds. */
    private static final int TIP_GOLD = 0xFFE8C068, TIP_RED = 0xFFE87A66, TIP_FADED = 0xFFA89A84, TIP_W = 190;

    private enum Page {
        SPECIES("species"), CLASS("class"), ORIGIN("background"), TRAITS("traits"), LOOK("look"), CLOTHES("clothes");
        final String key;

        Page(String key) { this.key = key; }

        Component label() { return Component.translatable("exile_core.creation." + key); }
    }

    private final Draft draft;
    private final Figure figure = new Figure();
    private final SheetPanel sheet;
    private final TraitTable traits;
    private final LookPage look;
    private final ClothesPage clothes;
    private Page page = Page.SPECIES;
    private final List<PaperList> lists = new ArrayList<>();
    private EditBox name;
    private Button wake, next;
    private Checkbox pattern;
    /** The entry under the mouse, written out in a tooltip: kind and id ("species:human"), or null. */
    private String focus;
    private boolean turning;
    /** The species whose homes the Home list shows. */
    private String homesFor = "";
    // Laid out by init: the tab strip, the three columns, and the top and bottom of the columns.
    private int tabsX, tabsY, top, bottom, leftX, leftW, midX0, midX1, rightX, rightW;

    CreationScreen(CharacterNet.CreationView view) {
        super(Component.translatable(view.first() ? "exile_core.creation.title_first" : "exile_core.creation.title"));
        draft = new Draft(view);
        sheet = new SheetPanel(draft, () -> turnTo(Page.TRAITS));
        traits = new TraitTable(draft);
        look = new LookPage(draft);
        clothes = new ClothesPage(draft);
    }

    @Override
    protected void init() {
        int titleW = (int) (font.width(title) * 1.25f);
        int tabsW = 0;
        for (Page p : Page.values()) tabsW += font.width(p.label()) + 18;
        boolean oneRow = MARGIN + titleW + 16 + tabsW <= width - MARGIN;
        tabsX = oneRow ? MARGIN + titleW + 16 : MARGIN;
        tabsY = oneRow ? 14 : 30;
        top = tabsY + TAB_H + 10;
        bottom = height - 48;   // room under the columns for what stops Wake
        int inner = width - MARGIN * 2;
        leftX = MARGIN;
        leftW = Mth.clamp(inner * 32 / 100, 120, 210);
        rightW = Mth.clamp(inner * 30 / 100, 120, 200);
        rightX = width - MARGIN - rightW;
        midX0 = leftX + leftW + GUTTER;
        midX1 = rightX - GUTTER;

        String typed = name == null ? draft.name : name.getValue();
        name = new EditBox(font, rightX, top + 10, rightW - 40, 16, Component.translatable("exile_core.creation.name"));
        name.setMaxLength(Naming.MAX_LENGTH);
        name.setValue(typed);
        name.setResponder(s -> draft.name = s);
        addRenderableWidget(name);
        addRenderableWidget(Button.builder(Component.translatable("exile_core.creation.roll"), b -> {
            draft.rollName();
            name.setValue(draft.name);
        }).bounds(rightX + rightW - 36, top + 8, 36, 20).build());
        sheet.place(rightX, top + 34, rightW - 6, bottom - top - 34);

        int by = height - 30;
        if (!draft.view.first()) addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(MARGIN, by, 70, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("exile_core.creation.roll_all"), b -> {
            draft.rollAll();
            name.setValue(draft.name);
        }).bounds(MARGIN + (draft.view.first() ? 0 : 76), by, 80, 20).build());
        // One pattern (docs/characters.md § One-pattern sleepers): this sleeper's first death is final. The box has no
        // label of its own (a checkbox writes white, unreadable on paper); render writes it in ink beside the box.
        pattern = addRenderableWidget(Checkbox.builder(Component.empty(), font)
                .pos(MARGIN + (draft.view.first() ? 0 : 76) + 86, by + 1).selected(draft.onePattern)
                .onValueChange((box, on) -> draft.onePattern = on)
                .tooltip(Tooltip.create(Component.translatable("exile_core.creation.one_pattern_text"))).build());
        wake = addRenderableWidget(Button.builder(Component.translatable("exile_core.creation.wake"), b -> send())
                .bounds(width - MARGIN - 90, by, 90, 20).build());
        next = addRenderableWidget(Button.builder(Component.translatable("exile_core.creation.next"), b -> turnTo(next(page)))
                .bounds(width - MARGIN - 90 - 6 - 70, by, 70, 20).build());

        lists.clear();
        lists.add(new PaperList(Component.translatable("exile_core.creation.species"),
                draft.view.species().stream().map(s -> new PaperList.Row(s.id(), Component.literal(s.name()), Icon.species(s.id()),
                        speciesMarks(s))).toList(),
                id -> draft.species != null && draft.species.id().equals(id), id -> true, draft::species));
        lists.add(new PaperList(Component.translatable("exile_core.creation.class"), backgroundRows(),
                id -> draft.background != null && draft.background.id().equals(id), id -> true, draft::background)
                .marking(draft::suits));
        lists.add(homeList());
        lists.add(new PaperList(Component.translatable("exile_core.creation.background"), originRows(),
                id -> draft.origin != null && draft.origin.id().equals(id), id -> true, draft::origin));
        int h = bottom - top;
        lists.get(0).place(leftX, top, leftW, h - homeHeight() - 6);
        lists.get(2).place(leftX, bottom - homeHeight(), leftW, homeHeight());
        lists.get(1).place(leftX, top, leftW, h);
        lists.get(3).place(leftX, top, leftW, h);
        traits.place(font, leftX, top, leftW, h);
        for (ChoiceRows c : List.of(look.rows, clothes.rows)) c.place(leftX, top, leftW, h);
        turnTo(page);
    }

    /** The origins, the Background page's lives before the pod, in table order. */
    /** What a species brings, at its row's end: its verb, its price, and the armour places its body refuses. */
    private static List<Icon> speciesMarks(CharacterNet.SpeciesLine s) {
        List<Icon> marks = new ArrayList<>(List.of(Icon.verb(s.id())));
        if (!s.price().isEmpty()) marks.add(Icon.price(s.id()));
        if (!s.bare().isEmpty()) marks.add(Icon.bare(s.bare()));
        return marks;
    }

    private List<PaperList.Row> originRows() {
        return draft.view.origins().stream().map(o -> new PaperList.Row(o.id(), Component.literal(o.name()), Icon.origin(o.id()))).toList();
    }

    /** The backgrounds (the Class page) under their groups' headings, in table order. */
    private List<PaperList.Row> backgroundRows() {
        List<PaperList.Row> rows = new ArrayList<>();
        String group = null;
        for (CharacterNet.BackgroundLine b : draft.view.backgrounds()) {
            if (!b.group().equals(group)) rows.add(PaperList.Row.heading(Component.translatable("exile_core.creation.group." + b.group())));
            group = b.group();
            rows.add(new PaperList.Row(b.id(), Component.literal(b.name()), Icon.background(b.id())));
        }
        return rows;
    }

    private static int homeHeight() { return PaperList.HEAD + Folk.OFFERED * PaperList.ROW; }

    /** The homes offered to the species picked, each by its name and the share of that species there. */
    private PaperList homeList() {
        homesFor = draft.speciesId();
        List<PaperList.Row> rows = draft.homes().isEmpty()
                ? List.of(PaperList.Row.heading(Component.translatable("exile_core.creation.home_none")))
                : draft.homes().stream().map(hl -> new PaperList.Row(hl.key(),
                        Component.literal(hl.name() + "  " + Folk.share(hl.folk(), hl.species()) + "%"), SheetPanel.homeIcon(hl))).toList();
        return new PaperList(Component.translatable("exile_core.creation.home"), rows, key -> key.equals(draft.home), key -> true,
                key -> draft.home = key);
    }

    private static Page next(Page p) { return Page.values()[Math.min(p.ordinal() + 1, Page.values().length - 1)]; }

    private void turnTo(Page p) {
        page = p;
        if (next != null) next.visible = p != next(p);
    }

    /** The lists shown on the current page. */
    private List<PaperList> shown() {
        return switch (page) {
            case SPECIES -> List.of(lists.get(0), lists.get(2));
            case CLASS -> List.of(lists.get(1));
            case ORIGIN -> List.of(lists.get(3));
            case TRAITS, LOOK, CLOTHES -> List.of();
        };
    }

    /** The picture choices shown on the current page, or null. */
    private ChoiceRows choices() {
        return switch (page) {
            case LOOK -> look.rows;
            case CLOTHES -> clothes.rows;
            default -> null;
        };
    }

    private void send() {
        if (draft.problem() != null) return;
        PacketDistributor.sendToServer(new CharacterNet.Create(draft.sheet(), draft.home));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        wake.active = draft.problem() == null;
        if (!name.getValue().equals(draft.name)) name.setValue(draft.name);   // a new species or body re-rolled it
        if (!homesFor.equals(draft.speciesId())) {   // a new species is offered homes of its own
            lists.set(2, homeList());
            lists.get(2).place(leftX, bottom - homeHeight(), leftW, homeHeight());
        }
        g.fill(0, 0, width, height, LEATHER_DARK);
        g.fill(10, 10, width - 10, height - 10, PAPER_EDGE);
        g.fill(11, 11, width - 11, height - 11, PAPER);
        g.pose().pushPose();
        g.pose().translate(MARGIN, 16, 0);
        g.pose().scale(1.25f, 1.25f, 1f);
        g.drawString(font, title, 0, 0, INK, false);
        g.pose().popPose();
        tabs(g, mx, my);

        focus = null;
        for (PaperList c : shown()) {
            c.render(g, font, mx, my);
            if (c.hovered != null) focus = kind(c) + ":" + c.hovered;
        }
        if (page == Page.TRAITS) {
            traits.render(g, font, mx, my);
            if (traits.hovered != null) focus = traits.hovered;
        }
        if (page == Page.LOOK) look.render(g, font, mx, my);
        if (page == Page.CLOTHES) clothes.render(g, font, mx, my);

        int footH = 52, feetY = bottom - footH - 16, cx = (midX0 + midX1) / 2;
        int tall = Math.min((feetY - top - 8) * 7 / 10, (midX1 - midX0) * 3 / 2);   // room over a Human for horns, hats and Torfolk
        float scale = draft.species == null ? 1f : draft.species.scale();
        figure.render(g, draft.look, Draft.kit().build(draft.speciesId(), draft.look), draft.worn(), cx, feetY, tall, scale, mx, my, (Util.getMillis() % 3_600_000L) / 50f);
        String hint = Component.translatable("exile_core.creation.turn").getString();
        g.drawString(font, hint, cx - font.width(hint) / 2, feetY + 5, FADED, false);
        g.fill(midX0, bottom - footH, midX1, bottom - footH + 1, PAPER_EDGE);

        g.drawString(font, Component.translatable("exile_core.creation.name"), rightX, top, FADED, false);
        g.fill(rightX, top + 30, rightX + rightW, top + 31, PAPER_EDGE);
        sheet.render(g, font, mx, my);
        if (sheet.hovered != null) focus = sheet.hovered;
        details(g, midX0, bottom - footH + 4, midX1 - midX0);

        String problem = draft.problem();
        if (problem != null) {
            String why = Component.translatable("exile_core.creation.problem." + problem).getString();
            g.drawString(font, why, wake.getX() + wake.getWidth() - font.width(why), height - 42, RED_INK, false);
        }
        g.drawString(font, Component.translatable("exile_core.creation.one_pattern"), pattern.getX() + pattern.getWidth() + 4,
                pattern.getY() + 5, draft.onePattern ? RED_INK : FADED, false);
        super.render(g, mx, my, pt);
        if (focus != null) tooltip(g, focus, mx, my);
    }

    /** The hovered entry written out at the mouse, folded at {@link #TIP_W}. */
    private void tooltip(GuiGraphics g, String f, int mx, int my) {
        List<Component> lines = new ArrayList<>();
        entry(f, lines);
        List<FormattedCharSequence> out = new ArrayList<>();
        for (Component c : lines) out.addAll(font.split(c, TIP_W));
        if (!out.isEmpty()) g.renderTooltip(font, out, mx, my);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}

    /** The page tabs, ruled like the Ledger's: the open page is paper joined to the sheet, the others shaded. */
    private void tabs(GuiGraphics g, int mx, int my) {
        int x = tabsX;
        for (Page p : Page.values()) {
            int w = font.width(p.label()) + 14;
            boolean open = p == page, over = mx >= x && mx < x + w && my >= tabsY && my < tabsY + TAB_H;
            g.fill(x, tabsY, x + w, tabsY + TAB_H, PAPER_EDGE);
            g.fill(x + 1, tabsY + 1, x + w - 1, tabsY + TAB_H, open ? PAPER : over ? PAPER_SHADE : 0xFFDCCCA4);
            if (open) g.fill(x + 1, tabsY + 1, x + w - 1, tabsY + 3, GOLD);
            g.drawString(font, p.label(), x + 7, tabsY + 5, open ? INK : FADED, false);
            x += w + 4;
        }
        g.fill(MARGIN, tabsY + TAB_H, width - MARGIN, tabsY + TAB_H + 1, PAPER_EDGE);
    }

    private Page tabAt(double mx, double my) {
        if (my < tabsY || my >= tabsY + TAB_H) return null;
        int x = tabsX;
        for (Page p : Page.values()) {
            int w = font.width(p.label()) + 14;
            if (mx >= x && mx < x + w) return p;
            x += w + 4;
        }
        return null;
    }

    private String kind(PaperList c) {
        return switch (lists.indexOf(c)) {
            case 0 -> "species"; case 1 -> "background"; case 3 -> "origin"; default -> "home";
        };
    }

    /** Under the figure: the hovered look choice, or a line on the species or background chosen, or how trait points work. */
    private void details(GuiGraphics g, int x, int y, int w) {
        List<Component> lines = new ArrayList<>();
        if (choices() != null && choices().hovered != null) {
            lines.add(choices().hovered.copy().withStyle(s -> s.withColor(GOLD)));
        } else if (choices() == null && focus == null) {
            if (page == Page.SPECIES && draft.species != null) lines.add(heading(draft.species.name(), draft.species.text(), GOLD));
            if (page == Page.ORIGIN && draft.origin != null) lines.add(heading(draft.origin.name(), draft.origin.text(), GOLD));
            if (page == Page.TRAITS) lines.add(Component.translatable("exile_core.creation.traits_text").withStyle(s -> s.withColor(FADED)));
        }
        for (Component c : lines) {
            for (var seq : font.split(c, w)) {
                g.drawString(font, seq, x, y, INK, false);
                y += 10;
            }
        }
    }

    /** The tongues a species is born to, after the common tongue everyone speaks. */
    private static Component tongues(String species, String culture) {
        List<String> names = new java.util.ArrayList<>();
        names.add(Component.translatable("exile_core.tongue.common").getString());
        com.cybersicilian.exile_core.tongue.Tongues.born(species, culture).forEach(t -> names.add(t.name()));
        return Component.translatable("exile_core.creation.tongues", String.join(", ", names));
    }

    private void entry(String f, List<Component> lines) {
        String kind = f.substring(0, f.indexOf(':')), id = f.substring(f.indexOf(':') + 1);
        switch (kind) {
            case "species" -> draft.view.species().stream().filter(s -> s.id().equals(id)).findFirst().ifPresent(s -> {
                head(lines, s.name(), s.text(), TIP_GOLD);
                lines.add(Component.translatable("exile_core.creation.verb", s.verb(), s.verbText()));
                if (!s.price().isEmpty()) lines.add(Component.translatable("exile_core.creation.price", s.price(), s.priceText()));
                lines.add(tongues(s.id(), s.culture()));   // starting tongues (docs/languages.md § Born to it)
            });
            case "background" -> draft.view.backgrounds().stream().filter(b -> b.id().equals(id)).findFirst().ifPresent(b -> {
                var title = Component.literal(b.name()).withStyle(st -> st.withColor(TIP_GOLD));
                if (draft.suits(b.id())) title.append(Component.literal("  ").append(
                        Component.translatable("exile_core.creation.suits", draft.species.name()).withStyle(st -> st.withColor(TIP_FADED))));
                lines.add(title);
                lines.add(SheetPanel.headStart(b));
                lines.add(Component.translatable("exile_core.creation.kit", b.kit()));
                lines.add(SheetPanel.boon(b));
                lines.add(Component.translatable("exile_core.creation.flaw", draft.flawText(b)));
            });
            case "origin" -> draft.view.origins().stream().filter(o -> o.id().equals(id)).findFirst().ifPresent(o -> {
                head(lines, o.name(), o.text(), TIP_GOLD);
                lines.add(Component.translatable("exile_core.creation.head_start", o.headStart()));
                lines.add(Component.translatable("exile_core.creation.keepsake", o.keepsake()));
            });
            case "home" -> draft.homes().stream().filter(hl -> hl.key().equals(id)).findFirst().ifPresent(hl -> {
                head(lines, hl.name(), SheetPanel.where(hl).getString(), TIP_GOLD);
                lines.add(SheetPanel.folk(draft, hl));
                lines.add(Component.translatable("exile_core.creation.home_text").withStyle(st -> st.withColor(TIP_FADED)));
            });
            case "verb" -> draft.view.species().stream().filter(s -> s.id().equals(id)).findFirst()
                    .ifPresent(s -> head(lines, s.verb(), s.verbText(), TIP_GOLD));
            case "price" -> draft.view.species().stream().filter(s -> s.id().equals(id)).findFirst()
                    .ifPresent(s -> head(lines, s.price(), s.priceText(), TIP_RED));
            case "boon" -> draft.feat(id).ifPresent(l -> trait(l, true, lines));
            case "tag" -> Optional.ofNullable(draft.tags().get(id)).ifPresent(given -> {
                lines.add(Component.literal("[" + draft.tagName(id) + "]").withStyle(st -> st.withColor(TIP_GOLD)));
                lines.add(Component.translatable("exile_core.creation.tag_from", draft.pickName(given)));
                lines.add(Component.translatable("exile_core.creation.tag_text").withStyle(st -> st.withColor(TIP_FADED)));
            });
            default -> draft.flaw(id).ifPresentOrElse(l -> trait(l, false, lines), () -> {
                if (draft.background != null && draft.classFlaw(draft.background).equals(id)) lines.add(Component.literal(draft.background.flawText()));
            });
        }
    }

    /** A boon or flaw written out: its name and what it costs or gives, what it does, and why it can't be taken if it can't. */
    private void trait(Line l, boolean boon, List<Component> lines) {
        String closed = draft.closed(boon, l.id());
        Component note = "background".equals(closed) ? why(closed, l.id())
                : Component.translatable((boon ? "exile_core.creation.boon_cost" : "exile_core.creation.flaw_gain")
                        + (draft.view.traits().value(l.id()) == 2 ? "_two" : ""));
        lines.add(Component.literal(l.name()).withStyle(st -> st.withColor(boon ? TIP_GOLD : TIP_RED))
                .append(Component.literal("  ").append(note.copy().withStyle(st -> st.withColor(TIP_FADED)))));
        lines.add(Component.literal(l.text()));
        if (closed != null && !"background".equals(closed)) lines.add(why(closed, l.id()).copy().withStyle(st -> st.withColor(TIP_FADED)));
    }

    /** Why a trait can't be taken ({@link Draft#closed}), in words. */
    private Component why(String closed, String id) {
        return switch (closed) {
            case "background" -> Component.translatable("exile_core.creation.why.background", draft.background.name());
            case "conflict" -> Component.translatable("exile_core.creation.why.conflict", draft.conflictName(id));
            case "spared" -> Component.translatable("exile_core.creation.why.spared", draft.species.name());
            default -> Component.translatable("exile_core.creation.why.full");
        };
    }

    /** A tooltip's heading: the name in its colour on a line of its own, then its text. */
    private static void head(List<Component> lines, String name, String text, int colour) {
        lines.add(Component.literal(name).withStyle(st -> st.withColor(colour)));
        if (!text.isEmpty()) lines.add(Component.literal(text));
    }

    /** A name in its colour, then its text in the surface's own ink (dark on paper, light in a tooltip). */
    private static Component heading(String name, String text, int colour) {
        return Component.literal(name).withStyle(st -> st.withColor(colour)).append(Component.literal("  " + text));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        Page tab = tabAt(mx, my);
        if (tab != null) {
            turnTo(tab);
            return true;
        }
        for (PaperList c : shown()) if (c.mouseClicked(mx, my)) return true;
        if (page == Page.TRAITS && traits.mouseClicked(mx, my)) return true;
        if (choices() != null && choices().mouseClicked(mx, my)) return true;
        if (sheet.mouseClicked(mx, my)) return true;
        if (super.mouseClicked(mx, my, button)) return true;
        turning = mx >= midX0 && mx < midX1 && my >= top && my < bottom;
        return turning;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (turning) {
            figure.drag(dx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        turning = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        for (PaperList c : shown()) if (c.mouseScrolled(mx, my, dy)) return true;
        if (page == Page.TRAITS && traits.mouseScrolled(mx, my, dy)) return true;
        if (choices() != null && choices().mouseScrolled(mx, my, dy)) return true;
        if (sheet.mouseScrolled(mx, my, dy)) return true;
        return super.mouseScrolled(mx, my, dx, dy);
    }

    @Override
    public boolean shouldCloseOnEsc() { return !draft.view.first(); }

    /**
     * Pauses a singleplayer world while the sheet is open (a server or a LAN world goes on as before): the world
     * behind is not drawn, and on 9 Dec its integrated server ran 2 to 25 s behind on mob AI while a sheet was being
     * filled in, taking the machine from the sheet and queueing Wake behind the lag. Wake still lands: the packet
     * is handled between paused ticks, and closing the sheet resumes the world.
     */
    @Override
    public boolean isPauseScreen() { return true; }
}
