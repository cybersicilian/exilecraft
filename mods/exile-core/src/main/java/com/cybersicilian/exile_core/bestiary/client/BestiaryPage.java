package com.cybersicilian.exile_core.bestiary.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.pageW;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.BestiaryView;
import com.cybersicilian.exile_core.ui.client.SketchFrame;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * The Bestiary spread of the Ledger (design bible: "Combat skills, the bestiary and the map"). The left page lists the
 * creatures you have studied, then a locked row for each other creature this world can hold (creatures that can never
 * spawn here have no row), with studied of total in the header; the right page is the selected one, showing only what its stage has revealed. The
 * creature is drawn as a hand sketch in the page's ink ({@link SketchFrame}), still turning to follow the mouse. Drawn by {@code LedgerScreen} inside its
 * book, with its colours and its hotspots.
 */
public final class BestiaryPage {
    /** Registers a clickable, tooltipped area on the book (the Ledger's hotspots). */
    @FunctionalInterface
    public interface Hot {
        void add(int x, int y, int w, int h, Runnable click, List<Component> tip);
    }

    private String selected;
    private int offset;
    private Entity model;
    private String modelOf = "";

    public void draw(GuiGraphics g, Font font, BestiaryView view, int mouseX, int mouseY, int lx, int rx, int top, int bottom, Hot hot) {
        header(g, font, Component.translatable("exile_core.ledger.tab.bestiary"), lx, top);
        String count = view.pages().size() + "/" + view.total();
        g.drawString(font, count, lx + pageW() - 6 - font.width(count), top + 3, FADED, false);
        if (view.pages().isEmpty()) {
            wrap(g, font, Component.translatable("exile_core.ledger.bestiary.empty"), lx, top + 20, FADED);
            return;
        }
        BestiaryView.Page open = view.pages().stream().filter(p -> p.entity().equals(selected)).findFirst().orElse(view.pages().get(0));
        int y = top + 20;
        int rows = Math.max(1, (bottom - y) / 11 - 1);
        // Studied creatures first, then one locked row for each this world holds that is not studied yet.
        int total = view.total();
        offset = Math.max(0, Math.min(offset, total - rows));
        for (int i = offset; i < Math.min(total, offset + rows); i++) {
            if (i >= view.pages().size()) {
                g.drawString(font, "  ???", lx, y, FADED, false);
                y += 11;
                continue;
            }
            BestiaryView.Page p = view.pages().get(i);
            Component name = name(p);
            boolean on = p == open;
            g.drawString(font, (on ? "> " : "  ") + name.getString(), lx, y, on ? GOLD : INK, false);
            String progress = p.stage() + "/" + p.stages();
            g.drawString(font, progress, lx + pageW() - 6 - font.width(progress), y, p.stage() >= p.stages() ? GOLD : FADED, false);
            hot.add(lx, y - 1, pageW() - 6, 10, () -> selected = p.entity(), null);
            y += 11;
        }
        if (offset > 0) hot.add(lx, bottom - 10, 40, 10, () -> offset = Math.max(0, offset - rows), null);
        if (offset + rows < total) hot.add(lx + 50, bottom - 10, 40, 10, () -> offset += rows, null);
        if (offset > 0) g.drawString(font, "▲", lx, bottom - 10, FADED, false);
        if (offset + rows < total) g.drawString(font, "▼", lx + 50, bottom - 10, FADED, false);
        detail(g, font, open, mouseX, mouseY, rx, top);
    }

    private void detail(GuiGraphics g, Font font, BestiaryView.Page p, int mouseX, int mouseY, int x, int top) {
        header(g, font, name(p), x, top);
        int y = top + 20;
        sketch(g, p, x + pageW() - 6 - 44, y, 44, mouseX, mouseY);
        line(g, font, Component.translatable("exile_core.ledger.bestiary.kind." + p.kind()), x, y, FADED);
        y += 10;
        line(g, font, Component.translatable("exile_core.ledger.bestiary.studies", p.studies(), p.stage(), p.stages()), x, y, FADED);
        y += 14;
        int w = pageW() - 6;
        if (p.shows(Field.LEVEL)) y = wrap(g, font, Component.translatable("exile_core.ledger.bestiary.level", p.level()), x, y, w, INK);
        if (p.shows(Field.HEALTH) && p.health() > 0) y = wrap(g, font, Component.translatable("exile_core.ledger.bestiary.health", p.health()), x, y, w, INK);
        if (p.shows(Field.HABITAT)) y = wrap(g, font, Component.translatable("exile_core.ledger.bestiary.habitat", words(p.habitat())), x, y, w, INK);
        if (p.shows(Field.DROPS)) y = wrap(g, font, Component.translatable("exile_core.ledger.bestiary.drops", last(p.drops())), x, y, w, INK);
        if (p.shows(Field.WEAKNESSES) && !p.weaknesses().isEmpty()) {
            y = wrap(g, font, Component.translatable("exile_core.ledger.bestiary.weak", kinds(p.weaknesses())), x, y, w, 0xFF3E6A2A);
        }
        if (p.shows(Field.RESISTANCES) && !p.resistances().isEmpty()) {
            y = wrap(g, font, Component.translatable("exile_core.ledger.bestiary.resists", kinds(p.resistances())), x, y, w, RED_INK);
        }
        if (p.shows(Field.BEHAVIOUR)) y = wrap(g, font, Component.translatable(p.behaviour()), x, y + 3, w, INK);
        if (p.shows(Field.LORE)) y = wrap(g, font, Component.translatable(p.lore()).withStyle(net.minecraft.ChatFormatting.ITALIC), x, y + 3, w, FADED);
        if (p.stage() < p.stages()) wrap(g, font, Component.translatable("exile_core.ledger.bestiary.more"), x, y + 3, w, FADED);
    }

