package com.cybersicilian.exile_core.character.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile.rules.Naming;
import com.cybersicilian.exile.rules.character.Sheet;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.character.CharacterNet.BackgroundLine;
import com.cybersicilian.exile_core.character.CharacterNet.Line;
import com.cybersicilian.exile_core.character.CharacterNet.SpeciesLine;
import com.cybersicilian.exile_core.naming.PeopleNames;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The sleeper's file (docs/characters.md): one sheet with four ruled columns, Species, Background, Boons and Flaws,
 * a name with a roll from the species' people, and what the hovered entry does written underneath. Everything starts
 * filled in (the first species and background, a rolled name), so Wake is one click away.
 */
final class CreationScreen extends Screen {
    static final int LEATHER_DARK = 0xFF1E120A;

    private final CharacterNet.CreationView view;
    private final Random rng = new Random();
    private SpeciesLine species;
    private BackgroundLine background;
    private final Set<String> boons = new LinkedHashSet<>(), flaws = new LinkedHashSet<>();
    private EditBox name;
    private Button wake;
    private final List<PaperList> columns = new ArrayList<>();
    /** The entry whose text the foot of the sheet shows: kind and id ("species:human"). */
    private String focus;
    /** The last rolled name: while the field still holds it, picking another species rolls one from its people. */
    private String lastRoll = "";

    CreationScreen(CharacterNet.CreationView view) {
        super(Component.translatable(view.first() ? "exile_core.creation.title_first" : "exile_core.creation.title"));
        this.view = view;
        species = view.species().isEmpty() ? null : view.species().get(0);
        background = view.backgrounds().isEmpty() ? null : view.backgrounds().get(0);
        focus = species == null ? null : "species:" + species.id();
    }

    @Override
    protected void init() {
        String typed = name == null ? rollName() : name.getValue();
        name = new EditBox(font, 52, 34, 170, 16, Component.translatable("exile_core.creation.name"));
        name.setMaxLength(Naming.MAX_LENGTH);
        name.setValue(typed);
        name.setResponder(s -> refresh());
        addRenderableWidget(name);
        addRenderableWidget(Button.builder(Component.translatable("exile_core.creation.roll"), b -> name.setValue(rollName()))
                .bounds(226, 32, 50, 20).build());
        wake = addRenderableWidget(Button.builder(Component.translatable("exile_core.creation.wake"), b -> send())
                .bounds(width - 116, height - 30, 100, 20).build());
        if (!view.first()) addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(16, height - 30, 80, 20).build());

