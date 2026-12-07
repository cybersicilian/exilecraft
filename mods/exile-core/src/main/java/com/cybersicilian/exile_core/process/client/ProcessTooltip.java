package com.cybersicilian.exile_core.process.client;

import com.cybersicilian.exile_core.process.Process;
import com.cybersicilian.exile_core.ui.client.IconLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * What a process block is for, on its item's tooltip (Ian, 2026-12-06: "I don't know what block does what"): one line of
 * what goes in and what comes out, drawn as icons ({@link IconLine}, Alt for the names), then the goal in a few plain
 * words and the act and skill it belongs to. A block with no process says nothing.
 */
final class ProcessTooltip {
    private static final int ARROW = 0xFFB89A5A;

    private ProcessTooltip() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, ProcessTooltip::words);
        NeoForge.EVENT_BUS.addListener(RenderTooltipEvent.GatherComponents.class, ProcessTooltip::icons);
    }

    private static void words(ItemTooltipEvent e) {
        Optional<Process> found = Processes.forItem(e.getItemStack().getItem());
        if (found.isEmpty()) return;
        Process p = found.get();
        List<Component> out = e.getToolTip();
        flow(p).ifPresent(out::add);
        out.add(p.goal().copy().withStyle(ChatFormatting.GRAY));
        MutableComponent where = Component.translatable("exile_core.process.tooltip.act", p.act());
        if (!p.skill().isEmpty()) where.append(" · ").append(p.skillName());
        out.add(where.append(" · ").append(Component.translatable("exile_core.process.tooltip.ledger")).withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void icons(RenderTooltipEvent.GatherComponents e) {
        Processes.forItem(e.getItemStack().getItem()).ifPresent(p -> flow(p).ifPresent(words -> {
            List<IconLine.Piece> pieces = new ArrayList<>();
            stacks(p.in()).forEach(s -> pieces.add(IconLine.Piece.item(s)));
            pieces.add(IconLine.Piece.gap(2));
            pieces.add(IconLine.Piece.text("→", ARROW));
            pieces.add(IconLine.Piece.gap(2));
            stacks(p.out()).forEach(s -> pieces.add(IconLine.Piece.item(s)));
            pieces.add(IconLine.Piece.gap(3));
            pieces.add(IconLine.Piece.hint());
            IconLine.swap(e.getTooltipElements(), words, pieces);
        }));
    }

    /** The in → out line in words, or none when the registry names neither side. */
    private static Optional<Component> flow(Process p) {
        List<ItemStack> in = stacks(p.in()), out = stacks(p.out());
        if (in.isEmpty() && out.isEmpty()) return Optional.empty();
        return Optional.of(Component.literal(names(in) + " → " + names(out)).withStyle(ChatFormatting.GOLD));
    }

    private static List<ItemStack> stacks(List<String> ids) {
        List<ItemStack> out = new ArrayList<>();
        for (String id : ids) Processes.icon(id).ifPresent(out::add);
        return out;
    }

    private static String names(List<ItemStack> stacks) {
        if (stacks.isEmpty()) return "…";
        List<String> names = new ArrayList<>();
        for (ItemStack s : stacks) names.add(s.getHoverName().getString());
        return String.join(", ", names);
    }
}
