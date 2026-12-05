package com.cybersicilian.exile_core.bestiary.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.Ecology;
import com.cybersicilian.exile.rules.bestiary.Ecology.Side;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.BestiaryView;
import com.cybersicilian.exile_core.bestiary.BestiaryView.Page;
import com.cybersicilian.exile_core.bestiary.BodyTrait;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import com.cybersicilian.exile_core.ledger.client.LedgerInk;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * A creature among the others: the traits it shares with them, by their scholarly names, and who it hunts, what hunts it
 * and what it runs from, each sketched small and one click away, with how many keep together.
 */
final class BestiaryEcology {
    static final int ROW = 19;
    private static final int TRAIT = 11, TRAIT_LINES = 2, FACE = 18, FACES = 9, MORE = 12;

    /** One creature drawn in the row ({@code id} set), or the count of the rest: the known ones that don't fit and those not studied yet. */
    private record Mark(String id, int x, List<String> more, int unstudied) {
        String count() { return "+" + (more.size() + unstudied); }
    }

    private record Row(List<Component> leads, List<Integer> at, List<Mark> marks, Component group) {}

    private BestiaryEcology() {}

    // ---- Traits ------------------------------------------------------------------------------------------------

    private static List<BodyTrait> traits(Page p) { return p.traits().stream().flatMap(id -> BodyTrait.byId(id).stream()).toList(); }

    static MutableComponent name(BodyTrait t) { return Component.translatable(t.key()); }

    /** How tall the traits stand in {@code w}. */
    static int traitsHeight(Font font, Page p, int w) {
        int lines = 0, at = w + 1;
        for (BodyTrait t : traits(p)) {
            int need = 10 + font.width(name(t));
            if (at + need > w) {
                if (++lines > TRAIT_LINES) return TRAIT_LINES * TRAIT + 2;
                at = 0;
            }
            at += need + 8;
        }
        return lines == 0 ? 0 : lines * TRAIT + 2;
    }

    /** Each trait's icon and name; hovering says what it means and how many share it, a click finds them. */
    static void traits(GuiGraphics g, Font font, BestiaryView view, Page p, int x, int y, int w, Consumer<String> find, Hot hot) {
        int lines = 0, at = w + 1, ty = y - TRAIT;
        for (BodyTrait t : traits(p)) {
            Component name = name(t).withStyle(ChatFormatting.ITALIC);
            int need = 10 + font.width(name(t));
            if (at + need > w) {
                if (++lines > TRAIT_LINES) return;
                at = 0;
                ty += TRAIT;
            }
            int tx = x + at;
            g.pose().pushPose();
            g.pose().translate(tx, ty, 0);
            g.pose().scale(0.5f, 0.5f, 1f);
            g.renderItem(new ItemStack(t.icon()), 0, 0);
            g.pose().popPose();
            LedgerInk.text(g, font, name, tx + 10, ty, INK);
            long sharing = view.pages().stream().filter(o -> !o.entity().equals(p.entity()) && o.traits().contains(t.id())).count();
            List<Component> tip = new ArrayList<>(List.of(Component.translatable(t.key() + ".meaning")));
            if (t == BodyTrait.TEMPT && (!p.foods().isEmpty() || p.unfed() > 0)) tip.addAll(BestiaryUses.foodTip(p));
            if (sharing > 0) tip.add(tr("shared", sharing).withStyle(ChatFormatting.GRAY));
            hot.add(tx, ty - 1, need, TRAIT, sharing > 0 ? () -> find.accept(name(t).getString()) : null, tip);
            at += need + 8;
        }
    }

    // ---- Predators and prey ------------------------------------------------------------------------------------

    static int rowHeight(Page p) { return p.shows(Field.ECOLOGY) && !p.ecology().isEmpty() ? ROW : 0; }

    /** Stands the row's creatures, to be inked with the page's other sketches. */
    static void stand(Font font, BestiaryPlates plates, Page p, int x, int y, int x1) {
        for (Mark m : row(font, p, x, x1).marks) {
            LivingEntity who = m.id.isEmpty() ? null : m.id.equals(Ecology.PEOPLE) ? Minecraft.getInstance().player : plates.model(m.id);
            if (who != null) plates.stand(m.id, who, m.x, y, FACE, FACE, BestiaryAnatomy.POSE);
        }
    }