    /** The creature itself, drawn as a pencil sketch in the page's ink ({@link SketchFrame}). Skipped if it cannot be made or drawn. */
    private void sketch(GuiGraphics g, BestiaryView.Page p, int x, int y, int size, int mouseX, int mouseY) {
        if (!p.shows(Field.SKETCH) || Minecraft.getInstance().level == null) return;
        try {
            if (model == null || !modelOf.equals(p.entity())) {
                model = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(p.entity()))
                        .map(t -> t.create(Minecraft.getInstance().level)).orElse(null);
                modelOf = p.entity();
            }
            if (!(model instanceof LivingEntity living)) return;
            int scale = (int) (size * 0.8f / Math.max(1f, Math.max(living.getBbHeight(), living.getBbWidth())));
            // the Ledger draws scaled up, but a scissor box is in screen space: map the box and the mouse out of the
            // page's pose and draw the creature unscaled there, at the scaled size
            org.joml.Matrix4f m = g.pose().last().pose();
            float k = m.m00(), tx = m.m30(), ty = m.m31();
            int sx = Math.round(tx + x * k), sy = Math.round(ty + y * k), ss = Math.round(size * k);
            g.pose().pushPose();
            g.pose().setIdentity();
            SketchFrame.draw(g, sx, sy, ss, ss, INK, k, page -> InventoryScreen.renderEntityInInventoryFollowsMouse(page,
                    sx, sy, sx + ss, sy + ss, Math.round(scale * k), 0.0625f, tx + mouseX * k, ty + mouseY * k, living));
            g.pose().popPose();
        } catch (RuntimeException unrenderable) {
            model = null;
        }
    }

    private static Component name(BestiaryView.Page p) {
        return p.shows(Field.NAME) ? Bestiary.name(ResourceLocation.parse(p.entity())) : Component.literal("???");
    }

    /** "minecraft:overworld, the_nether" reads as "overworld, the nether". */
    private static String words(List<String> ids) {
        return String.join(", ", ids.stream().map(id -> id.substring(id.indexOf(':') + 1).replace('_', ' ').toLowerCase(Locale.ROOT)).toList());
    }

    /** Damage kinds in words: each its {@code exile_core.damage_kind.<id>} line, else the id itself (#242). */
    private static Component kinds(List<String> ids) {
        net.minecraft.network.chat.MutableComponent out = Component.empty();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            if (i > 0) out.append(", ");
            out.append(Component.translatableWithFallback("exile_core.damage_kind." + id, id.replace('_', ' ')));
        }
        return out;
    }

    private static String last(String id) { return id.substring(id.lastIndexOf('/') + 1).replace('_', ' '); }

    private static void header(GuiGraphics g, Font font, Component c, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(1.25f, 1.25f, 1f);
        g.drawString(font, c, 0, 0, INK, false);
        g.pose().popPose();
        g.fill(x, y + 13, x + pageW() - 6, y + 14, PAPER_EDGE);
    }

    private static void line(GuiGraphics g, Font font, Component c, int x, int y, int colour) { g.drawString(font, c, x, y, colour, false); }

    private static void wrap(GuiGraphics g, Font font, Component c, int x, int y, int colour) { wrap(g, font, c, x, y, pageW() - 6, colour); }

    private static int wrap(GuiGraphics g, Font font, Component c, int x, int y, int w, int colour) {
        for (FormattedCharSequence l : font.split(c, w)) {
            g.drawString(font, l, x, y, colour, false);
            y += font.lineHeight;
        }
        return y + 1;
    }
}
