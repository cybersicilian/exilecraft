package com.cybersicilian.exile_legends.storied.client;

import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import com.cybersicilian.exile_legends.hooks.Notables;
import com.cybersicilian.exile_legends.storied.StoriedInit;
import com.cybersicilian.exile_legends.storied.Story;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Client side of storied items: the story in the tooltip, and the item shown inside a display case. */
public final class StoriedClient {
    /** Deeds a tooltip lists before it sums up the rest. */
    private static final int DEEDS_SHOWN = 3;

    private StoriedClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(StoriedInit.DISPLAY_CASE_ENTITY.get(), DisplayCaseRenderer::new));
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {
            Story s = e.getItemStack().get(StoriedInit.STORY.get());
            if (s != null && !s.isEmpty()) lines(s, e.getToolTip());
        });
    }

    /** A story's world day, dated on the calendar the server last sent (docs/calendar.md). */
    private static String when(long day) {
        return Notables.lowerFirst(ChronicleText.when(com.cybersicilian.exile_core.calendar.CalendarSync.clientDated(day)));
    }

    /** The story in the lore voice: who made it, what it brought down, who has carried it. */
    static void lines(Story s, List<Component> out) {
        if (s.hasMaker()) {
            out.add(Component.translatable("tooltip.exile_legends.story.made", s.makerName(), when(s.madeDay()))
                    .withStyle(ChatFormatting.GRAY));
        }
        for (Story.Deed d : s.recentDeeds(DEEDS_SHOWN)) {
            out.add(Component.translatable("tooltip.exile_legends.story.deed", d.name(), when(d.day()))
                    .withStyle(d.boss() ? ChatFormatting.GOLD : ChatFormatting.DARK_AQUA));
        }
        int more = s.notableKills() - Math.min(DEEDS_SHOWN, s.deeds().size());
        if (more > 0) {
            out.add(Component.translatable("tooltip.exile_legends.story.more", more).withStyle(ChatFormatting.DARK_GRAY));
        }
        List<String> carriers = s.wielders().stream().map(Story.Wielder::name)
                .filter(n -> !(s.wielders().size() == 1 && n.equals(s.makerName()))).toList();
        if (!carriers.isEmpty()) {
            out.add(Component.translatable("tooltip.exile_legends.story.carried", join(carriers))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** "Mara", "Mara and Tom", "Mara, Tom and Ines". */
    static String join(List<String> names) {
        if (names.size() <= 1) return names.isEmpty() ? "" : names.get(0);
        return names.subList(0, names.size() - 1).stream().collect(Collectors.joining(", "))
                + " and " + names.get(names.size() - 1);
    }
}
