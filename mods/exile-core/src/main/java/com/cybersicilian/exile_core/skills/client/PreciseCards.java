package com.cybersicilian.exile_core.skills.client;

import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.skills.Precision;
import com.cybersicilian.exile_core.skills.Senses;
import com.mojang.datafixers.util.Either;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Item cards read at your Precision (docs/progression/skills-niche-13.md; rules in {@link Figures}). Figures round as
 * the card is drawn ({@link RenderTooltipEvent.GatherComponents}, last), never in the card's own lines, so whatever reads
 * a card's text (gear comparison, other mods) still reads the true figure. Fine Print adds the wear line, and a card with
 * figures tells the server it was read, at most once a minute per kind of item (the server pays once a day).
 */
public final class PreciseCards {
    /** Real milliseconds before the same kind of item is reported again; the server's own limit is a game day. */
    private static final long REPORT_EVERY_MS = 60_000;
    private static final Map<ResourceLocation, Long> REPORTED = new HashMap<>();

    private PreciseCards() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PreciseCards::onGather);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, PreciseCards::onTooltip);
    }

    /** Rounds every figure on the card below its name, at the level the server last said. */
    private static void onGather(RenderTooltipEvent.GatherComponents e) {
        int level = Senses.precision();
        if (e.getItemStack().isEmpty() || Figures.exact(level)) return;
        List<Either<FormattedText, TooltipComponent>> lines = e.getTooltipElements();
        for (int i = 1; i < lines.size(); i++) {
            Optional<FormattedText> text = lines.get(i).left();
            if (text.isPresent()) lines.set(i, Either.left(read(text.get(), level)));
        }
    }

    /**
     * The text with its figures rounded, each run keeping its own style; the text itself when nothing changed. Other
     * screens that draw a card's or panel's text read it here too (the look-at panel, #2142).
     */
    public static FormattedText read(FormattedText text, int level) {
        MutableComponent out = Component.empty();
        boolean[] changed = {false};
        text.visit((style, run) -> {
            String r = Figures.line(run, level);
            changed[0] |= !r.equals(run);
            out.append(Component.literal(r).withStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return changed[0] ? out : text;
    }

    private static void onTooltip(ItemTooltipEvent e) {
        if (e.getEntity() == null) return;
        ItemStack stack = e.getItemStack();
        List<Component> lines = e.getToolTip();
        if (Figures.showsWear(Senses.precision()) && stack.isDamageableItem() && !e.getFlags().isAdvanced()) {
            lines.add(Component.translatable("item.durability", stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage())
                    .withStyle(ChatFormatting.GRAY));
        }
        report(stack, lines);
    }

    /** Tells the server a card with figures was read, once a minute per kind of item at most. */
    private static void report(ItemStack stack, List<Component> lines) {
        var connection = Minecraft.getInstance().getConnection();
        if (stack.isEmpty() || connection == null || !connection.hasChannel(Precision.Read.TYPE)) return;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        long now = System.currentTimeMillis();
        Long last = REPORTED.get(id);
        if (last != null && now - last < REPORT_EVERY_MS) return;
        for (int i = 1; i < lines.size(); i++) {
            if (Figures.hasFigure(lines.get(i).getString())) {
                REPORTED.put(id, now);
                PacketDistributor.sendToServer(new Precision.Read(id));
                return;
            }
        }
    }
}