        columns.clear();
        columns.add(new PaperList(Component.translatable("exile_core.creation.species"),
                view.species().stream().map(s -> new PaperList.Row(s.id(), Component.literal(s.name()))).toList(),
                id -> species != null && species.id().equals(id), id -> true,
                id -> {
                    species = view.species().stream().filter(s -> s.id().equals(id)).findFirst().orElse(species);
                    if (name.getValue().equals(lastRoll)) name.setValue(rollName());
                    refresh();
                }));
        columns.add(new PaperList(Component.translatable("exile_core.creation.background"),
                view.backgrounds().stream().map(b -> new PaperList.Row(b.id(), Component.literal(b.name()))).toList(),
                id -> background != null && background.id().equals(id), id -> true,
                id -> { background = view.backgrounds().stream().filter(b -> b.id().equals(id)).findFirst().orElse(background);
                        flaws.remove(background.flaw()); refresh(); }));
        columns.add(new PaperList(Component.translatable("exile_core.creation.boons"),
                view.feats().stream().map(f -> new PaperList.Row(f.id(), Component.literal(f.name()))).toList(),
                boons::contains, id -> boons.size() < view.maxBoons(), id -> toggle(boons, id)));
        columns.add(new PaperList(Component.translatable("exile_core.creation.flaws"),
                view.flaws().stream().map(f -> new PaperList.Row(f.id(), Component.literal(f.name()))).toList(),
                flaws::contains, id -> flaws.size() < view.maxFlaws() && (background == null || !background.flaw().equals(id)),
                id -> toggle(flaws, id)));
        int top = 60, bottom = height - 96, gap = 8, x0 = 20, colW = (width - 40 - gap * 3) / 4;
        for (int i = 0; i < columns.size(); i++) columns.get(i).place(x0 + i * (colW + gap), top, colW, bottom - top);
        refresh();
    }

    private void toggle(Set<String> set, String id) {
        if (!set.remove(id)) set.add(id);
        refresh();
    }

    private String rollName() {
        String culture = species == null || species.culture().isEmpty() ? "settler" : species.culture();
        lastRoll = PeopleNames.peoples().person(culture, Sex.of(rng.nextBoolean()), rng);
        return lastRoll;
    }

    /** Trait points left: the species' plus one per flaw, less one per boon. */
    private int pointsLeft() { return (species == null ? 0 : species.points()) + flaws.size() - boons.size(); }

    /** What stops the sheet now, as a lang key suffix, or null when it can be woken. */
    private String problem() {
        if (species == null) return "species";
        if (background == null) return "background";
        if (name == null || Naming.clean(name.getValue()).isEmpty()) return "name";
        if (pointsLeft() < 0) return "points";
        return null;
    }

    private void refresh() {
        if (wake != null) wake.active = problem() == null;
    }

    private void send() {
        if (problem() != null) return;
        PacketDistributor.sendToServer(new CharacterNet.Create(new Sheet(name.getValue(), species.id(), background.id(),
                List.copyOf(boons), List.copyOf(flaws))));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, LEATHER_DARK);
        g.fill(10, 10, width - 10, height - 10, PAPER_EDGE);
        g.fill(11, 11, width - 11, height - 11, PAPER);
        g.pose().pushPose();
        g.pose().translate(20, 16, 0);
        g.pose().scale(1.25f, 1.25f, 1f);
        g.drawString(font, title, 0, 0, INK, false);
        g.pose().popPose();
        String points = Component.translatable("exile_core.creation.points", pointsLeft(), boons.size(), view.maxBoons(),
                flaws.size(), view.maxFlaws()).getString();
        g.drawString(font, points, width - 20 - font.width(points), 18, pointsLeft() < 0 ? RED_INK : INK, false);
        g.drawString(font, Component.translatable("exile_core.creation.name"), 20, 38, INK, false);
        for (PaperList c : columns) {
            c.render(g, font, mx, my);
            if (c.hovered != null) focus = kind(c) + ":" + c.hovered;
        }
        g.fill(20, height - 92, width - 20, height - 91, PAPER_EDGE);
        details(g, 20, height - 86, width - 40);
        String problem = problem();
        if (problem != null) {
            String why = Component.translatable("exile_core.creation.problem." + problem).getString();
            g.drawString(font, why, width - 124 - font.width(why), height - 24, RED_INK, false);
        }
        super.render(g, mx, my, pt);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}

    private String kind(PaperList c) {
        return switch (columns.indexOf(c)) { case 0 -> "species"; case 1 -> "background"; case 2 -> "boon"; default -> "flaw"; };
    }

    /** The focused entry, written out: what a species does and costs, what a background starts with, a trait's text. */
    private void details(GuiGraphics g, int x, int y, int w) {
        if (focus == null) return;
        String kind = focus.substring(0, focus.indexOf(':')), id = focus.substring(focus.indexOf(':') + 1);
        List<Component> lines = new ArrayList<>();
        switch (kind) {
            case "species" -> view.species().stream().filter(s -> s.id().equals(id)).findFirst().ifPresent(s -> {
                lines.add(Component.literal(s.name()).withStyle(st -> st.withColor(GOLD)).append(Component.literal("  " + s.text()).withStyle(st -> st.withColor(INK))));
                lines.add(Component.translatable("exile_core.creation.verb", s.verb(), s.verbText()));
                if (!s.price().isEmpty()) lines.add(Component.translatable("exile_core.creation.price", s.price(), s.priceText()));
                if (s.points() > 0) lines.add(Component.translatable("exile_core.creation.species_points", s.points()));
            });
            case "background" -> view.backgrounds().stream().filter(b -> b.id().equals(id)).findFirst().ifPresent(b -> {
                lines.add(Component.literal(b.name()).withStyle(st -> st.withColor(GOLD)));
                lines.add(Component.translatable("exile_core.creation.head_start", b.headStart()));
                lines.add(Component.translatable("exile_core.creation.trait", b.traitText()));
                lines.add(Component.translatable("exile_core.creation.flaw", b.flawText()));
            });
            case "boon" -> line(view.feats(), id, lines, "exile_core.creation.boon_cost");
            default -> line(view.flaws(), id, lines, "exile_core.creation.flaw_gain");
        }
        for (Component c : lines) {
            for (var seq : font.split(c, w)) {
                g.drawString(font, seq, x, y, INK, false);
                y += 10;
            }
        }
    }

    private static void line(List<Line> from, String id, List<Component> lines, String costKey) {
        from.stream().filter(l -> l.id().equals(id)).findFirst().ifPresent(l -> {
            lines.add(Component.literal(l.name()).withStyle(st -> st.withColor(GOLD)));
            lines.add(Component.literal(l.text()));
            lines.add(Component.translatable(costKey).withStyle(st -> st.withColor(FADED)));
        });
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (PaperList c : columns) if (c.mouseClicked(mx, my)) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        for (PaperList c : columns) if (c.mouseScrolled(mx, my, dy)) return true;
        return super.mouseScrolled(mx, my, dx, dy);
    }

    @Override
    public boolean shouldCloseOnEsc() { return !view.first(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