    /** The row's words and what each creature in it answers to. */
    static void row(GuiGraphics g, Font font, BestiaryView view, Page p, int x, int y, int x1, Consumer<Page> open, Hot hot) {
        Row row = row(font, p, x, x1);
        for (int i = 0; i < row.leads.size(); i++) LedgerInk.text(g, font, row.leads.get(i), row.at.get(i), y + 6, FADED);
        for (Mark m : row.marks) {
            if (m.id.isEmpty()) {
                LedgerInk.text(g, font, Component.literal(m.count()), m.x, y + 6, FADED);
                List<Component> tip = new ArrayList<>();
                m.more.stream().limit(MORE).forEach(id -> tip.add(named(id)));
                if (m.more.size() > MORE) tip.add(Component.literal("+" + (m.more.size() - MORE)));
                if (m.unstudied > 0) tip.add(tr("others", m.unstudied).withStyle(ChatFormatting.GRAY));
                hot.add(m.x, y, font.width(m.count()), FACE, null, tip);
                continue;
            }
            Page other = view.pages().stream().filter(o -> o.entity().equals(m.id)).findFirst().orElse(null);
            hot.add(m.x, y, FACE, FACE, other == null ? null : () -> open.accept(other), List.of(named(m.id)));
        }
        if (row.group != null) LedgerInk.right(g, font, row.group.getString(), x1, y + 6, FADED);
    }

    /** Lays the row out: each side's word, its creatures and the rest as a count, fewer of them drawn until it all fits. */
    private static Row row(Font font, Page p, int x, int x1) {
        Ecology e = p.ecology();
        Component group = e.most() == 0 ? null : e.most() == 1 ? tr("alone") : tr("group", e.least() == e.most() ? Integer.toString(e.most()) : e.least() + "-" + e.most());
        int end = x1 - (group == null ? 0 : font.width(group) + 8);
        for (int each = FACES; ; each--) {
            Row row = row(font, e, x, each, group);
            int right = row.marks.stream().mapToInt(m -> m.x + (m.id.isEmpty() ? font.width(m.count()) : FACE)).max().orElse(x);
            if (each == 0 || right <= end && row.marks.stream().filter(m -> !m.id.isEmpty()).count() <= FACES) return row;
        }
    }

    private static Row row(Font font, Ecology e, int x, int each, Component group) {
        List<Component> leads = new ArrayList<>();
        List<Integer> at = new ArrayList<>();
        List<Mark> marks = new ArrayList<>();
        int cx = x;
        List<Side> sides = List.of(e.hunts(), e.huntedBy(), e.flees());
        List<String> words = List.of("hunts", "hunted_by", "flees");
        for (int i = 0; i < sides.size(); i++) {
            Side side = sides.get(i);
            if (side.isEmpty()) continue;
            Component lead = tr(words.get(i));
            leads.add(lead);
            at.add(cx);
            cx += font.width(lead) + 3;
            // you come first, whatever the cut
            List<String> known = side.known().stream().sorted((a, b) -> Boolean.compare(b.equals(Ecology.PEOPLE), a.equals(Ecology.PEOPLE))).toList();
            int drawn = Math.min(each, known.size());
            for (String id : known.subList(0, drawn)) {
                marks.add(new Mark(id, cx, List.of(), 0));
                cx += FACE;
            }
            if (known.size() - drawn + side.others() > 0) {
                Mark rest = new Mark("", cx + 1, known.subList(drawn, known.size()), side.others());
                marks.add(rest);
                cx += font.width(rest.count()) + 2;
            }
            cx += 8;
        }
        return new Row(leads, at, marks, group);
    }

    private static Component named(String id) { return id.equals(Ecology.PEOPLE) ? tr("you") : Bestiary.name(ResourceLocation.parse(id)); }

    private static MutableComponent tr(String key, Object... args) { return Component.translatable("exile_core.ledger.bestiary." + key, args); }
}
