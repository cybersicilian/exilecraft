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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Fold only the displayed card. Searches and gear comparisons still see the original text. */
public final class CardFold {
    private CardFold() {}

    public static void init(IEventBus modBus) {
        CardPages.init();
        modBus.addListener((RegisterClientTooltipComponentFactoriesEvent e) -> {
            e.register(CardRule.class, row -> row);
            e.register(CardRule.Gap.class, gap -> gap);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, CardFold::fold);
    }

    private static void fold(RenderTooltipEvent.GatherComponents e) {
        if (e.getItemStack().isEmpty()) return;
        CardPages.arrange(e);
        arrange(e.getTooltipElements(), ItemRank.of(e.getItemStack()),
                !IconLine.words() && !Screen.hasShiftDown() && !Screen.hasControlDown());
    }

    /** Keep the name as native text, including all its wrapped lines. Collect every Alt prompt on its rule. */
    static void arrange(List<Either<FormattedText, TooltipComponent>> lines, int rank, boolean compact) {
        if (lines.isEmpty() || lines.getFirst().left().isEmpty()) return;
        if (lines.size() == 1 && rank == 0) return;
        // Some screens pass the same mutable element list back on the next frame.
        if (lines.size() > 1 && lines.get(1).right().orElse(null) instanceof CardRule) return;
        List<Either<FormattedText, TooltipComponent>> kept = new ArrayList<>(lines.size() + 1);
        kept.add(lines.getFirst());
        boolean prose = false, hint = false, gap = false;
        var prompt = IconLine.Piece.hint();
        for (int i = 1; i < lines.size(); i++) {
            Either<FormattedText, TooltipComponent> line = lines.get(i);
            String text = line.left().map(FormattedText::getString).orElse(null);
            prose = compact && text != null && Prose.is(text, prose);
            if (prose) {
                hint = true;
                continue;
            }
            if (text != null && text.isBlank()) {
                gap = kept.size() > 1;
                continue;
            }
            if (line.right().orElse(null) instanceof IconLine icons && icons.pieces().contains(prompt)) {
                hint = true;
                var pieces = icons.pieces().stream().filter(p -> !p.equals(prompt)).toList();
                if (pieces.isEmpty()) continue;
                line = Either.right(new IconLine(pieces));
            }
            if (gap) kept.add(Either.right(CardRule.Gap.INSTANCE));
            gap = false;
            kept.add(line);
        }
        if (rank > 0 || hint || kept.size() > 1) kept.add(1, Either.right(new CardRule(rank, hint)));
        lines.clear();
        lines.addAll(kept);
    }
}
