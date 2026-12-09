package com.cybersicilian.exile_core.ui.client.dusk;

import com.cybersicilian.exile.rules.Prose;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * An item's card at rest is its name, figures and icons: its sentences, whichever mod wrote them, wait for Alt
 * ({@link Prose}), and a dim "Alt" says some do. Shift and Control keep them too, since other mods' longer cards open
 * on those. Only what is drawn is folded, so searches and {@link GearCompare} still read every line.
 */
public final class CardFold {
    private CardFold() {}

    /** After the icons have taken their lines' places, before the ink. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, CardFold::fold);
    }

    private static void fold(RenderTooltipEvent.GatherComponents e) {
        List<Either<FormattedText, TooltipComponent>> lines = e.getTooltipElements();
        if (e.getItemStack().isEmpty() || lines.size() < 2 || IconLine.words() || Screen.hasShiftDown() || Screen.hasControlDown()) return;
        List<Either<FormattedText, TooltipComponent>> kept = new ArrayList<>();
        kept.add(lines.getFirst());
        boolean prose = false, folded = false;
        for (Either<FormattedText, TooltipComponent> line : lines.subList(1, lines.size())) {
            String text = line.left().map(FormattedText::getString).orElse(null);
            prose = text != null && Prose.is(text, prose);
            folded |= prose;
            boolean gap = text != null && text.isBlank();
            if (!prose && !(gap && blank(kept.getLast()))) kept.add(line);
        }
        if (!folded) return;
        while (kept.size() > 1 && blank(kept.getLast())) kept.removeLast();
        if (kept.size() > 1 && blank(kept.get(1))) kept.remove(1);
        if (kept.stream().noneMatch(CardFold::hinted)) kept.add(Either.right(new IconLine(List.of(IconLine.Piece.hint()))));
        lines.clear();
        lines.addAll(kept);
    }

    private static boolean blank(Either<FormattedText, TooltipComponent> line) {
        return line.left().filter(t -> t.getString().isBlank()).isPresent();
    }

    private static boolean hinted(Either<FormattedText, TooltipComponent> line) {
        return line.right().filter(c -> c instanceof IconLine l && l.pieces().contains(IconLine.Piece.hint())).isPresent();
    }
}
