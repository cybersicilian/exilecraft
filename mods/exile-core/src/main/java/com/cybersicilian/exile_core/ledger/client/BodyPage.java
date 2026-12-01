package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.body.BodyClientState;
import com.cybersicilian.exile_core.body.BodySync;
import com.cybersicilian.exile_core.body.client.BodyClient;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** The Ledger's Body spread: the figure of your limbs on the left, and on the right each limb's state and any sickness with its cure. */
final class BodyPage {
    /** x, y, w, h of each part in BodyPart order, as the HUD figure, drawn four times larger. */
    private static final int[][] BOXES = {{5, 0, 6, 6}, {5, 7, 6, 9}, {1, 7, 3, 9}, {12, 7, 3, 9}, {5, 17, 3, 10}, {8, 17, 3, 10}};

    private BodyPage() {}

    static void draw(LedgerCtx c) {
        GuiGraphics g = c.g();
        BodySync s = BodyClientState.get();
        int x = c.lx(), y = c.top() + 20;
        c.header(tr("body"), x);
        if (!s.present()) {
            c.wrap(tr("no_limbs"), x, y, FADED);
        } else {
            int scale = 4, ox = x + (w() - 16 * scale) / 2, oy = y + 4;
            for (BodyPart part : BodyPart.values()) {
                int[] b = BOXES[part.ordinal()];
                int px = ox + b[0] * scale, py = oy + b[1] * scale, w = b[2] * scale, h = b[3] * scale;
                float f = s.fractions()[part.ordinal()];
                boolean broken = f <= 0.001f;
                g.fill(px - 1, py - 1, px + w + 1, py + h + 1, broken ? 0xFFB01010 : INK);
                g.fill(px, py, px + w, py + h, broken ? 0xFF401010 : BodyClient.tint(f));
                if ((s.bandaged() & (1 << part.ordinal())) != 0) g.fill(px, py + h / 2 - 2, px + w, py + h / 2 + 2, 0xFFF0F0E8);
                if ((s.splinted() & (1 << part.ordinal())) != 0) g.fill(px + w / 2 - 1, py, px + w / 2 + 1, py + h, 0xFF8B5A2B);
                c.hot().add(px, py, w, h, null, List.of(partLine(part, s)));
            }
        }
        x = c.rx();
        y = c.top() + 20;
        c.header(tr("condition"), x);
        if (s.present()) {
            for (BodyPart part : BodyPart.values()) {
                c.text(partLine(part, s), x, y, s.fractions()[part.ordinal()] < 0.5f ? RED_INK : INK);
                y += 10;
            }
            y += 4;
        }
        boolean any = false;
        for (Sickness k : Sickness.values()) {
            if ((s.sick() & (1 << k.ordinal())) == 0) continue;
            any = true;
            c.text(Component.translatable("exile_core.body.sickness." + k.id()), x, y, RED_INK);
            y = LedgerInk.wrap(g, c.font(), tr("cure." + k.cure.name().toLowerCase(Locale.ROOT)), x + 4, y + 10, w() - 4, FADED) + 2;
        }
        if (!any) y = c.wrap(tr("not_sick"), x, y, FADED) + 2;
        if (s.noSprint()) c.wrap(tr("no_sprint"), x, y + 2, RED_INK);
    }

    private static Component partLine(BodyPart part, BodySync s) {
        int pct = Math.round(s.fractions()[part.ordinal()] * 100);
        MutableComponent line = tr("part", Component.translatable("exile_core.body.part." + part.id()), pct).copy();
        if ((s.bandaged() & (1 << part.ordinal())) != 0) line.append(tr("bandaged"));
        if ((s.splinted() & (1 << part.ordinal())) != 0) line.append(tr("splinted"));
        return line;
    }
}
