package com.cybersicilian.exile_core.ui.client.dusk;

import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.lwjgl.glfw.GLFW;

/** Only lay out the selected topic. Keep each comparison together when it fits on a fresh page. */
final class CardRows implements IconLine.Piece {
    private record Row(String label, String value) {}
    private record Line(FormattedCharSequence label, FormattedCharSequence value) {}
    private final List<Row> rows = new ArrayList<>();
    private final List<List<Line>> sheets = new ArrayList<>();
    private final CardTopic topic;
    private final Map<CardTopic, Integer> offsets;
    private int width, column, pitch, page;

    CardRows(CardTopic topic, Map<CardTopic, Integer> offsets) {
        this.topic = topic;
        this.offsets = offsets;
    }

    void add(String label, String value) { rows.add(new Row(label, value)); }

    Either<FormattedText, TooltipComponent> line() {
        var mc = Minecraft.getInstance();
        Font font = mc.font;
        pitch = font.lineHeight + 3;
        int capacity = Math.clamp((mc.getWindow().getGuiScaledHeight() - 105) / pitch, 2, 9);
        width = Math.clamp(mc.getWindow().getGuiScaledWidth() - 44, 120, 232);
        column = Math.min(width * 2 / 5, rows.stream().mapToInt(r -> font.width(r.label)).max().orElse(0));
        List<Line> sheet = new ArrayList<>();
        sheets.add(sheet);
        for (Row row : rows) {
            var left = font.split(FormattedText.of(row.label), Math.max(1, column));
            // Quoted lots, named discoveries and counts are literal. Measurements use Precision.
            String value = switch (topic) {
                case EQUIPMENT, ENERGY, STORAGE, HAZARDS -> Figures.line(row.value, Senses.precision());
                default -> row.value;
            };
            if (!value.equals(row.value)) value = "≈ " + value.replaceAll("(?<=\\d)ish|(?<=\\p{L})-ish", "");
            var right = font.split(FormattedText.of(value), width - column - 10);
            int n = Math.max(left.size(), right.size());
            for (int i = 0; i < n; i++) {
                if (sheet.size() == capacity || i == 0 && n <= capacity && sheet.size() + n > capacity) {
                    sheet = new ArrayList<>();
                    sheets.add(sheet);
                }
                sheet.add(new Line(i < left.size() ? left.get(i) : FormattedCharSequence.EMPTY,
                        i < right.size() ? right.get(i) : FormattedCharSequence.EMPTY));
            }
        }
        page = Math.min(offsets.getOrDefault(topic, 0), sheets.size() - 1);
        return Either.right(new IconLine(List.of(this)));
    }

    boolean key(int code) {
        int delta = code == GLFW.GLFW_KEY_UP ? -1 : code == GLFW.GLFW_KEY_DOWN ? 1 : 0;
        if (delta == 0 || sheets.size() < 2) return false;
        page = Math.floorMod(page + delta, sheets.size());
        offsets.put(topic, page);
        return true;
    }

    @Override public int width(Font font) { return width; }
    @Override public int height() { return pitch * (sheets.get(page).size() + (sheets.size() > 1 ? 1 : 0)); }

    @Override public void draw(GuiGraphics g, Font font, int x, int y) {
        for (Line line : sheets.get(page)) {
            g.drawString(font, line.label, x, y, Dusk.GILT, false);
            g.drawString(font, line.value, x + column + 10, y, Dusk.TEXT, false);
            y += pitch;
        }
        if (sheets.size() > 1) g.drawString(font, "↑↓  " + (page + 1) + " / " + sheets.size(), x, y, Dusk.GILT_HI, false);
    }
}
