package com.cybersicilian.exile_core.ui.client.dusk;

import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile_core.ui.client.dusk.DuskCard.Card;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.joml.Vector2ic;

/**
 * Gear against gear: point at a piece you could wear or hold, and the one it would replace shows its card beside it,
 * with every figure the two share marked by how much more or less it would be. It reads the cards' own lines, so any
 * mod's gear compares; what counts as the piece worn in its place is asked of each source ({@link #add}).
 */
public final class GearCompare {
    private static final int GAP = 12, LABEL = 11, BETTER = 0x8FBF6A, WORSE = 0xD0604A;
    /** Figures that are better smaller, by a word in their line. */
    private static final Set<String> SMALLER = Set.of("weight", "cost", "cooldown", "draw time", "reload", "cast time", "recoil", "spread");
    private static final List<ItemAbility> KINDS = List.of(ItemAbilities.SWORD_DIG, ItemAbilities.PICKAXE_DIG, ItemAbilities.AXE_DIG,
            ItemAbilities.SHOVEL_DIG, ItemAbilities.HOE_DIG, ItemAbilities.SHEARS_DIG, ItemAbilities.SHIELD_BLOCK, ItemAbilities.FISHING_ROD_CAST);

    private static final List<BiFunction<Player, ItemStack, List<ItemStack>>> SOURCES = new CopyOnWriteArrayList<>(List.of(GearCompare::equipped));

    private GearCompare() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, GearCompare::mark);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, GearCompare::beside);
    }

    /** Adds places gear is worn: what the player has on where the stack would go. */
    public static void add(BiFunction<Player, ItemStack, List<ItemStack>> worn) { SOURCES.add(worn); }

    /** The worn piece the stack under the pointer would replace, or none. */
    static ItemStack rival(ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        if (stack.isEmpty() || mc.player == null || !(mc.screen instanceof AbstractContainerScreen<?> s)) return ItemStack.EMPTY;
        Slot slot = s.getSlotUnderMouse();
        if (slot == null || slot.getItem() != stack) return ItemStack.EMPTY;
        for (BiFunction<Player, ItemStack, List<ItemStack>> source : SOURCES) {
            List<ItemStack> worn = source.apply(mc.player, stack);
            if (worn.contains(stack)) return ItemStack.EMPTY;   // it is on already
            for (ItemStack w : worn) if (!w.isEmpty()) return w;
        }
        return ItemStack.EMPTY;
    }

    /** Armour by its place; a tool or weapon against the one in hand, else the first of its kind on the hotbar. */
    private static List<ItemStack> equipped(Player p, ItemStack stack) {
        EquipmentSlot slot = p.getEquipmentSlotForItem(stack);
        if (slot.isArmor() || slot == EquipmentSlot.OFFHAND) return List.of(p.getItemBySlot(slot));
        ItemStack held = p.getMainHandItem();
        if (held == stack) return List.of(held);
        if (sameKind(stack, held)) return List.of(held);
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s != stack && sameKind(stack, s)) return List.of(s);
        }
        return List.of();
    }

    private static boolean sameKind(ItemStack a, ItemStack b) {
        for (ItemAbility k : KINDS) if (a.canPerformAction(k) && b.canPerformAction(k)) return true;
        return false;
    }

    private static List<Component> words(ItemStack stack) { return Screen.getTooltipFromItem(Minecraft.getInstance(), stack); }

    private static void mark(ItemTooltipEvent e) {
        ItemStack worn = rival(e.getItemStack());
        if (worn.isEmpty()) return;
        Map<String, Double> theirs = new HashMap<>();
        for (Component line : words(worn)) {
            Figure f = Figure.of(line.getString());
            if (f != null) theirs.putIfAbsent(f.line(), f.value());
        }
        List<Component> lines = e.getToolTip();
        for (int i = 1; i < lines.size(); i++) {
            Figure f = Figure.of(lines.get(i).getString());
            Double other = f == null ? null : theirs.get(f.line());
            if (other == null || Math.abs(f.value() - other) < 0.005) continue;
            double more = f.value() - other;
            boolean good = more > 0 != f.smallerIsBetter(SMALLER);
            String share = Figures.showsShare(Senses.precision()) ? " (" + Figures.share(more, other) + ")" : "";
            lines.set(i, lines.get(i).copy().append(Component.literal((more > 0 ? " ▲" : " ▼") + Figure.format(Math.abs(more)) + share)
                    .withStyle(Style.EMPTY.withColor(good ? BETTER : WORSE))));
        }
    }

    private static boolean comparing;
    public static boolean comparing() { return comparing; }

    private static void beside(RenderTooltipEvent.Pre e) {
        ItemStack worn = rival(e.getItemStack());
        if (worn.isEmpty()) return;
        Font font = e.getFont();
        GuiGraphics g = e.getGraphics();
        int sw = e.getScreenWidth(), sh = e.getScreenHeight();
        Card main = Card.of(font, e.getComponents(), e.getItemStack());
        Vector2ic at = e.getTooltipPositioner().positionTooltip(sw, sh, e.getX(), e.getY(), main.w(), main.h());
        List<Component> text = new ArrayList<>(words(worn));
        Card c;
        comparing = true;
        try {
            c = Card.of(font, ClientHooks.gatherTooltipComponents(worn, text, worn.getTooltipImage(), e.getX(), sw, sh, font), worn);
        } finally {
            comparing = false;
        }
        int x = at.x() + main.w() + GAP;
        if (x + c.w() + DuskCard.FRAME > sw) x = Math.min(at.x(), e.getX() - 8) - GAP - c.w();
        c = c.within(x, Math.max(at.y(), LABEL + DuskCard.FRAME + 2), sw, sh);
        c.draw(g, font);
        Component label = Component.translatable(isHeld(worn) ? "exile_core.card.held" : "exile_core.card.worn");
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        int lx = c.x() + (c.w() - font.width(label)) / 2, ly = c.y() - DuskCard.FRAME - LABEL;
        g.fill(lx - 4, ly, lx + font.width(label) + 4, ly + LABEL, 0xE0130E0A);
        g.drawString(font, label, lx, ly + 2, DuskArt.opaque(Dusk.MUTED), true);
        g.pose().popPose();
    }

    private static boolean isHeld(ItemStack worn) {
        Player p = Minecraft.getInstance().player;
        return p != null && p.getInventory().items.contains(worn);
    }
}
