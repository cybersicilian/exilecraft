package com.cybersicilian.exile_core.resist.client;

import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile.rules.resist.Resists;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.resist.Resistances;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * What a piece resists, on its card: an icon and its pips for each, the icons the Bestiary's traits use where both have
 * one; Alt gives the words, each opening what it does ({@code attribute.exile_core.resist.<id>.desc}).
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class ResistTooltip {
    private static final int GOOD = 0x8FBF6A, BAD = 0xD0604A;
    private static final Map<Resist, Item> ICONS = new EnumMap<>(Map.of(
            Resist.FIRE, Items.BLAZE_POWDER, Resist.COLD, Items.SNOWBALL, Resist.LIGHTNING, Items.LIGHTNING_ROD,
            Resist.POISON, Items.SPIDER_EYE, Resist.ACID, Items.SLIME_BALL, Resist.DECAY, Items.WITHER_ROSE,
            Resist.ARCANE, Items.AMETHYST_SHARD, Resist.AIR, Items.CHARCOAL, Resist.RADIATION, Items.GLOWSTONE_DUST,
            Resist.PRESSURE, Items.NAUTILUS_SHELL));

    private ResistTooltip() {}

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent e) {
        Resists r = of(e.getItemStack());
        if (r != null) e.getToolTip().add(words(r));
    }

    @SubscribeEvent
    public static void icons(RenderTooltipEvent.GatherComponents e) {
        Resists r = of(e.getItemStack());
        if (r == null) return;
        List<Piece> row = new ArrayList<>();
        for (Resist k : Resist.values()) {
            int n = r.get(k);
            if (n == 0) continue;
            row.add(Piece.small(new ItemStack(ICONS.get(k))));
            row.add(Piece.text(Resists.marks(n), 0xFF000000 | colour(n)));
            row.add(Piece.gap(3));
        }
        row.add(Piece.hint());
        IconLine.swap(e.getTooltipElements(), words(r), row);
    }

    /** The stack's pips, or null when it has none to show. */
    @Nullable
    private static Resists of(ItemStack stack) {
        if (stack.isEmpty() || Minecraft.getInstance().level == null) return null;
        Resists r = Resistances.of(stack, Minecraft.getInstance().level.registryAccess());
        for (Resist k : Resist.values()) if (r.get(k) != 0) return r;
        return null;
    }

    private static int colour(int pips) { return pips > 0 ? GOOD : BAD; }

    private static Component words(Resists r) {
        MutableComponent out = Component.empty();
        for (Resist k : Resist.values()) {
            int n = r.get(k);
            if (n == 0) continue;
            if (!out.getSiblings().isEmpty()) out.append("  ");
            out.append(Component.translatable("attribute.exile_core.resist." + k.id()).append(" " + Resists.marks(n))
                    .withStyle(Style.EMPTY.withColor(colour(n))));
        }
        return out;
    }
}
