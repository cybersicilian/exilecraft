package com.cybersicilian.exile_tinkers.modifier.client;

import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.mixin.client.ModifierIconManagerAccessor;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.util.ModifierTooltip;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * A Tinkers tool's modifiers on its tooltip as rows of their icons, a level above 1 as a figure on the icon and an
 * unfinished level as its count beside it (docs/feedback.md, Icons before words). Alt, or advanced tooltips with ids,
 * shows the names. A modifier whose name on the tool says more than its level (an overslime or tank amount), or that
 * has no icon, keeps its words.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, value = Dist.CLIENT)
public final class ModifierIcons {
    private static final int PER_ROW = 8;
    private static final int GRAY = 0xFFAAAAAA;

    private ModifierIcons() {
    }

    /** A modifier's icon as Tinkers draws it, if it has one of its own. */
    public static Optional<Piece> icon(ModifierId id) {
        return Optional.ofNullable(ModifierIconManagerAccessor.exile$icons().get(id))
                .filter(layers -> !layers.isEmpty()).map(Piece::atlas);
    }

    @SubscribeEvent
    public static void onTooltip(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        if (IconLine.words() || !(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) {
            return;
        }
        var level = Minecraft.getInstance().level;
        ToolStack tool = ToolStack.from(stack);
        List<Either<FormattedText, TooltipComponent>> tooltip = event.getTooltipElements();
        List<List<Piece>> icons = new ArrayList<>();
        int first = -1;
        for (ModifierEntry entry : tool.getModifierList()) {
            Optional<Piece> icon = icon(entry.getId());
            Optional<Component> words = icon.flatMap(i -> words(tool, entry, level == null ? null : level.registryAccess()));
            int at = words.map(w -> IconLine.find(tooltip, w)).orElse(-1);
            if (at >= 0) {
                tooltip.remove(at);
                first = first < 0 ? at : Math.min(first, at);
                icons.add(pieces(icon.get(), entry));
            }
        }
        for (int i = 0; i < icons.size(); i += PER_ROW) {
            boolean last = i + PER_ROW >= icons.size();
            List<Piece> row = new ArrayList<>();
            icons.subList(i, Math.min(icons.size(), i + PER_ROW)).forEach(row::addAll);
            if (last) {
                row.add(Piece.hint());
            }
            tooltip.add(first++, Either.right(new IconLine(row)));
        }
    }

    /** The line Tinkers writes for a modifier, when its icon and level say all of it. */
    private static Optional<Component> words(ToolStack tool, ModifierEntry entry, @Nullable RegistryAccess access) {
        if (!entry.getModifier().shouldDisplay(ModifierTooltip.TOOL)) {
            return Optional.empty();
        }
        Component name = entry.getModifier().getDisplayName(tool, entry, access);
        return name.equals(entry.getDisplayName()) ? Optional.of(name) : Optional.empty();
    }

    private static List<Piece> pieces(Piece icon, ModifierEntry entry) {
        List<Piece> out = new ArrayList<>();
        out.add(Piece.counted(icon, entry.getLevel()));
        int needed = entry.getNeeded();
        int amount = entry.getAmount(needed);
        if (needed > 0 && amount < needed) {
            out.add(Piece.text(amount + "/" + needed, GRAY));
        }
        out.add(Piece.gap(1));
        return out;
    }
}
