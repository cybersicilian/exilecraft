package com.cybersicilian.exile_core.spellcraft.client;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.DeckLaying;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile.rules.spellcraft.Card;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * D&D's components (docs/progression/spellcraft.md, Casting feel): a school's reagent (any item in Iron's
 * {@code <school>_focus} tag) says so on its tooltip, "Component: writes Fire words". The same item is the focus that
 * makes a dual-cast in the off hand. Drawn as a quill and the school's rune ({@link IconLine}); Alt gives the words.
 */
public final class ComponentTooltip {
    private ComponentTooltip() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, ComponentTooltip::onTooltip);
        NeoForge.EVENT_BUS.addListener(RenderTooltipEvent.GatherComponents.class, ComponentTooltip::icons);
    }

    private static void onTooltip(ItemTooltipEvent event) {
        pages(event);
        ItemStack held = event.getItemStack();
        if (DeckRuntime.card(held).orElse(null) instanceof Card.Payload spell) {
            var detail = Component.translatable("exile_core.spellcraft.circle", spell.circle());
            DeckLaying.charges(held).ifPresent(line -> detail.append(" · ").append(line));
            event.getToolTip().add(detail.withStyle(ChatFormatting.GRAY));
        }
        Set<School> schools = Spellcraft.body().focusSchools(event.getItemStack());
        List<Component> lines = event.getToolTip();
        if (schools.isEmpty() || lines.isEmpty()) return;
        for (School s : School.values()) {
            if (!schools.contains(s)) continue;
            lines.add(Math.min(1, lines.size()), words(s));
        }
    }

    /** A tome's card pages (#735): each card set on a page, by its page's number, under the tome's own lines. */
    private static void pages(ItemTooltipEvent event) {
        ItemStack tome = event.getItemStack();
        if (!com.cybersicilian.exile_core.spellcraft.deck.Tomes.hasPages(tome)) return;
        List<ItemStack> cards = com.cybersicilian.exile_core.spellcraft.deck.Tomes.pages(tome);
        for (int place = 0; place < cards.size(); place++) {
            if (cards.get(place).isEmpty()) continue;
            event.getToolTip().add(Component.translatable("exile_core.spellcraft.tome_page", place + 1,
                    DeckLaying.cardName(cards.get(place))).withStyle(ChatFormatting.GRAY));
        }
    }

    private static void icons(RenderTooltipEvent.GatherComponents event) {
        if (event.getItemStack().isEmpty()) return;
        for (School s : Spellcraft.body().focusSchools(event.getItemStack())) {
            ItemStack rune = rune(s);
            if (rune.isEmpty()) continue; // no rune item: the words stay
            IconLine.swap(event.getTooltipElements(), words(s),
                    List.of(Piece.item(new ItemStack(Items.FEATHER)), Piece.item(rune), Piece.gap(2), Piece.hint()));
        }
    }

    private static Component words(School s) {
        return Component.translatable("exile_core.spellcraft.component",
                Component.translatable("exile_core.spellcraft.school." + s.id())).withStyle(ChatFormatting.DARK_AQUA);
    }

    /** Iron's rune of the school, the pack's icon for it. */
    private static ItemStack rune(School s) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", s.id() + "_rune"))
                .map(ItemStack::new).orElse(ItemStack.EMPTY);
    }
}
